package com.pms.system.integration.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import com.pms.system.integration.dto.ErpEmployeeEvent;
import com.pms.system.integration.service.ErpEmployeeSyncAlertService;
import com.pms.system.integration.service.ErpEmployeeSyncService;
import com.pms.system.integration.service.ErpEmployeeSyncService.SyncResult;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class ErpEmployeeSyncControllerTest {

	@Mock
	private ErpEmployeeSyncService syncService;
	@Mock
	private ErpEmployeeSyncAlertService alertService;

	private ErpEmployeeSyncController controller;
	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		controller = new ErpEmployeeSyncController(syncService, alertService);
		ReflectionTestUtils.setField(controller, "configuredToken", "test-token");
		mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
	}

	@Test
	void rejectsMissingOrInvalidIntegrationCredentials() {
		assertThrows(ResponseStatusException.class, () -> controller.receiveEmployeeEvent(null, event()));
		assertThrows(ResponseStatusException.class,
				() -> controller.receiveEmployeeEvent("Bearer wrong-token", event()));
		verify(syncService, never()).process(event());
	}

	@Test
	void processesEventAfterTokenValidation() {
		ErpEmployeeEvent event = event();
		SyncResult expected = new SyncResult(event.eventId(), "PROCESSED", "Employee updated.");
		when(syncService.process(event)).thenReturn(expected);

		var response = controller.receiveEmployeeEvent("Bearer test-token", event);

		assertEquals(200, response.getStatusCode().value());
		assertEquals(expected, response.getBody());
		verify(syncService).process(event);
	}

	@Test
	void acceptsAuthenticatedEmployeeEventAtTheConfiguredEndpoint() throws Exception {
		ErpEmployeeEvent event = event();
		when(syncService.process(event)).thenReturn(new SyncResult("evt-1", "PROCESSED", "Employee updated."));

		mockMvc.perform(post("/api/integrations/erpnext/employees")
				.header("Authorization", "Bearer test-token")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "eventId": "evt-1",
						  "eventType": "UPDATE",
						  "sourceChangedAt": "2026-01-02T00:00:00",
						  "employeeCode": "E-1",
						  "employeeName": "Employee One",
						  "employeeStatus": "In Service"
						}
						"""))
				.andExpect(status().isOk());

		verify(syncService).process(event);
	}

	@Test
	void returnsUnavailableWhenIntegrationTokenIsNotConfigured() {
		ReflectionTestUtils.setField(controller, "configuredToken", "");

		assertThrows(ResponseStatusException.class,
				() -> controller.receiveEmployeeEvent("Bearer any-token", event()));
		verify(syncService, never()).process(event());
	}

	@Test
	void recordsRejectedEventWithItsAcknowledgmentStatus() {
		ErpEmployeeEvent event = event();
		ResponseStatusException failure = new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
				"Supervisor mapping is invalid.");
		when(syncService.process(event)).thenThrow(failure);
		when(syncService.recordFailure(event, HttpStatus.UNPROCESSABLE_ENTITY.value(),
				"Supervisor mapping is invalid.")).thenReturn(true);

		assertThrows(ResponseStatusException.class,
				() -> controller.receiveEmployeeEvent("Bearer test-token", event));

		verify(syncService).recordFailure(event, HttpStatus.UNPROCESSABLE_ENTITY.value(),
				"Supervisor mapping is invalid.");
		verify(alertService).notifyFailure(event, HttpStatus.UNPROCESSABLE_ENTITY.value(),
				"Supervisor mapping is invalid.");
	}

	@Test
	void recordsPersistenceFailureAndReturnsRetryableResponse() {
		ErpEmployeeEvent event = event();
		when(syncService.process(event)).thenThrow(new DataAccessResourceFailureException("database unavailable"));

		ResponseStatusException failure = assertThrows(ResponseStatusException.class,
				() -> controller.receiveEmployeeEvent("Bearer test-token", event));

		assertEquals(HttpStatus.SERVICE_UNAVAILABLE, failure.getStatusCode());
		verify(syncService).recordFailure(event, HttpStatus.SERVICE_UNAVAILABLE.value(),
				"ERP employee event could not be persisted; retry the event.");
		verify(alertService).notifyFailure(event, HttpStatus.SERVICE_UNAVAILABLE.value(),
				"ERP employee event could not be persisted; retry the event.");
	}

	private static ErpEmployeeEvent event() {
		return new ErpEmployeeEvent("evt-1", "UPDATE", LocalDateTime.parse("2026-01-02T00:00:00"),
				"E-1", "Employee One", "In Service", null, null, null, null, null, null, null, null,
				null, null, null, null, null, null, null, null, null, null, null);
	}
}

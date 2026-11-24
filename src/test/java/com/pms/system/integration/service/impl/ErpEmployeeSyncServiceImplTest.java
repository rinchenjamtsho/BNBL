package com.pms.system.integration.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;

import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.employee.repository.EmployeeLifecycleHistoryRepository;
import com.pms.system.employee.repository.EmployeeReportingHistoryRepository;
import com.pms.system.integration.dto.ErpEmployeeEvent;
import com.pms.system.pms.entity.Employee;
import com.pms.system.pms.entity.EmployeeLifecycleHistory;
import com.pms.system.pms.entity.EmployeeReportingHistory;
import com.pms.system.pms.entity.ErpEmployeeEventRecord;
import com.pms.system.pms.repository.ErpEmployeeEventRepository;

@ExtendWith(MockitoExtension.class)
class ErpEmployeeSyncServiceImplTest {

	@Mock
	private EmployeeRepository employeeRepository;
	@Mock
	private EmployeeReportingHistoryRepository reportingHistoryRepository;
	@Mock
	private EmployeeLifecycleHistoryRepository lifecycleHistoryRepository;
	@Mock
	private ErpEmployeeEventRepository eventRepository;
	@Mock
	private JdbcTemplate jdbcTemplate;

	private ErpEmployeeSyncServiceImpl service;

	@BeforeEach
	void setUp() {
		service = new ErpEmployeeSyncServiceImpl(employeeRepository, lifecycleHistoryRepository,
				reportingHistoryRepository, eventRepository, jdbcTemplate);
	}

	@Test
	void updatesEmployeeAndRecordsAcceptedEvent() {
		Employee employee = employee(1L, "E-1", LocalDateTime.parse("2026-01-01T00:00:00"));
		when(eventRepository.findBySourceEventId("evt-1")).thenReturn(Optional.empty());
		when(employeeRepository.findByEmployeeCodeIgnoreCase("E-1")).thenReturn(Optional.of(employee));
		when(jdbcTemplate.update(any(String.class), any(Object[].class))).thenReturn(1);

		var result = service.process(event("evt-1", LocalDateTime.parse("2026-01-02T00:00:00")));

		assertEquals("PROCESSED", result.status());
		verify(jdbcTemplate).update(any(String.class), any(Object[].class));
		org.mockito.ArgumentCaptor<ErpEmployeeEventRecord> eventCaptor =
				org.mockito.ArgumentCaptor.forClass(ErpEmployeeEventRecord.class);
		verify(eventRepository).save(eventCaptor.capture());
		assertEquals("ERPNext", eventCaptor.getValue().getAuthenticatedSource());
		assertEquals(200, eventCaptor.getValue().getAcknowledgmentStatus());
		org.junit.jupiter.api.Assertions.assertTrue(eventCaptor.getValue().getChangedFields().contains("department"));
		org.mockito.ArgumentCaptor<EmployeeLifecycleHistory> historyCaptor =
				org.mockito.ArgumentCaptor.forClass(EmployeeLifecycleHistory.class);
		verify(lifecycleHistoryRepository).save(historyCaptor.capture());
		assertEquals("UPDATE", historyCaptor.getValue().getEventType());
		assertEquals("Department", historyCaptor.getValue().getNewDepartment());
		assertEquals("Analyst", historyCaptor.getValue().getNewPosition());
	}

	@Test
	void createsNewEmployeeUsingTransactionSafeLocalIdSequence() {
		when(eventRepository.findBySourceEventId("evt-1")).thenReturn(Optional.empty());
		when(employeeRepository.findByEmployeeCodeIgnoreCase("E-1")).thenReturn(Optional.empty());
		when(jdbcTemplate.update(any(String.class))).thenReturn(1);
		when(jdbcTemplate.update(any(String.class), any(Object[].class))).thenReturn(1);
		when(jdbcTemplate.queryForObject(any(String.class), eq(Long.class))).thenReturn(901L);

		var result = service.process(event("evt-1", LocalDateTime.parse("2026-01-02T00:00:00")));

		assertEquals("PROCESSED", result.status());
		verify(jdbcTemplate).queryForObject(any(String.class), eq(Long.class));
		verify(jdbcTemplate, org.mockito.Mockito.times(2)).update(any(String.class));
		verify(jdbcTemplate).update(any(String.class), any(Object[].class));
		verify(lifecycleHistoryRepository).save(any(EmployeeLifecycleHistory.class));
	}

	@Test
	void acknowledgesDuplicateProcessedEventWithoutUpdatingEmployee() {
		ErpEmployeeEvent event = event("evt-1", LocalDateTime.parse("2026-01-02T00:00:00"));
		ErpEmployeeEventRecord recorded = new ErpEmployeeEventRecord();
		recorded.setSourceEventId("evt-1");
		recorded.setProcessingStatus("PROCESSED");
		recorded.setResultMessage("Employee updated.");
		recorded.setPayloadHash(payloadHash(event));
		when(eventRepository.findBySourceEventId("evt-1")).thenReturn(Optional.of(recorded));

		var result = service.process(event);

		assertEquals("PROCESSED", result.status());
		verify(jdbcTemplate, never()).update(any(String.class), any(Object[].class));
		verify(eventRepository, never()).save(any(ErpEmployeeEventRecord.class));
	}

	@Test
	void doesNotApplyOlderSourceEvents() {
		Employee employee = employee(1L, "E-1", LocalDateTime.parse("2026-01-03T00:00:00"));
		when(eventRepository.findBySourceEventId("evt-1")).thenReturn(Optional.empty());
		when(employeeRepository.findByEmployeeCodeIgnoreCase("E-1")).thenReturn(Optional.of(employee));

		var result = service.process(event("evt-1", LocalDateTime.parse("2026-01-02T00:00:00")));

		assertEquals("STALE", result.status());
		verify(jdbcTemplate, never()).update(any(String.class), any(Object[].class));
		verify(eventRepository).save(any(ErpEmployeeEventRecord.class));
	}

	@Test
	void recordsFailureReasonAndAcknowledgmentForControlledRetry() {
		when(eventRepository.findBySourceEventId("evt-1")).thenReturn(Optional.empty());

		boolean firstFailure = service.recordFailure(
				event("evt-1", LocalDateTime.parse("2026-01-02T00:00:00")), 422,
				"Reporting supervisor does not map to an employee.");

		org.junit.jupiter.api.Assertions.assertTrue(firstFailure);
		org.mockito.ArgumentCaptor<ErpEmployeeEventRecord> eventCaptor =
				org.mockito.ArgumentCaptor.forClass(ErpEmployeeEventRecord.class);
		verify(eventRepository).save(eventCaptor.capture());
		assertEquals("FAILED", eventCaptor.getValue().getProcessingStatus());
		assertEquals(422, eventCaptor.getValue().getAcknowledgmentStatus());
		assertEquals("ERPNext", eventCaptor.getValue().getAuthenticatedSource());
		assertEquals("Reporting supervisor does not map to an employee.",
				eventCaptor.getValue().getResultMessage());
	}

	@Test
	void doesNotSendAnotherAlertForTheSameStillFailedEvent() {
		ErpEmployeeEvent event = event("evt-1", LocalDateTime.parse("2026-01-02T00:00:00"));
		ErpEmployeeEventRecord recorded = new ErpEmployeeEventRecord();
		recorded.setSourceEventId("evt-1");
		recorded.setEmployeeCode("E-1");
		recorded.setSourceChangedAt(event.sourceChangedAt());
		recorded.setPayloadHash(payloadHash(event));
		recorded.setProcessingStatus("FAILED");
		when(eventRepository.findBySourceEventId("evt-1")).thenReturn(Optional.of(recorded));

		boolean firstFailure = service.recordFailure(event, 422, "Still failing.");

		org.junit.jupiter.api.Assertions.assertFalse(firstFailure);
		verify(eventRepository).save(recorded);
	}

	@Test
	void processesAControlledRetryWhenTheSameFailedEventIsResent() {
		ErpEmployeeEvent event = event("evt-1", LocalDateTime.parse("2026-01-02T00:00:00"));
		ErpEmployeeEventRecord failedRecord = new ErpEmployeeEventRecord();
		failedRecord.setSourceEventId("evt-1");
		failedRecord.setPayloadHash(payloadHash(event));
		failedRecord.setProcessingStatus("FAILED");
		Employee employee = employee(1L, "E-1", LocalDateTime.parse("2026-01-01T00:00:00"));
		when(eventRepository.findBySourceEventId("evt-1"))
				.thenReturn(Optional.of(failedRecord), Optional.of(failedRecord));
		when(employeeRepository.findByEmployeeCodeIgnoreCase("E-1")).thenReturn(Optional.of(employee));
		when(jdbcTemplate.update(any(String.class), any(Object[].class))).thenReturn(1);

		var result = service.process(event);

		assertEquals("PROCESSED", result.status());
		assertEquals("PROCESSED", failedRecord.getProcessingStatus());
		assertEquals(200, failedRecord.getAcknowledgmentStatus());
		verify(lifecycleHistoryRepository).save(any(EmployeeLifecycleHistory.class));
	}

	@Test
	void preservesEffectiveDatedSupervisorHistoryWhenReportingLineChanges() {
		Employee employee = employee(1L, "E-1", LocalDateTime.parse("2026-01-01T00:00:00"));
		employee.setDateOfJoining(java.time.LocalDate.parse("2020-01-01"));
		employee.setManagerId(2L);
		Employee nextManager = employee(3L, "M-3", null);
		nextManager.setEmployeeStatus("In Service");
		Employee previousManager = employee(2L, "M-2", null);
		when(eventRepository.findBySourceEventId("evt-1")).thenReturn(Optional.empty());
		when(employeeRepository.findByEmployeeCodeIgnoreCase("E-1")).thenReturn(Optional.of(employee));
		when(employeeRepository.findByEmployeeCodeIgnoreCase("M-3")).thenReturn(Optional.of(nextManager));
		when(employeeRepository.findById(2L)).thenReturn(Optional.of(previousManager));
		when(reportingHistoryRepository.findByEmployee_IdAndActiveTrueOrderByEffectiveFromDesc(1L))
				.thenReturn(java.util.List.of());
		when(jdbcTemplate.update(any(String.class), any(Object[].class))).thenReturn(1);

		var result = service.process(event("evt-1", LocalDateTime.parse("2026-02-01T00:00:00"), "M-3"));

		assertEquals("PROCESSED", result.status());
		org.mockito.ArgumentCaptor<EmployeeReportingHistory> historyCaptor =
				org.mockito.ArgumentCaptor.forClass(EmployeeReportingHistory.class);
		verify(reportingHistoryRepository, org.mockito.Mockito.times(2)).save(historyCaptor.capture());
		assertEquals(java.time.LocalDate.parse("2020-01-01"), historyCaptor.getAllValues().get(0).getEffectiveFrom());
		assertEquals(java.time.LocalDate.parse("2026-01-31"), historyCaptor.getAllValues().get(0).getEffectiveTo());
		assertEquals(java.time.LocalDate.parse("2026-02-01"), historyCaptor.getAllValues().get(1).getEffectiveFrom());
	}

	@Test
	void rejectsMissingRequiredFieldsBeforePersistence() {
		ErpEmployeeEvent invalid = new ErpEmployeeEvent("evt-1", "UPDATE", LocalDateTime.now(), "", "Name",
				"Active", null, null, null, null, null, null, null, null, null, null, null, null, null, null,
				null, null, null, null, null);

		assertThrows(ResponseStatusException.class, () -> service.process(invalid));

		verify(eventRepository, never()).save(any(ErpEmployeeEventRecord.class));
		verify(jdbcTemplate, never()).update(any(String.class), any(Object[].class));
	}

	private static Employee employee(Long id, String code, LocalDateTime modifiedAt) {
		Employee employee = new Employee();
		employee.setId(id);
		employee.setEmployeeCode(code);
		employee.setErpnextModifiedAt(modifiedAt);
		return employee;
	}

	private static ErpEmployeeEvent event(String eventId, LocalDateTime changedAt) {
		return event(eventId, changedAt, null);
	}

	private static ErpEmployeeEvent event(String eventId, LocalDateTime changedAt, String managerCode) {
		return new ErpEmployeeEvent(eventId, "UPDATE", changedAt, "E-1", "Employee One", "In Service",
				"COMP", "Company", "FEMALE", "D1", "Analyst", "I", "I1", null, "Regular", "DEPT1",
				"Department", "VERT1", "Vertical", "BR1", "Branch", "employee@example.invalid", "17000000",
				null, managerCode);
	}

	private String payloadHash(ErpEmployeeEvent event) {
		try {
			return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
					.digest(event.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8)));
		} catch (Exception e) {
			throw new AssertionError(e);
		}
	}
}

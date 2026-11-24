package com.pms.system.integration.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.ui.ExtendedModelMap;

import com.pms.system.pms.entity.ErpEmployeeEventRecord;
import com.pms.system.pms.repository.ErpEmployeeEventRepository;

class IntegrationStatusControllerTest {

	@Test
	void displaysRecentSynchronizationEventsAndSummaryCounts() {
		ErpEmployeeEventRepository repository = org.mockito.Mockito.mock(ErpEmployeeEventRepository.class);
		ErpEmployeeEventRecord processed = event("PROCESSED");
		ErpEmployeeEventRecord failed = event("FAILED");
		when(repository.findAllByOrderByReceivedAtDesc()).thenReturn(List.of(processed, failed));
		IntegrationStatusController controller = new IntegrationStatusController(repository);
		ExtendedModelMap model = new ExtendedModelMap();

		String view = controller.status(model);

		assertEquals("integration/integration-status", view);
		assertEquals(List.of(processed, failed), model.getAttribute("events"));
		assertEquals(2, model.getAttribute("totalEvents"));
		assertEquals(1L, model.getAttribute("processedEvents"));
		assertEquals(1L, model.getAttribute("failedEvents"));
		assertEquals(0L, model.getAttribute("staleEvents"));
		verify(repository).findAllByOrderByReceivedAtDesc();
	}

	private ErpEmployeeEventRecord event(String status) {
		ErpEmployeeEventRecord event = new ErpEmployeeEventRecord();
		event.setProcessingStatus(status);
		return event;
	}
}

package com.pms.system.integration.service;

import com.pms.system.integration.dto.ErpEmployeeEvent;

public interface ErpEmployeeSyncService {

	SyncResult process(ErpEmployeeEvent event);

	boolean recordFailure(ErpEmployeeEvent event, int acknowledgmentStatus, String message);

	record SyncResult(String eventId, String status, String message) {
	}
}

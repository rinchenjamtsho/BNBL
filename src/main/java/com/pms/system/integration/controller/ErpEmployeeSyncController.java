package com.pms.system.integration.controller;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.pms.system.integration.dto.ErpEmployeeEvent;
import com.pms.system.integration.service.ErpEmployeeSyncService;
import com.pms.system.integration.service.ErpEmployeeSyncAlertService;
import com.pms.system.integration.service.ErpEmployeeSyncService.SyncResult;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@RestController
@RequestMapping("/api/integrations/erpnext/employees")
@RequiredArgsConstructor
public class ErpEmployeeSyncController {

	private final ErpEmployeeSyncService syncService;
	private final ErpEmployeeSyncAlertService alertService;

	@Value("${pms.erpnext.api-token:}")
	private String configuredToken;

	@PostMapping
	public ResponseEntity<SyncResult> receiveEmployeeEvent(
			@RequestHeader(name = "Authorization", required = false) String authorization,
			@RequestBody ErpEmployeeEvent event) {
		if (configuredToken == null || configuredToken.isBlank()) {
			throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
					"ERP employee integration is not configured.");
		}
		if (!hasValidToken(authorization)) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid ERP integration credentials.");
		}
		try {
			return ResponseEntity.ok(syncService.process(event));
		} catch (ResponseStatusException e) {
			recordFailureAndNotify(event, e.getStatusCode().value(), e.getReason(), false);
			throw e;
		} catch (DataAccessException e) {
			String eventId = event == null ? "unknown" : event.eventId();
			log.error("Unable to persist ERP employee event {}", eventId, e);
			String failureMessage = "ERP employee event could not be persisted; retry the event.";
			recordFailureAndNotify(event, HttpStatus.SERVICE_UNAVAILABLE.value(), failureMessage, true);
			throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
					"ERP employee event could not be processed; retry the event.", e);
		}
	}

	private void recordFailureAndNotify(ErpEmployeeEvent event, int status, String reason,
			boolean notifyIfAuditWriteFails) {
		boolean notify = notifyIfAuditWriteFails;
		try {
			notify |= syncService.recordFailure(event, status, reason);
		} catch (DataAccessException e) {
			log.error("Unable to record the failed ERP event {}.", event == null ? "unknown" : event.eventId(), e);
			notify = true;
		}
		if (notify) {
			alertService.notifyFailure(event, status, reason);
		}
	}

	private boolean hasValidToken(String authorization) {
		if (authorization == null || !authorization.startsWith("Bearer ")) {
			return false;
		}
		byte[] expected = configuredToken.getBytes(StandardCharsets.UTF_8);
		byte[] actual = authorization.substring("Bearer ".length()).getBytes(StandardCharsets.UTF_8);
		return actual.length > 0 && MessageDigest.isEqual(expected, actual);
	}
}

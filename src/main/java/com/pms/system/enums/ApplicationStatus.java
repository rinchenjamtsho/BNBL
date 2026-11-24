package com.pms.system.enums;

public enum ApplicationStatus {

	// Initial states
	DRAFT, SUBMITTED, PENDING,

	// Review workflow
	VERIFIED, APPROVED, REJECTED, FINALIZED,

	// Return workflow
	SENT_BACK_TO_APPLICANT, SENT_BACK_TO_VERIFIER,

	// Record lifecycle
	ACTIVE, INACTIVE,

	// use for seat allocation to student
	ALLOCATED, NOT_ALLOCATED, PENDING_ALLOCATION,

	// student session
	NOT_STARTED, PAUSED, CLOSED, SKIPPED,

	// Goal sheet specific
	ACCEPTED, REVISION_REQUESTED, IN_PROGRESS, COMPLETION_SUBMITTED, COMPLETED, CANCELLED
}

package com.pms.system.goalsheet;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class GoalAppraiserEligibilityTest {

	@Test
	void allowsOnlyConfiguredLeadershipDesignationGroups() {
		assertTrue(GoalAppraiserEligibility.isEligible("Department Chief", "Chief Executive Officer"));
		assertTrue(GoalAppraiserEligibility.isEligible("Director", "Chief - Finance"));
		assertTrue(GoalAppraiserEligibility.isEligible("OSM", "Director"));
		assertTrue(GoalAppraiserEligibility.isEligible("Chief - Operations", "OSM"));
		assertFalse(GoalAppraiserEligibility.isEligible("Branch Manager", "CEO"));
	}

	@Test
	void excludesAppraisersFromTheSameRoleCategoryAsTheGoalSheetOwner() {
		assertFalse(GoalAppraiserEligibility.isEligible("Chief - Finance", "Chief - Operations"));
		assertFalse(GoalAppraiserEligibility.isEligible("CEO", "Chief Executive Officer"));
		assertFalse(GoalAppraiserEligibility.isEligible("Director", "Director"));
		assertFalse(GoalAppraiserEligibility.isEligible("OSM", "OSM"));
	}

	@Test
	void requiresAssignmentForOsmDesignation() {
		assertTrue(GoalAppraiserEligibility.requiresAssignedAppraiser("OSM"));
		assertFalse(GoalAppraiserEligibility.requiresAssignedAppraiser("Branch Manager"));
	}
}

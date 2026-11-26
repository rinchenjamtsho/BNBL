package com.pms.system.goalsheet;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;

import org.junit.jupiter.api.Test;

import com.pms.system.pms.entity.Employee;

class GoalSheetApprovalPolicyTest {

	@Test
	void standardGoalSheetRequiresTheCurrentlyAssignedReportingAuthority() {
		Employee subject = employee(10L, "Accounts Officer");
		Employee assignedAuthority = employee(20L, "Branch Manager");
		Employee otherAuthority = employee(30L, "Director");

		assertTrue(GoalSheetApprovalPolicy.canApprove("STANDARD", 20L, subject, assignedAuthority, Set.of()));
		assertFalse(GoalSheetApprovalPolicy.canApprove("STANDARD", 20L, subject, otherAuthority, Set.of("CEO")));
		assertFalse(GoalSheetApprovalPolicy.canApprove("STANDARD", null, subject, assignedAuthority, Set.of()));
		assertTrue(GoalSheetApprovalPolicy.canApprove("STANDARD", 20L, subject, otherAuthority, Set.of("HR_ADMIN")));
	}

	@Test
	void onlyBoardRoleCanApproveChiefExecutivesSheetWhenNoBoardEmployeeIsMapped() {
		Employee ceo = employee(10L, "Chief Executive Officer");
		Employee boardMember = employee(20L, "Board Member");

		assertTrue(GoalSheetApprovalPolicy.canApprove("STANDARD", null, ceo, null, Set.of("BOARD")));
		assertFalse(GoalSheetApprovalPolicy.canApprove("STANDARD", null, ceo, null, Set.of("COMPANY_SECRETARY")));
		assertFalse(GoalSheetApprovalPolicy.canApprove("STANDARD", null, ceo, null, Set.of("CS")));
		assertTrue(GoalSheetApprovalPolicy.canApprove("STANDARD", 20L, ceo, boardMember, Set.of("BOARD")));
		assertFalse(GoalSheetApprovalPolicy.canApprove("STANDARD", 20L, ceo, boardMember, Set.of()));
	}

	@Test
	void corporateScorecardsKeepTheirExistingBoardRoleGate() {
		assertTrue(GoalSheetApprovalPolicy.canApprove("CorporateScorecard_Assessment",
				null, null, null, Set.of("BOARD")));
		assertFalse(GoalSheetApprovalPolicy.canApprove("CorporateScorecard_Assessment",
				null, null, null, Set.of("COMPANY_SECRETARY")));
		assertFalse(GoalSheetApprovalPolicy.canApprove("CorporateScorecard_Assessment",
				null, null, null, Set.of("CS")));
		assertFalse(GoalSheetApprovalPolicy.canApprove("CorporateScorecard_Assessment",
				null, null, employee(10L, "Board Member"), Set.of()));
	}

	private Employee employee(Long id, String title) {
		Employee employee = new Employee();
		employee.setId(id);
		employee.setPositionJobTitle(title);
		return employee;
	}
}

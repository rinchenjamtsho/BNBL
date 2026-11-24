package com.pms.system.goalsheet;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;

import org.junit.jupiter.api.Test;

import com.pms.system.pms.entity.Employee;

class GoalSheetApprovalPolicyTest {

	@Test
	void boardApprovesCeoAndInternalAuditChiefSheets() {
		Employee ceo = employee("Chief Executive Officer", "CEO", "V1");
		Employee iadChief = employee("Chief, Internal Audit", "IAD", "V1");

		assertTrue(canApprove("BOARD", ceo, null));
		assertTrue(canApprove("BOARD", iadChief, null));
		assertFalse(canApprove("CEO", ceo, null));
	}

	@Test
	void ceoApprovesDirectorSheetsInsteadOfTheDirectSupervisor() {
		Employee director = employee("Director, Finance", "DIR", "V1");
		Employee ceo = employee("Chief Executive Officer", "CEO", "V2");

		assertTrue(canApprove("CEO", director, ceo));
		assertFalse(canApprove("BOARD", director, null));
	}

	@Test
	void chiefSheetsCanBeApprovedByTheirVerticalDirectorOrDirectSupervisor() {
		Employee chief = employee("Chief, Finance", "CHIEF", "V1");
		Employee director = employee("Director, Finance", "DIR", "V1");
		Employee unrelatedDirector = employee("Director, Operations", "DIR", "V2");
		Employee supervisor = employee("Supervisor", "SUP", "V3");
		chief.setManager(supervisor);

		assertTrue(canApprove("DIRECTOR", chief, director));
		assertFalse(canApprove("DIRECTOR", chief, unrelatedDirector));
		assertTrue(canApprove("SUPERVISOR", chief, supervisor));
	}

	@Test
	void corporateScorecardsRequireBoardAuthorityAndGeneralSheetsRequireSupervisor() {
		Employee employee = employee("Accounts Officer", "AO", "V1");
		Employee supervisor = employee("Supervisor", "SUP", "V1");
		employee.setManager(supervisor);

		assertTrue(GoalSheetApprovalPolicy.canApprove("CorporateScorecard_Assessment",
				null, null, null, Set.of("BOARD")));
		assertFalse(GoalSheetApprovalPolicy.canApprove("CorporateScorecard_Assessment",
				null, null, null, Set.of("COMPANY_SECRETARY")));
		assertFalse(GoalSheetApprovalPolicy.canApprove("CorporateScorecard_Assessment",
				null, null, null, Set.of("CS")));
		assertFalse(GoalSheetApprovalPolicy.canApprove("CorporateScorecard_Assessment",
				null, null, supervisor, Set.of("SUPERVISOR")));
		assertTrue(canApprove("SUPERVISOR", employee, supervisor));
		assertFalse(canApprove("OTHER", employee, employee("Peer", "PEER", "V1")));
	}

	@Test
	void companySecretaryCanStillApproveOtherBoardRoutedSheets() {
		Employee ceo = employee("Chief Executive Officer", "CEO", "V1");

		assertTrue(canApprove("COMPANY_SECRETARY", ceo, null));
	}

	private boolean canApprove(String role, Employee subject, Employee actor) {
		return GoalSheetApprovalPolicy.canApprove("GoalSheet", subject.getManager() == null
				? null : subject.getManager().getId(), subject, actor, Set.of(role));
	}

	private Employee employee(String title, String designation, String verticalCode) {
		Employee employee = new Employee();
		employee.setId((long) (title.hashCode() & 0x7fffffff));
		employee.setPositionJobTitle(title);
		employee.setDesignationCode(designation);
		employee.setVerticalCode(verticalCode);
		return employee;
	}
}

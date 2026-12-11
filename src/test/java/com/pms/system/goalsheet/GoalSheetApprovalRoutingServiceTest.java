package com.pms.system.goalsheet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.organization.service.ReportingHierarchyResolver;
import com.pms.system.pms.entity.Employee;

@ExtendWith(MockitoExtension.class)
class GoalSheetApprovalRoutingServiceTest {

	@Mock
	private EmployeeRepository employeeRepository;

	private GoalSheetApprovalRoutingService routingService;

	@BeforeEach
	void setUp() {
		routingService = new GoalSheetApprovalRoutingService(employeeRepository, new ReportingHierarchyResolver());
	}

	@Test
	void resolvesAnUnboundedApprovalChainWithoutCrossingBranchForDuplicatePositions() {
		Employee employee = employee(1L, "EMP-1", "Officer", "OFF", "BR-1", "Branch One", "D-1");
		reportTo(employee, "BM", "Branch Manager");
		Employee branchManager = employee(2L, "EMP-2", "Branch Manager", "BM", "BR-1", "Branch One", "D-1");
		reportTo(branchManager, "CHIEF", "Division Chief");
		Employee wrongBranchManager = employee(3L, "EMP-3", "Branch Manager", "BM", "BR-2", "Branch Two", "D-1");
		Employee chief = employee(4L, "EMP-4", "Division Chief", "CHIEF", "HQ", "Head Office", "D-1");
		reportTo(chief, "DIR", "Director");
		Employee director = employee(5L, "EMP-5", "Director", "DIR", null, null, null);
		reportTo(director, "CEO", "Chief Executive Officer");
		Employee ceo = employee(6L, "EMP-6", "Chief Executive Officer", "CEO", null, null, null);

		when(employeeRepository.findAll())
				.thenReturn(List.of(employee, branchManager, wrongBranchManager, chief, director, ceo));

		assertEquals(List.of(branchManager, chief, director, ceo), routingService.getApprovalChain(employee));
		assertEquals(chief, routingService.getNextAuthority(employee, branchManager.getId()));
		assertEquals(director, routingService.getNextAuthority(employee, chief.getId()));
		assertEquals(ceo, routingService.getNextAuthority(employee, director.getId()));
		assertEquals(null, routingService.getNextAuthority(employee, ceo.getId()));
	}

	@Test
	void rejectsAmbiguousSameBranchAuthoritiesInsteadOfChoosingArbitrarily() {
		Employee employee = employee(1L, "EMP-1", "Officer", "OFF", "BR-1", "Branch One", "D-1");
		reportTo(employee, "BM", "Branch Manager");
		Employee firstManager = employee(2L, "EMP-2", "Branch Manager", "BM", "BR-1", "Branch One", "D-1");
		Employee secondManager = employee(3L, "EMP-3", "Branch Manager", "BM", "BR-1", "Branch One", "D-1");
		when(employeeRepository.findAll()).thenReturn(List.of(employee, firstManager, secondManager));

		IllegalStateException error = assertThrows(IllegalStateException.class,
				() -> routingService.getApprovalChain(employee));

		assertTrue(error.getMessage().contains("Multiple employees"));
	}

	@Test
	void doesNotCrossBranchesWhenSeveralAuthoritiesMatch() {
		Employee employee = employee(1L, "EMP-1", "Officer", "OFF", "BR-1", "Branch One", "D-1");
		reportTo(employee, "BM", "Branch Manager");
		Employee firstManager = employee(2L, "EMP-2", "Branch Manager", "BM", "BR-2", "Branch Two", "D-1");
		Employee secondManager = employee(3L, "EMP-3", "Branch Manager", "BM", "BR-3", "Branch Three", "D-1");
		when(employeeRepository.findAll()).thenReturn(List.of(employee, firstManager, secondManager));

		IllegalStateException error = assertThrows(IllegalStateException.class,
				() -> routingService.getApprovalChain(employee));

		assertTrue(error.getMessage().contains("employee's branch"));
	}

	@Test
	void listsOnlyDirectReportsForGoalSettingScope() {
		Employee chief = employee(1L, "EMP-1", "Division Chief", "CHIEF", null, null, "D-1");
		Employee manager = employee(2L, "EMP-2", "Manager", "MANAGER", "BR-1", "Branch One", "D-1");
		reportTo(manager, "CHIEF", "Division Chief");
		Employee employee = employee(3L, "EMP-3", "Officer", "OFFICER", "BR-1", "Branch One", "D-1");
		reportTo(employee, "MANAGER", "Manager");
		Employee otherManager = employee(4L, "EMP-4", "Manager", "MANAGER-2", "BR-2", "Branch Two", "D-2");
		when(employeeRepository.findAll()).thenReturn(List.of(chief, manager, employee, otherManager));

		assertEquals(List.of(manager), routingService.getDirectReports(chief.getId()));
	}

	@Test
	void resolvesTitleVariantsUsingBranchAndDepartmentContext() {
		Employee employee = employee(1L, "EMP-1", "Officer", "OFF", "BR-1", "Branch One", "D-1");
		reportTo(employee, "HEAD-CREDIT", "Head Credit");
		Employee retailManager = employee(2L, "EMP-2", "Head, Retail Credit", "RETAIL", "BR-1",
				"Branch One", "D-1");
		reportTo(retailManager, "CEO", "Chief Executive Officer");
		Employee corporateManager = employee(3L, "EMP-3", "Head, Corporate Credit", "CORPORATE", "BR-1",
				"Branch One", "D-2");
		Employee ceo = employee(4L, "EMP-4", "Chief Executive Officer", "CEO", null, null, null);
		when(employeeRepository.findAll()).thenReturn(List.of(employee, retailManager, corporateManager, ceo));

		assertEquals(List.of(retailManager, ceo), routingService.getApprovalChain(employee));
	}

	@Test
	void usesDepartmentContextWhenTheAuthorityIsOutsideTheEmployeeBranch() {
		Employee branchManager = employee(1L, "EMP-1", "Branch Manager", "BM", "BR-1",
				"Branch One", "OPERATIONS");
		reportTo(branchManager, "POSITION-CHIEF-OPS", "Chief Operations Officer");
		Employee itChief = employee(2L, "EMP-2", "Chief, IT Operations", "IT-CHIEF", "HQ",
				"Corporate Office", "INFORMATION-TECHNOLOGY");
		Employee branchOperationsChief = employee(3L, "EMP-3", "Chief, Branch Operations", "OPS-CHIEF", "HQ",
				"Corporate Office", "OPERATIONS");
		reportTo(branchOperationsChief, "CEO", "Chief Executive Officer");
		Employee ceo = employee(4L, "EMP-4", "Chief Executive Officer", "CEO", "HQ",
				"Corporate Office", "EXECUTIVE");
		when(employeeRepository.findAll())
				.thenReturn(List.of(branchManager, itChief, branchOperationsChief, ceo));

		assertEquals(List.of(branchOperationsChief, ceo), routingService.getApprovalChain(branchManager));
	}

	@Test
	void detectsCyclesAndStopsCeoSheetAtItsBoardReportingAuthority() {
		Employee first = employee(1L, "EMP-1", "Officer", "OFF", "BR-1", "Branch One", "D-1");
		reportTo(first, "MAN", "Manager");
		Employee manager = employee(2L, "EMP-2", "Manager", "MAN", "BR-1", "Branch One", "D-1");
		reportTo(manager, "EMP-1", "Officer");
		when(employeeRepository.findAll()).thenReturn(List.of(first, manager));

		assertTrue(assertThrows(IllegalStateException.class,
				() -> routingService.getApprovalChain(first)).getMessage().contains("circular"));

		Employee ceo = employee(3L, "EMP-3", "Chief Executive Officer", "CEO", null, null, null);
		reportTo(ceo, "BOD", "Board of Directors");
		when(employeeRepository.findAll()).thenReturn(List.of(ceo));
		assertTrue(routingService.getApprovalChain(ceo).isEmpty());
		assertEquals(null, routingService.getNextAuthority(ceo, null));
	}

	@Test
	void configuredExecutiveWorkflowFollowsTheCeoReportingPositionInsteadOfBoardSpecialCase() {
		Employee ceo = employee(3L, "EMP-3", "Chief Executive Officer", "CEO", null, null, null);
		reportTo(ceo, "BOD", "Board of Directors");
		Employee board = employee(4L, "EMP-4", "Board of Directors", "BOD", null, null, null);
		when(employeeRepository.findAll()).thenReturn(List.of(ceo, board));

		assertEquals(List.of(board), routingService.getApprovalChain(ceo, true));
		assertEquals(null, routingService.getNextAuthority(ceo, board.getId(), true));
	}

	private Employee employee(Long id, String code, String title, String designationCode,
			String branchCode, String branch, String departmentCode) {
		Employee employee = new Employee();
		employee.setId(id);
		employee.setEmployeeCode(code);
		employee.setPositionJobTitle(title);
		employee.setDesignationCode(designationCode);
		employee.setBranchCode(branchCode);
		employee.setBranch(branch);
		employee.setDepartmentCode(departmentCode);
		return employee;
	}

	private void reportTo(Employee employee, String code, String title) {
		employee.setReportToPositionCode(code);
		employee.setReportToPosition(title);
	}
}

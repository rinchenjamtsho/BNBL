package com.pms.system.master.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.ui.ExtendedModelMap;

import com.pms.system.designation.service.DesignationService;
import com.pms.system.master.service.DesignationGroupingService;
import com.pms.system.master.service.EmployeeGroupService;
import com.pms.system.pms.dto.DesignationDTO;
import com.pms.system.pms.dto.DesignationGroupingDTO;

class DesignationGroupingControllerTest {

	@Test
	void addFormOnlyOffersDesignationsThatDoNotAlreadyHaveMappings() {
		DesignationGroupingService groupingService = mock(DesignationGroupingService.class);
		DesignationService designationService = mock(DesignationService.class);
		EmployeeGroupService employeeGroupService = mock(EmployeeGroupService.class);
		DesignationGroupingController controller = new DesignationGroupingController(
				groupingService, designationService, employeeGroupService);
		DesignationGroupingDTO existingMapping = new DesignationGroupingDTO();
		existingMapping.setDesignationCode("ACC-01");
		existingMapping.setDesignationName("Accounts Officer");
		existingMapping.setActive(false);
		when(groupingService.getAllGroupedByTitle()).thenReturn(List.of(existingMapping));
		when(designationService.getAllDesignation()).thenReturn(List.of(
				new DesignationDTO("ACC-01", "Accounts Officer"),
				new DesignationDTO("HR-01", "Human Resources Officer")));

		ExtendedModelMap model = new ExtendedModelMap();

		assertEquals("master/designation-grouping-form", controller.createForm(model));
		@SuppressWarnings("unchecked")
		List<DesignationDTO> options = (List<DesignationDTO>) model.getAttribute("designations");
		assertEquals(List.of("TITLE:HUMAN RESOURCES OFFICER"),
				options.stream().map(DesignationDTO::getDesignationCode).toList());
	}

	@Test
	void editFormKeepsItsCurrentDesignationAvailable() {
		DesignationGroupingService groupingService = mock(DesignationGroupingService.class);
		DesignationService designationService = mock(DesignationService.class);
		EmployeeGroupService employeeGroupService = mock(EmployeeGroupService.class);
		DesignationGroupingController controller = new DesignationGroupingController(
				groupingService, designationService, employeeGroupService);
		DesignationGroupingDTO existingMapping = new DesignationGroupingDTO();
		existingMapping.setDesignationCode("ACC-01");
		existingMapping.setDesignationName("Accounts Officer");
		DesignationGroupingDTO anotherMapping = new DesignationGroupingDTO();
		anotherMapping.setDesignationCode("HR-01");
		anotherMapping.setDesignationName("Human Resources Officer");
		DesignationGroupingDTO grouping = new DesignationGroupingDTO();
		grouping.setId(5L);
		grouping.setDesignationCode("TITLE:ACCOUNTS OFFICER");
		grouping.setDesignationName("Accounts Officer");
		when(groupingService.getAllGroupedByTitle()).thenReturn(List.of(existingMapping, anotherMapping));
		when(groupingService.getGroupedById(5L)).thenReturn(grouping);
		when(designationService.getAllDesignation()).thenReturn(List.of(
				new DesignationDTO("ACC-01", "Accounts Officer"),
				new DesignationDTO("HR-01", "Human Resources Officer")));

		ExtendedModelMap model = new ExtendedModelMap();

		assertEquals("master/designation-grouping-form", controller.editForm(5L, model));
		@SuppressWarnings("unchecked")
		List<DesignationDTO> options = (List<DesignationDTO>) model.getAttribute("designations");
		assertEquals(List.of("TITLE:ACCOUNTS OFFICER"),
				options.stream().map(DesignationDTO::getDesignationCode).toList());
	}
}

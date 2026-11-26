package com.pms.system.master.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.pms.system.designation.service.DesignationService;
import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.master.repository.DesignationGroupingRepository;
import com.pms.system.master.repository.EmployeeGroupRepository;
import com.pms.system.pms.dto.DesignationDTO;
import com.pms.system.pms.dto.DesignationGroupingDTO;
import com.pms.system.pms.entity.DesignationGrouping;
import com.pms.system.pms.entity.EmployeeGroup;
import com.pms.system.pms.mapper.DesignationGroupingMapper;

class DesignationGroupingServiceImplTest {

	@Test
	void listsOneMappingPerTitleAndShowsConflictingGroups() {
		DesignationGroupingRepository groupingRepository = mock(DesignationGroupingRepository.class);
		DesignationService designationService = mock(DesignationService.class);
		EmployeeGroupRepository employeeGroupRepository = mock(EmployeeGroupRepository.class);
		EmployeeRepository employeeRepository = mock(EmployeeRepository.class);
		DesignationGroupingServiceImpl service = new DesignationGroupingServiceImpl(
				groupingRepository, designationService, employeeGroupRepository, employeeRepository,
				mock(DesignationGroupingMapper.class));

		when(designationService.getAllDesignation()).thenReturn(List.of(
				designation("ACC-01", "Accounts Officer"),
				designation("ACC-02", " accounts   officer ")));
		when(groupingRepository.findAllByOrderByDesignationCodeAsc()).thenReturn(List.of(
				mapping(1L, "ACC-01", employeeGroup(2L, "GROUP_B", "Group B")),
				mapping(2L, "ACC-02", employeeGroup(3L, "GROUP_C", "Group C"))));

		List<DesignationGroupingDTO> grouped = service.getAllGroupedByTitle();

		assertEquals(1, grouped.size());
		assertEquals("Accounts Officer", grouped.get(0).getDesignationName());
		assertEquals("TITLE:ACCOUNTS OFFICER", grouped.get(0).getDesignationCode());
		assertEquals("Mixed: Group B, Group C", grouped.get(0).getGroupName());
		assertNull(grouped.get(0).getEmployeeGroupId());
	}

	@Test
	void appliesOneTitleGroupToEveryEmployeeDesignationCode() {
		DesignationGroupingRepository groupingRepository = mock(DesignationGroupingRepository.class);
		DesignationService designationService = mock(DesignationService.class);
		EmployeeGroupRepository employeeGroupRepository = mock(EmployeeGroupRepository.class);
		EmployeeRepository employeeRepository = mock(EmployeeRepository.class);
		DesignationGroupingServiceImpl service = new DesignationGroupingServiceImpl(
				groupingRepository, designationService, employeeGroupRepository, employeeRepository,
				mock(DesignationGroupingMapper.class));

		EmployeeGroup groupA = employeeGroup(1L, "GROUP_A", "Group A");
		DesignationGrouping existingOne = mapping(1L, "ACC-01", employeeGroup(2L, "GROUP_B", "Group B"));
		DesignationGrouping existingTwo = mapping(2L, "ACC-02", employeeGroup(3L, "GROUP_C", "Group C"));
		when(designationService.getAllDesignation()).thenReturn(List.of(
				designation("ACC-01", "Accounts Officer"),
				designation("ACC-02", "Accounts Officer"),
				designation("ACC-03", "Accounts Officer")));
		when(employeeGroupRepository.findById(1L)).thenReturn(Optional.of(groupA));
		when(groupingRepository.findById(1L)).thenReturn(Optional.of(existingOne));
		when(groupingRepository.findAllByDesignationCodeIn(List.of("ACC-01", "ACC-02", "ACC-03")))
				.thenReturn(List.of(existingOne, existingTwo));
		when(groupingRepository.save(any(DesignationGrouping.class)))
				.thenAnswer(invocation -> invocation.getArgument(0));

		DesignationGroupingDTO request = new DesignationGroupingDTO();
		request.setId(1L);
		request.setDesignationCode("TITLE:ACCOUNTS OFFICER");
		request.setEmployeeGroupId(1L);
		request.setActive(true);

		DesignationGroupingDTO saved = service.save(request);

		assertEquals("Accounts Officer", saved.getDesignationName());
		assertEquals("Group A", saved.getGroupName());
		assertEquals(1L, saved.getEmployeeGroupId());
		verify(groupingRepository, org.mockito.Mockito.times(3)).save(any(DesignationGrouping.class));
		assertEquals("Group A", existingOne.getEmployeeGroup().getGroupName());
		assertEquals("Group A", existingTwo.getEmployeeGroup().getGroupName());
	}

	private DesignationDTO designation(String code, String name) {
		return new DesignationDTO(code, name);
	}

	private EmployeeGroup employeeGroup(Long id, String code, String name) {
		EmployeeGroup group = new EmployeeGroup();
		group.setId(id);
		group.setGroupCode(code);
		group.setGroupName(name);
		group.setActive(true);
		return group;
	}

	private DesignationGrouping mapping(Long id, String designationCode, EmployeeGroup group) {
		DesignationGrouping mapping = new DesignationGrouping();
		mapping.setId(id);
		mapping.setDesignationCode(designationCode);
		mapping.setEmployeeGroup(group);
		mapping.setActive(true);
		return mapping;
	}
}

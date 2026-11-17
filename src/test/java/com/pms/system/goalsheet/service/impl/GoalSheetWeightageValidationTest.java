package com.pms.system.goalsheet.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.pms.system.enums.ApplicationStatus;
import com.pms.system.pms.dto.NotificationDTO;
import com.pms.system.pms.dto.GoalSheetDTO;
import com.pms.system.pms.entity.Goal;
import com.pms.system.pms.entity.GoalSheet;
import com.pms.system.pms.entity.Employee;
import com.pms.system.pms.repository.GoalRepository;
import com.pms.system.pms.repository.GoalSheetRepository;
import com.pms.system.pms.repository.PerformanceCycleRepository;
import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.master.repository.DesignationGroupingRepository;
import com.pms.system.pms.mapper.GoalSheetMapper;
import com.pms.system.audit.service.AuditLogService;
import com.pms.system.notification.service.NotificationService;
import com.pms.system.user.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class GoalSheetWeightageValidationTest {

	@Mock
	private GoalSheetRepository goalSheetRepository;
	@Mock
	private GoalRepository goalRepository;
	@Mock
	private NotificationService notificationService;
	@Mock
	private AuditLogService auditLogService;
	@Mock
	private UserRepository userRepository;
	@Mock
	private EmployeeRepository employeeRepository;
	@Mock
	private PerformanceCycleRepository performanceCycleRepository;
	@Mock
	private DesignationGroupingRepository designationGroupingRepository;
	@Mock
	private GoalSheetMapper goalSheetMapper;

	@InjectMocks
	private GoalSheetServiceImpl service;

	@Test
	void corporateScorecardCanBeCreatedWithoutAnEmployee() {
		GoalSheetDTO dto = new GoalSheetDTO();
		dto.setSheetCode("CS-2026-01");
		dto.setTemplateCode("CorporateScorecard_Assessment");
		GoalSheet entity = new GoalSheet();
		entity.setSheetCode(dto.getSheetCode());
		entity.setTemplateCode(dto.getTemplateCode());
		when(goalSheetMapper.toEntity(dto)).thenReturn(entity);
		when(goalSheetRepository.save(any(GoalSheet.class)))
				.thenAnswer(invocation -> invocation.getArgument(0));
		when(goalSheetMapper.toDTO(entity)).thenReturn(dto);

		GoalSheetDTO created = service.createGoalSheet(dto);

		assertNotNull(created);
		assertEquals(null, entity.getEmployeeId());
		verify(goalSheetRepository).save(entity);
	}

	@Test
	void standardGoalSheetStillRequiresAnEmployee() {
		GoalSheetDTO dto = new GoalSheetDTO();
		dto.setSheetCode("STD-2026-01");
		dto.setTemplateCode("STANDARD");
		GoalSheet entity = new GoalSheet();
		entity.setTemplateCode("STANDARD");
		when(goalSheetMapper.toEntity(dto)).thenReturn(entity);

		assertThrows(IllegalArgumentException.class, () -> service.createGoalSheet(dto));
	}

	@Test
	void submissionRejectsGoalWeightagesThatDoNotTotalOneHundredPercent() {
		GoalSheet sheet = draftSheet();
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(1L))
				.thenReturn(List.of(goal(60.0), goal(39.0)));

		assertThrows(IllegalStateException.class, () -> service.submitGoalSheet(1L));
		org.mockito.Mockito.verify(goalSheetRepository, org.mockito.Mockito.never()).save(sheet);
	}

	@Test
	void submissionRejectsMissingGoalWeightages() {
		GoalSheet sheet = draftSheet();
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(1L))
				.thenReturn(List.of(goal(100.0), goal(null)));

		assertThrows(IllegalStateException.class, () -> service.submitGoalSheet(1L));
		org.mockito.Mockito.verify(goalSheetRepository, org.mockito.Mockito.never()).save(sheet);
	}

	@Test
	void submissionStoresTheValidatedOneHundredPercentTotal() {
		GoalSheet sheet = draftSheet();
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(1L))
				.thenReturn(List.of(goal(60.0), goal(40.0)));

		service.submitGoalSheet(1L);

		assertEquals(100.0, sheet.getTotalWeightage());
		assertEquals(ApplicationStatus.SUBMITTED, sheet.getStatus());
		verify(goalSheetRepository).save(sheet);
	}

	@Test
	void submissionNotifiesTheAssignedSetterForReview() {
		GoalSheet sheet = draftSheet();
		sheet.setSupervisorId(7L);
		sheet.setSheetTitle("Annual goals");
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(1L)).thenReturn(List.of(goal(100.0)));
		when(employeeRepository.findById(7L)).thenReturn(Optional.of(new Employee()));

		service.submitGoalSheet(1L);

		ArgumentCaptor<NotificationDTO> notificationCaptor = ArgumentCaptor.forClass(NotificationDTO.class);
		verify(notificationService).createNotification(notificationCaptor.capture());
		assertEquals(7L, notificationCaptor.getValue().getEmployeeId());
		assertEquals("Goal sheet approval required", notificationCaptor.getValue().getSubject());
	}

	private GoalSheet draftSheet() {
		GoalSheet sheet = new GoalSheet();
		sheet.setId(1L);
		sheet.setSheetTitle("Annual goals");
		sheet.setStatus(ApplicationStatus.DRAFT);
		return sheet;
	}

	private Goal goal(Double weightage) {
		Goal goal = new Goal();
		goal.setWeightage(weightage);
		return goal;
	}
}

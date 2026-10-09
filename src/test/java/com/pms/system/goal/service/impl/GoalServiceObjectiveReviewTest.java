package com.pms.system.goal.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.pms.system.audit.service.AuditLogService;
import com.pms.system.enums.ApplicationStatus;
import com.pms.system.enums.GoalReviewStatus;
import com.pms.system.goal.service.impl.GoalServiceImpl;
import com.pms.system.notification.service.NotificationService;
import com.pms.system.pms.dto.GoalDTO;
import com.pms.system.pms.entity.Goal;
import com.pms.system.pms.entity.GoalSheet;
import com.pms.system.pms.mapper.GoalMapper;
import com.pms.system.pms.repository.BscPerspectiveRepository;
import com.pms.system.pms.repository.GoalRepository;
import com.pms.system.pms.repository.GoalSheetRepository;
import com.pms.system.pms.repository.OkrRepository;
import com.pms.system.pms.repository.RatingScaleRepository;
import com.pms.system.pms.repository.StrategicObjectiveRepository;
import com.pms.system.pms.repository.TaskRepository;
import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.user.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class GoalServiceObjectiveReviewTest {

	@Mock
	private GoalRepository goalRepository;
	@Mock
	private GoalSheetRepository goalSheetRepository;
	@Mock
	private TaskRepository taskRepository;
	@Mock
	private EmployeeRepository employeeRepository;
	@Mock
	private RatingScaleRepository ratingScaleRepository;
	@Mock
	private StrategicObjectiveRepository strategicObjectiveRepository;
	@Mock
	private OkrRepository okrRepository;
	@Mock
	private BscPerspectiveRepository bscPerspectiveRepository;
	@Mock
	private GoalMapper goalMapper;
	@Mock
	private AuditLogService auditLogService;
	@Mock
	private UserRepository userRepository;
	@Mock
	private NotificationService notificationService;

	@InjectMocks
	private GoalServiceImpl goalService;

	@Test
	void acceptingLastObjectiveAcceptsSheetAndLocksObjective() {
		GoalSheet sheet = sheet(ApplicationStatus.APPROVED);
		Goal goal = goal(GoalReviewStatus.PENDING);
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findById(2L)).thenReturn(Optional.of(goal));
		when(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(1L)).thenReturn(List.of(goal));

		goalService.acceptGoalObjective(1L, 2L);

		assertEquals(GoalReviewStatus.ACCEPTED, goal.getEmployeeReviewStatus());
		assertEquals(ApplicationStatus.ACCEPTED, sheet.getStatus());
		verify(goalSheetRepository).save(sheet);
	}

	@Test
	void acceptingOneOfSeveralObjectivesLeavesSheetOpenForPointwiseReview() {
		GoalSheet sheet = sheet(ApplicationStatus.APPROVED);
		Goal acceptedGoal = goal(GoalReviewStatus.PENDING);
		Goal pendingGoal = goal(GoalReviewStatus.PENDING);
		pendingGoal.setId(3L);
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findById(2L)).thenReturn(Optional.of(acceptedGoal));
		when(goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(1L)).thenReturn(List.of(acceptedGoal, pendingGoal));

		goalService.acceptGoalObjective(1L, 2L);

		assertEquals(GoalReviewStatus.ACCEPTED, acceptedGoal.getEmployeeReviewStatus());
		assertEquals(GoalReviewStatus.PENDING, pendingGoal.getEmployeeReviewStatus());
		assertEquals(ApplicationStatus.APPROVED, sheet.getStatus());
	}

	@Test
	void returningObjectiveRequiresReasonAndRecordsRevisionState() {
		GoalSheet sheet = sheet(ApplicationStatus.APPROVED);
		Goal goal = goal(GoalReviewStatus.PENDING);
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findById(2L)).thenReturn(Optional.of(goal));

		assertThrows(IllegalArgumentException.class,
				() -> goalService.requestGoalObjectiveRevision(1L, 2L, "  "));
		goalService.requestGoalObjectiveRevision(1L, 2L, "Please clarify the target.");

		assertEquals(GoalReviewStatus.REVISION_REQUESTED, goal.getEmployeeReviewStatus());
		assertEquals("Please clarify the target.", goal.getEmployeeReviewComments());
		assertEquals(ApplicationStatus.APPROVED, sheet.getStatus());
	}

	@Test
	void acceptedObjectiveCannotBeEdited() {
		GoalSheet sheet = sheet(ApplicationStatus.APPROVED);
		Goal goal = goal(GoalReviewStatus.ACCEPTED);
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findById(2L)).thenReturn(Optional.of(goal));

		GoalDTO update = new GoalDTO();
		update.setId(2L);
		assertThrows(IllegalStateException.class, () -> goalService.saveGoalSheetGoal(1L, update));
	}

	@Test
	void savingReturnedObjectiveResetsItForEmployeeReview() {
		GoalSheet sheet = sheet(ApplicationStatus.APPROVED);
		Goal goal = goal(GoalReviewStatus.REVISION_REQUESTED);
		goal.setEmployeeReviewComments("Old feedback");
		goal.setEmployeeReviewedAt(LocalDateTime.now());
		when(goalSheetRepository.findById(1L)).thenReturn(Optional.of(sheet));
		when(goalRepository.findById(2L)).thenReturn(Optional.of(goal));
		when(employeeRepository.findById(3L)).thenReturn(Optional.empty());
		when(goalRepository.save(any(Goal.class))).thenAnswer(invocation -> invocation.getArgument(0));
		when(goalMapper.toDTO(goal)).thenReturn(new GoalDTO());

		GoalDTO update = new GoalDTO();
		update.setId(2L);
		update.setGoalTitle("Updated objective");
		update.setMeasures("Revised measure");
		update.setTarget("Revised target");
		goalService.saveGoalSheetGoal(1L, update);

		assertEquals(GoalReviewStatus.PENDING, goal.getEmployeeReviewStatus());
		assertEquals("Old feedback", goal.getEmployeeReviewComments());
		org.junit.jupiter.api.Assertions.assertNotNull(goal.getEmployeeReviewedAt());
	}

	private static GoalSheet sheet(ApplicationStatus status) {
		GoalSheet sheet = new GoalSheet();
		sheet.setId(1L);
		sheet.setEmployeeId(3L);
		sheet.setStatus(status);
		return sheet;
	}

	private static Goal goal(GoalReviewStatus status) {
		Goal goal = new Goal();
		goal.setId(2L);
		goal.setGoalSheetId(1L);
		goal.setEmployeeReviewStatus(status);
		goal.setProgressPercentage(0.0);
		return goal;
	}
}

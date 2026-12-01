package com.pms.system.feedbackrequest.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.enums.EmploymentStatus;
import com.pms.system.enums.AppraisalCycleType;
import com.pms.system.enums.PerformanceGroup;
import com.pms.system.enums.PerformanceCycleStatus;
import com.pms.system.feedback.service.FeedbackQuestionService;
import com.pms.system.master.repository.DesignationGroupingRepository;
import com.pms.system.notification.service.NotificationService;
import com.pms.system.pms.entity.Employee;
import com.pms.system.pms.entity.EmployeeGroup;
import com.pms.system.pms.entity.FeedbackCycle;
import com.pms.system.pms.entity.FeedbackQuestion;
import com.pms.system.pms.entity.FeedbackRequest;
import com.pms.system.pms.entity.FeedbackRequestReviewer;
import com.pms.system.pms.entity.PerformanceCycle;
import com.pms.system.pms.dto.FeedbackCycleDTO;
import com.pms.system.pms.repository.FeedbackRepository;
import com.pms.system.pms.repository.FeedbackRequestRepository;
import com.pms.system.pms.repository.FeedbackRequestReviewerRepository;
import com.pms.system.pms.repository.FeedbackCycleRepository;
import com.pms.system.pms.repository.FeedbackQuestionRepository;
import com.pms.system.pms.repository.GoalSheetRepository;
import com.pms.system.pms.repository.PerformanceCycleRepository;
import com.pms.system.pms.repository.PerformancePlanRepository;
import com.pms.system.pms.repository.PerformanceReviewRepository;
import com.pms.system.pms.mapper.FeedbackRequestMapper;

@ExtendWith(MockitoExtension.class)
class FeedbackRequestServiceIndependent360Test {

	@Mock private FeedbackRequestRepository feedbackRequestRepository;
	@Mock private FeedbackRequestReviewerRepository reviewerRepository;
	@Mock private FeedbackRepository feedbackRepository;
	@Mock private FeedbackQuestionRepository feedbackQuestionRepository;
	@Mock private FeedbackQuestionService feedbackQuestionService;
	@Mock private NotificationService notificationService;
	@Mock private EmployeeRepository employeeRepository;
	@Mock private DesignationGroupingRepository designationGroupingRepository;
	@Mock private GoalSheetRepository goalSheetRepository;
	@Mock private PerformancePlanRepository performancePlanRepository;
	@Mock private PerformanceReviewRepository performanceReviewRepository;
	@Mock private FeedbackCycleRepository feedbackCycleRepository;
	@Mock private PerformanceCycleRepository performanceCycleRepository;
	@Mock private FeedbackRequestMapper feedbackRequestMapper;

	@InjectMocks private FeedbackRequestServiceImpl service;

	@Test
	void listsOnlyAnnualPerformanceCyclesInPlanningOpen() {
		PerformanceCycle annualCycle = performanceCycle(80L, AppraisalCycleType.ANNUAL);
		PerformanceCycle quarterlyCycle = performanceCycle(81L, AppraisalCycleType.QUARTERLY);
		when(performanceCycleRepository.findActiveByStatus(PerformanceCycleStatus.PLANNING_OPEN))
				.thenReturn(List.of(annualCycle, quarterlyCycle));

		List<FeedbackCycleDTO> cycles = service.getAnnual360Cycles();

		assertEquals(1, cycles.size());
		assertEquals(80L, cycles.get(0).getId());
		assertEquals(2026, cycles.get(0).getCycleYear());
		assertEquals("PLANNING_OPEN", cycles.get(0).getPerformanceCycleStatus());
		assertEquals("DRAFT", cycles.get(0).getStatus());
	}

	@Test
	void assignsFeedbackDirectlyToTheAnnualPerformanceCycle() {
		PerformanceCycle cycle = performanceCycle(80L, AppraisalCycleType.ANNUAL);
		Employee subject = employee(1L, "Group B employee");
		subject.setEmployeeGroup(group(1L, "B"));
		when(performanceCycleRepository.findById(80L)).thenReturn(Optional.of(cycle));
		when(employeeRepository.findAll()).thenReturn(List.of(subject));
		when(feedbackRequestRepository.findByContextTypeAndContextIdAndFeedbackType(
				"PERFORMANCE_CYCLE", 80L, "360")).thenReturn(new java.util.ArrayList<>());
		when(feedbackRequestRepository.existsByRequestCode(anyString())).thenReturn(false);
		when(feedbackRequestRepository.save(any(FeedbackRequest.class))).thenAnswer(invocation -> {
			FeedbackRequest request = invocation.getArgument(0);
			request.setId(100L);
			return request;
		});

		service.assignAnnual360ForCycle(80L, "hr");

		ArgumentCaptor<FeedbackRequest> requestCaptor = ArgumentCaptor.forClass(FeedbackRequest.class);
		verify(feedbackRequestRepository).save(requestCaptor.capture());
		assertEquals("PERFORMANCE_CYCLE", requestCaptor.getValue().getContextType());
		assertEquals(80L, requestCaptor.getValue().getContextId());
		assertEquals(cycle.getEndDate().atTime(23, 59, 59), requestCaptor.getValue().getDeadline());
		assertEquals("NOMINATIONS", cycle.getAnnual360Status());
		verify(performanceCycleRepository).save(cycle);
	}

	@Test
	void randomlyAssignsTenActiveEmployeesAndSelfForExecutives() {
		FeedbackCycle cycle = new FeedbackCycle();
		cycle.setId(50L);
		cycle.setCycleName("2026 Annual Cycle");
		cycle.setCycleYear(2026);
		cycle.setStartDate(LocalDate.of(2026, 1, 1));
		cycle.setSubmissionDeadline(LocalDate.of(2026, 12, 31));
		cycle.setStatus("DRAFT");

		Employee ceo = employee(1L, "CEO");
		EmployeeGroup group = new EmployeeGroup();
		group.setGroupCode("A");
		ceo.setEmployeeGroup(group);
		ceo.setPositionJobTitle("CEO");
		List<Employee> subordinates = new java.util.ArrayList<>(java.util.stream.LongStream.rangeClosed(2L, 16L)
				.mapToObj(id -> employee(id, "Employee " + id)).toList());
		subordinates.forEach(subordinate -> subordinate.setEmploymentStatus(EmploymentStatus.ACTIVE));
		Employee inactiveSubordinate = employee(30L, "Inactive subordinate");
		inactiveSubordinate.setEmploymentStatus(EmploymentStatus.INACTIVE);
		subordinates.add(inactiveSubordinate);
		Employee indirectSubordinate = employee(20L, "Indirect subordinate");
		indirectSubordinate.setEmploymentStatus(EmploymentStatus.ACTIVE);
		List<Employee> allEmployees = new java.util.ArrayList<>();
		allEmployees.add(ceo);
		allEmployees.addAll(subordinates);
		allEmployees.add(indirectSubordinate);

		when(feedbackCycleRepository.findById(50L)).thenReturn(Optional.of(cycle));
		when(employeeRepository.findAll()).thenReturn(allEmployees);
		when(feedbackRequestRepository.findByContextTypeAndContextIdAndFeedbackType(
				"FEEDBACK_CYCLE", 50L, "360")).thenReturn(new java.util.ArrayList<>());
		when(feedbackRequestRepository.existsByRequestCode(anyString())).thenReturn(false);
		when(feedbackRequestRepository.save(any(FeedbackRequest.class))).thenAnswer(invocation -> {
			FeedbackRequest request = invocation.getArgument(0);
			request.setId(100L);
			return request;
		});

		service.assignAnnual360ForCycle(50L, "hr");

		ArgumentCaptor<FeedbackRequest> requestCaptor = ArgumentCaptor.forClass(FeedbackRequest.class);
		verify(feedbackRequestRepository).save(requestCaptor.capture());
		FeedbackRequest request = requestCaptor.getValue();
		assertEquals("FEEDBACK_CYCLE", request.getContextType());
		assertEquals(50L, request.getContextId());
		assertEquals("FB" + LocalDate.now().format(java.time.format.DateTimeFormatter.BASIC_ISO_DATE) + "001",
				request.getRequestCode());

		ArgumentCaptor<FeedbackRequestReviewer> assignmentCaptor =
				ArgumentCaptor.forClass(FeedbackRequestReviewer.class);
		verify(reviewerRepository, org.mockito.Mockito.times(11)).save(assignmentCaptor.capture());
		List<FeedbackRequestReviewer> assignments = assignmentCaptor.getAllValues();
		List<Long> selectedSubordinates = assignments.stream()
				.filter(item -> "SUBORDINATE".equals(item.getReviewerType()))
				.map(FeedbackRequestReviewer::getReviewerId).toList();
		assertEquals(10, selectedSubordinates.size());
		assertTrue(selectedSubordinates.stream().allMatch(id -> (id >= 2L && id <= 16L) || id.equals(20L)),
				"Every selected rater must be an active employee.");
		assertTrue(assignments.stream().noneMatch(item -> item.getReviewerId().equals(30L)),
				"Inactive reporting-line employees must not be assigned.");
		assertEquals(1, assignments.stream().filter(item -> "SELF".equals(item.getReviewerType())).count());
		assertEquals(1L, assignments.stream().filter(item -> "SELF".equals(item.getReviewerType()))
				.findFirst().orElseThrow().getReviewerId());
		assertEquals("NOMINATIONS", cycle.getStatus());
		verify(notificationService, never()).createNotification(any());
	}

	@Test
	void opensAndInvitesOnlyTheSelectedAssignmentFromNominations() {
		FeedbackCycle cycle = new FeedbackCycle();
		cycle.setId(50L);
		cycle.setCycleName("2026 Annual Cycle");
		cycle.setCycleYear(2026);
		cycle.setStartDate(LocalDate.now().minusDays(1));
		cycle.setSubmissionDeadline(LocalDate.now().plusDays(10));
		cycle.setStatus("NOMINATIONS");

		Employee ceo = employee(1L, "CEO");
		EmployeeGroup group = new EmployeeGroup();
		group.setGroupCode("A");
		ceo.setEmployeeGroup(group);
		List<Employee> directReports = java.util.stream.LongStream.rangeClosed(2L, 10L)
				.mapToObj(id -> employee(id, "Direct report " + id)).toList();
		List<Employee> indirectReports = List.of(employee(11L, "Indirect report"));
		FeedbackRequest request = new FeedbackRequest();
		request.setId(100L);
		request.setEmployeeId(1L);
		request.setContextType("FEEDBACK_CYCLE");
		request.setContextId(50L);
		request.setFeedbackType("360");
		request.setStatus("NOMINATIONS");
		List<FeedbackRequestReviewer> assignments = new java.util.ArrayList<>();
		java.util.stream.LongStream.rangeClosed(2L, 10L)
				.mapToObj(id -> assignment(request, id, "SUBORDINATE")).forEach(assignments::add);
		assignments.add(assignment(request, 11L, "SUBORDINATE"));
		assignments.add(assignment(request, 1L, "SELF"));

		when(feedbackCycleRepository.findById(50L)).thenReturn(Optional.of(cycle));
		when(feedbackRequestRepository.findById(100L)).thenReturn(Optional.of(request));
		when(feedbackQuestionRepository.findByActiveTrueOrderByDisplayOrderAscIdAsc())
				.thenReturn(List.of(new FeedbackQuestion()));
		when(reviewerRepository.findByFeedbackRequestId(100L)).thenReturn(assignments);
		when(employeeRepository.findById(1L)).thenReturn(Optional.of(ceo));
		List<Employee> allEmployees = new java.util.ArrayList<>(directReports);
		allEmployees.addAll(indirectReports);
		when(employeeRepository.findAll()).thenReturn(allEmployees);

		service.openAnnual360Assignment(100L, "hr");

		assertEquals("OPEN", cycle.getStatus());
		assertEquals("PENDING", request.getStatus());
		verify(feedbackQuestionService).snapshotQuestionsForRequests(List.of(request));
		verify(feedbackCycleRepository).save(cycle);
		verify(notificationService, org.mockito.Mockito.times(11)).createNotification(any());
	}

	@Test
	void openingAnAssignmentInvitesOnlyTheSelectedAppraiseeInAnAlreadyOpenCycle() {
		FeedbackCycle cycle = new FeedbackCycle();
		cycle.setId(50L);
		cycle.setCycleName("2026 Annual Cycle");
		cycle.setStartDate(LocalDate.now().minusDays(1));
		cycle.setSubmissionDeadline(LocalDate.now().plusDays(10));
		cycle.setStatus("OPEN");

		Employee ceo = employee(1L, "CEO");
		ceo.setEmployeeGroup(group(1L, "A"));
		List<Employee> directReports = java.util.stream.LongStream.rangeClosed(2L, 10L)
				.mapToObj(id -> employee(id, "Direct report " + id)).toList();
		Employee indirectReport = employee(11L, "Indirect report");
		FeedbackRequest request = new FeedbackRequest();
		request.setId(100L);
		request.setEmployeeId(1L);
		request.setContextType("FEEDBACK_CYCLE");
		request.setContextId(50L);
		request.setFeedbackType("360");
		request.setStatus("NOMINATIONS");
		List<FeedbackRequestReviewer> assignments = new java.util.ArrayList<>();
		java.util.stream.LongStream.rangeClosed(2L, 10L)
				.mapToObj(id -> assignment(request, id, "SUBORDINATE")).forEach(assignments::add);
		assignments.add(assignment(request, 11L, "SUBORDINATE"));
		assignments.add(assignment(request, 1L, "SELF"));

		FeedbackRequest remainingRequest = new FeedbackRequest();
		remainingRequest.setId(101L);
		remainingRequest.setEmployeeId(12L);
		remainingRequest.setContextType("FEEDBACK_CYCLE");
		remainingRequest.setContextId(50L);
		remainingRequest.setFeedbackType("360");
		remainingRequest.setStatus("NOMINATIONS");

		when(feedbackCycleRepository.findById(50L)).thenReturn(Optional.of(cycle));
		when(feedbackRequestRepository.findById(100L)).thenReturn(Optional.of(request));
		when(feedbackQuestionRepository.findByActiveTrueOrderByDisplayOrderAscIdAsc())
				.thenReturn(List.of(new FeedbackQuestion()));
		when(reviewerRepository.findByFeedbackRequestId(100L)).thenReturn(assignments);
		when(employeeRepository.findById(1L)).thenReturn(Optional.of(ceo));
		List<Employee> allEmployees = new java.util.ArrayList<>(directReports);
		allEmployees.add(indirectReport);
		when(employeeRepository.findAll()).thenReturn(allEmployees);

		service.openAnnual360Assignment(100L, "hr");

		assertEquals("OPEN", cycle.getStatus());
		assertEquals("PENDING", request.getStatus());
		assertEquals("NOMINATIONS", remainingRequest.getStatus());
		verify(feedbackQuestionService).snapshotQuestionsForRequests(List.of(request));
		verify(notificationService, org.mockito.Mockito.times(11)).createNotification(any());
	}

	@Test
	void closesCycleAndExpiresAssignmentsThatWereNeverOpened() {
		FeedbackCycle cycle = new FeedbackCycle();
		cycle.setId(50L);
		cycle.setStatus("OPEN");
		FeedbackRequest request = new FeedbackRequest();
		request.setStatus("NOMINATIONS");

		when(feedbackCycleRepository.findById(50L)).thenReturn(Optional.of(cycle));
		when(feedbackRequestRepository.findByContextTypeAndContextIdAndFeedbackType(
				"FEEDBACK_CYCLE", 50L, "360")).thenReturn(List.of(request));

		service.closeAnnual360Cycle(50L, "hr");

		assertEquals("CLOSED", cycle.getStatus());
		assertEquals("EXPIRED", request.getStatus());
		verify(feedbackCycleRepository).save(cycle);
		verify(feedbackRequestRepository).save(request);
	}

	@Test
	void doesNotOpenAssignmentWithoutTenEligibleActiveEmployees() {
		FeedbackCycle cycle = new FeedbackCycle();
		cycle.setId(50L);
		cycle.setCycleName("2026 Annual Cycle");
		cycle.setStartDate(LocalDate.now().minusDays(1));
		cycle.setSubmissionDeadline(LocalDate.now().plusDays(10));
		cycle.setStatus("NOMINATIONS");

		Employee ceo = employee(1L, "CEO");
		ceo.setEmployeeGroup(group(1L, "A"));
		List<Employee> directReports = java.util.stream.LongStream.rangeClosed(2L, 10L)
				.mapToObj(id -> employee(id, "Direct report " + id)).toList();
		FeedbackRequest request = new FeedbackRequest();
		request.setId(100L);
		request.setEmployeeId(1L);
		request.setContextType("FEEDBACK_CYCLE");
		request.setContextId(50L);
		request.setFeedbackType("360");
		request.setStatus("NOMINATIONS");
		List<FeedbackRequestReviewer> assignments = new java.util.ArrayList<>();
		directReports.stream().map(report -> assignment(request, report.getId(), "SUBORDINATE"))
				.forEach(assignments::add);
		assignments.add(assignment(request, 1L, "SELF"));

		when(feedbackCycleRepository.findById(50L)).thenReturn(Optional.of(cycle));
		when(feedbackRequestRepository.findById(100L)).thenReturn(Optional.of(request));
		when(feedbackQuestionRepository.findByActiveTrueOrderByDisplayOrderAscIdAsc())
				.thenReturn(List.of(new FeedbackQuestion()));
		when(reviewerRepository.findByFeedbackRequestId(100L)).thenReturn(assignments);
		when(employeeRepository.findById(1L)).thenReturn(Optional.of(ceo));
		when(employeeRepository.findAll()).thenReturn(directReports);

		IllegalStateException exception = assertThrows(IllegalStateException.class,
				() -> service.openAnnual360Assignment(100L, "hr"));

		assertTrue(exception.getMessage().contains("exactly 10 selected active employees"));
		assertTrue(exception.getMessage().contains("E1 (Group A): 9/10 selected active external raters"));
		assertEquals("NOMINATIONS", cycle.getStatus());
		assertEquals("NOMINATIONS", request.getStatus());
		verify(notificationService, never()).createNotification(any());
	}

	@Test
	void offersActivePeersAcrossDesignationAndEquivalentGroupRecords() {
		EmployeeGroup groupB = new EmployeeGroup();
		groupB.setId(2L);
		groupB.setGroupCode("GROUP_B");
		Employee subject = employee(1L, "Appraisee");
		subject.setEmployeeGroup(groupB);
		subject.setPositionJobTitle("Branch Manager");
		Employee peerOne = employee(2L, "Peer One");
		peerOne.setEmployeeGroup(group(2L, "B"));
		peerOne.setPositionJobTitle("Chief");
		Employee peerTwo = employee(3L, "Peer Two");
		peerTwo.setEmployeeGroup(group(22L, "GROUP_B"));
		peerTwo.setPositionJobTitle("Regional Manager");
		Employee peerThree = employee(6L, "Peer Three");
		peerThree.setEmployeeGroup(group(23L, "Group B"));
		Employee inactivePeer = employee(4L, "Inactive Peer");
		inactivePeer.setEmployeeGroup(group(24L, "B"));
		inactivePeer.setEmploymentStatus(com.pms.system.enums.EmploymentStatus.INACTIVE);
		EmployeeGroup groupC = new EmployeeGroup();
		groupC.setId(3L);
		groupC.setGroupCode("C");
		Employee differentGroupEmployee = employee(5L, "Different Group");
		differentGroupEmployee.setEmployeeGroup(groupC);

		FeedbackRequest request = new FeedbackRequest();
		request.setId(100L);
		request.setEmployeeId(1L);
		request.setFeedbackType("360");
		request.setContextType("FEEDBACK_CYCLE");

		when(feedbackRequestRepository.findById(100L)).thenReturn(Optional.of(request));
		when(employeeRepository.findById(1L)).thenReturn(Optional.of(subject));
		when(employeeRepository.findByManagerId(1L)).thenReturn(List.of());
		when(employeeRepository.findAll()).thenReturn(
				List.of(subject, peerOne, peerTwo, peerThree, inactivePeer, differentGroupEmployee));

		List<Employee> peers = service.getAnnual360NominationCandidates(100L).getPeers();
		List<Employee> additionalRaters = service.getAnnual360NominationCandidates(100L).getSupervisors();

		assertEquals(3, peers.size());
		assertTrue(peers.stream().allMatch(peer -> "B".equals(PerformanceGroup.from(peer.getEmployeeGroup())
				.map(PerformanceGroup::name).orElse(""))));
		assertTrue(peers.stream().noneMatch(peer -> peer.getId().equals(4L)));
		assertTrue(additionalRaters.stream().anyMatch(rater -> rater.getId().equals(5L)),
				"Active non-executive employees from other groups should be selectable as additional raters.");
		assertTrue(additionalRaters.stream().noneMatch(rater -> rater.getId().equals(4L)),
				"Inactive employees must not be selectable.");
	}

	@Test
	void offersExecutiveNomineesFromAnyDepartmentAndDesignation() {
		Employee subject = employee(1L, "Director");
		subject.setEmployeeGroup(group(1L, "A"));
		Employee candidate = employee(2L, "Candidate");
		candidate.setDepartment("Finance");
		candidate.setPositionJobTitle("Chief");
		Employee inactive = employee(3L, "Inactive");
		inactive.setEmploymentStatus(EmploymentStatus.INACTIVE);
		inactive.setDepartment("Operations");
		FeedbackRequest request = new FeedbackRequest();
		request.setId(100L);
		request.setEmployeeId(1L);
		request.setFeedbackType("360");
		request.setContextType("FEEDBACK_CYCLE");

		when(feedbackRequestRepository.findById(100L)).thenReturn(Optional.of(request));
		when(employeeRepository.findById(1L)).thenReturn(Optional.of(subject));
		when(employeeRepository.findAll()).thenReturn(List.of(subject, candidate, inactive));

		List<Employee> candidates = service.getAnnual360NominationCandidates(100L).getSubordinates();

		assertEquals(List.of(candidate), candidates);
		assertEquals("Finance", candidates.get(0).getDepartment());
		assertEquals("Chief", candidates.get(0).getPositionJobTitle());
	}

	@Test
	void includesActiveLowerGroupsAsRelevantGroupBSubordinatesAcrossDepartments() {
		EmployeeGroup groupB = group(2L, "B");
		EmployeeGroup groupC = group(3L, "C");
		EmployeeGroup groupD = group(4L, "D");
		Employee subject = employee(1L, "Branch Manager");
		subject.setEmployeeGroup(groupB);
		subject.setDepartment("Department 8");
		Employee directReport = employee(2L, "Direct Report");
		directReport.setEmployeeGroup(groupC);
		Employee departmentEmployee = employee(3L, "Department Employee");
		departmentEmployee.setEmployeeGroup(groupC);
		Employee secondDepartmentEmployee = employee(4L, "Second Department Employee");
		secondDepartmentEmployee.setEmployeeGroup(groupD);
		secondDepartmentEmployee.setDepartment("Department 9");
		Employee inactiveDepartmentEmployee = employee(5L, "Inactive Employee");
		inactiveDepartmentEmployee.setEmployeeGroup(groupC);
		inactiveDepartmentEmployee.setEmploymentStatus(com.pms.system.enums.EmploymentStatus.INACTIVE);
		Employee sameGroupEmployee = employee(6L, "Same Group Employee");
		sameGroupEmployee.setEmployeeGroup(groupB);

		FeedbackRequest request = new FeedbackRequest();
		request.setId(100L);
		request.setEmployeeId(1L);
		request.setFeedbackType("360");
		request.setContextType("FEEDBACK_CYCLE");

		when(feedbackRequestRepository.findById(100L)).thenReturn(Optional.of(request));
		when(employeeRepository.findById(1L)).thenReturn(Optional.of(subject));
		when(employeeRepository.findByManagerId(1L)).thenReturn(List.of(directReport));
		when(employeeRepository.findByManagerId(2L)).thenReturn(List.of());
		when(employeeRepository.findAll()).thenReturn(List.of(subject, directReport,
				departmentEmployee, secondDepartmentEmployee, inactiveDepartmentEmployee, sameGroupEmployee));

		List<Employee> subordinates = service.getAnnual360NominationCandidates(100L).getSubordinates();

		assertEquals(List.of(2L, 3L, 4L), subordinates.stream().map(Employee::getId).toList());
	}

	@Test
	void generatesGroupBAppraiseeRequestWithoutAutoAssigningEvaluators() {
		FeedbackCycle cycle = new FeedbackCycle();
		cycle.setId(50L);
		cycle.setCycleYear(2026);
		cycle.setCycleName("Annual 360");
		cycle.setStatus("DRAFT");
		cycle.setSubmissionDeadline(LocalDate.of(2026, 12, 31));
		EmployeeGroup groupB = new EmployeeGroup();
		groupB.setId(2L);
		groupB.setGroupCode("B");
		Employee subject = employee(1L, "EMP003");
		subject.setEmployeeCode("EMP003");
		subject.setEmployeeGroup(groupB);

		when(feedbackCycleRepository.findById(50L)).thenReturn(Optional.of(cycle));
		when(feedbackRequestRepository.findByContextTypeAndContextIdAndFeedbackType(
				"FEEDBACK_CYCLE", 50L, "360")).thenReturn(List.of());
		when(employeeRepository.findAll()).thenReturn(List.of(subject));

		when(feedbackRequestRepository.existsByRequestCode(anyString())).thenReturn(false);
		when(feedbackRequestRepository.save(any(FeedbackRequest.class))).thenAnswer(invocation -> {
			FeedbackRequest request = invocation.getArgument(0);
			request.setId(100L);
			return request;
		});

		String summary = service.assignAnnual360ForCycle(50L, "hr");

		assertTrue(summary.contains("1 created/refreshed"), summary);
		assertTrue(summary.contains("Review each Group B appraisee below and assign their evaluators"), summary);
		ArgumentCaptor<FeedbackRequestReviewer> reviewerCaptor =
				ArgumentCaptor.forClass(FeedbackRequestReviewer.class);
		verify(reviewerRepository).save(reviewerCaptor.capture());
		assertEquals(1L, reviewerCaptor.getValue().getReviewerId());
		assertEquals("SELF", reviewerCaptor.getValue().getReviewerType());
	}

	@Test
	void refreshPreservesHrSelectedGroupBNomineesAndAddsMissingSelfAssessment() {
		FeedbackCycle cycle = new FeedbackCycle();
		cycle.setId(50L);
		cycle.setCycleYear(2026);
		cycle.setCycleName("Annual 360");
		cycle.setStatus("NOMINATIONS");
		cycle.setSubmissionDeadline(LocalDate.of(2026, 12, 31));
		EmployeeGroup groupB = new EmployeeGroup();
		groupB.setId(2L);
		groupB.setGroupCode("B");
		Employee subject = employee(1L, "EMP003");
		subject.setEmployeeGroup(groupB);
		FeedbackRequest request = new FeedbackRequest();
		request.setId(100L);
		request.setEmployeeId(1L);
		request.setFeedbackType("360");
		request.setContextType("FEEDBACK_CYCLE");
		request.setContextId(50L);
		request.setStatus("NOMINATIONS");
		FeedbackRequestReviewer peerNomination = assignment(request, 2L, "PEER");

		when(feedbackCycleRepository.findById(50L)).thenReturn(Optional.of(cycle));
		when(feedbackRequestRepository.findByContextTypeAndContextIdAndFeedbackType(
				"FEEDBACK_CYCLE", 50L, "360")).thenReturn(new java.util.ArrayList<>(List.of(request)));
		when(employeeRepository.findAll()).thenReturn(List.of(subject));
		when(feedbackRepository.existsByFeedbackRequestId(100L)).thenReturn(false);
		when(reviewerRepository.findByFeedbackRequestId(100L)).thenReturn(List.of(peerNomination));

		String summary = service.assignAnnual360ForCycle(50L, "hr");

		assertTrue(summary.contains("1 created/refreshed, 0 with existing responses preserved"), summary);
		verify(reviewerRepository).save(any(FeedbackRequestReviewer.class));
		verify(reviewerRepository, never()).deleteByFeedbackRequestId(100L);
	}

	private Employee employee(Long id, String name) {
		Employee employee = new Employee();
		employee.setId(id);
		employee.setEmployeeCode("E" + id);
		employee.setEmployeeName(name);
		return employee;
	}

	private PerformanceCycle performanceCycle(Long id, AppraisalCycleType type) {
		PerformanceCycle cycle = new PerformanceCycle();
		cycle.setId(id);
		cycle.setCycleCode("PC-" + id);
		cycle.setCycleName("Annual Performance Cycle " + 2026);
		cycle.setCycleType(type);
		cycle.setPerformanceYear(2026);
		cycle.setStartDate(LocalDate.of(2026, 1, 1));
		cycle.setEndDate(LocalDate.of(2026, 12, 31));
		cycle.setStatus(PerformanceCycleStatus.PLANNING_OPEN);
		cycle.setActive(true);
		return cycle;
	}

	private EmployeeGroup group(Long id, String code) {
		EmployeeGroup group = new EmployeeGroup();
		group.setId(id);
		group.setGroupCode(code);
		return group;
	}

	private FeedbackRequestReviewer assignment(FeedbackRequest request, Long reviewerId, String role) {
		FeedbackRequestReviewer assignment = new FeedbackRequestReviewer();
		assignment.setFeedbackRequest(request);
		assignment.setReviewerId(reviewerId);
		assignment.setReviewerType(role);
		return assignment;
	}
}

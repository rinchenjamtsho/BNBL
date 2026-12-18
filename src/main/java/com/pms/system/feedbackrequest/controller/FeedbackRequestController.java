package com.pms.system.feedbackrequest.controller;

import java.security.Principal;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.pms.system.feedbackrequest.service.FeedbackRequestService;
import com.pms.system.feedback.service.Feedback360ReportService;
import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.employee.EmployeeIdentityResolver;
import com.pms.system.menu.service.RoleMenuPermissionService;
import com.pms.system.user.repository.UserRepository;
import com.pms.system.pms.dto.FeedbackRequestDTO;
import com.pms.system.pms.dto.Feedback360NominationDTO;
import com.pms.system.pms.dto.FeedbackCycleDTO;
import com.pms.system.pms.dto.Feedback360SummaryDTO;
import com.pms.system.pms.entity.Employee;
import com.pms.system.user.entity.User;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Controller
@RequiredArgsConstructor
@RequestMapping("/feedback-requests")
public class FeedbackRequestController {

	private final FeedbackRequestService feedbackRequestService;
	private final Feedback360ReportService feedback360ReportService;
	private final EmployeeRepository employeeRepository;
	private final UserRepository userRepository;
	private final RoleMenuPermissionService roleMenuPermissionService;
	private static final String REQUESTS_MENU_PATH = "/feedback-requests/all";
	private static final String ANNUAL_360_MENU_PATH = "/feedback-requests/annual-360";
	private static final String RESULTS_360_MENU_PATH = "/feedback-requests/360-results";
	private static final String NOMINATIONS_360_MENU_PATH = "/feedback-requests/360-nominations";

	private static String DISPLAY_REQUEST_FORM = "feedbackrequest/feedback-request-form";
	private static String DISPLAY_REQUEST_LIST = "feedbackrequest/feedback-request-list";

	@GetMapping
	public String index() {
		return "redirect:/feedback-requests/all";
	}

	@GetMapping("/form")
	public String showFeedbackRequestForm(Model model, Principal principal) {
		requireMenuPermission(principal, REQUESTS_MENU_PATH, "CREATE");
		log.info("Get the feedback request form");
		FeedbackRequestDTO request = new FeedbackRequestDTO();
		model.addAttribute("employees", employeeRepository.findAll());
		model.addAttribute("request", request);
		return DISPLAY_REQUEST_FORM;
	}

	@PostMapping("/save")
	public String saveFeedbackRequest(@Valid @ModelAttribute("request") FeedbackRequestDTO requestDTO, BindingResult result,
			Model model, RedirectAttributes redirectAttributes, Principal principal) {
		requireMenuPermission(principal, REQUESTS_MENU_PATH,
				requestDTO.getId() == null ? new String[] { "CREATE" } : new String[] { "EDIT" });

		if (result.hasErrors()) {
			populateFormOptions(model);
			model.addAttribute("error", "Please correct the highlighted feedback request fields.");
			return DISPLAY_REQUEST_FORM;
		}

		try {
			if ("360".equalsIgnoreCase(requestDTO.getFeedbackType())) {
				throw new ResponseStatusException(HttpStatus.FORBIDDEN,
						"360 evaluator assignments are managed by authorized users through the annual feedback workflow.");
			}
			if (requestDTO.getId() != null) {
				feedbackRequestService.getFeedbackRequestById(requestDTO.getId());
			}
			if (requestDTO.getId() == null) {
				feedbackRequestService.createFeedbackRequest(requestDTO);
				redirectAttributes.addFlashAttribute("successMessage", "Feedback request created successfully.");
			} else {
				feedbackRequestService.updateFeedbackRequest(requestDTO.getId(), requestDTO);
				redirectAttributes.addFlashAttribute("successMessage", "Feedback request updated successfully.");
			}
		} catch (IllegalArgumentException e) {
			populateFormOptions(model);
			model.addAttribute("error", e.getMessage());
			return DISPLAY_REQUEST_FORM;
		}

		return "redirect:/feedback-requests/all";
	}

	@GetMapping("/all")
	public String showAllFeedbackRequests(Model model, Principal principal) {
		log.info("Show all feedback requests");
		List<FeedbackRequestDTO> requests = feedbackRequestService.getAllFeedbackRequests().stream()
				.filter(request -> !"360".equalsIgnoreCase(request.getFeedbackType()))
				.toList();
		model.addAttribute("requests", requests);
		model.addAttribute("canManage360", hasMenuPermission(principal, ANNUAL_360_MENU_PATH, "VIEW"));
		model.addAttribute("canCreateFeedbackRequests",
				hasMenuPermission(principal, REQUESTS_MENU_PATH, "CREATE"));
		model.addAttribute("canEditFeedbackRequests",
				hasMenuPermission(principal, REQUESTS_MENU_PATH, "EDIT"));
		return DISPLAY_REQUEST_LIST;
	}

	@GetMapping("/annual-360")
	public String showAnnual360Dashboard(@RequestParam(required = false) Long cycleId, Model model,
			Principal principal) {
		requireMenuPermission(principal, ANNUAL_360_MENU_PATH, "VIEW");
		addAnnual360Permissions(model, principal);
		List<FeedbackCycleDTO> cycles = feedbackRequestService.getAnnual360Cycles();
		Long selectedCycleId = cycleId != null ? cycleId : cycles.stream().findFirst()
				.map(FeedbackCycleDTO::getId).orElse(null);
		if (selectedCycleId != null && cycles.stream().noneMatch(cycle -> cycle.getId().equals(selectedCycleId))) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "360 feedback cycle not found.");
		}
		model.addAttribute("cycles", cycles);
		model.addAttribute("selectedCycleId", selectedCycleId);
		model.addAttribute("selectedCycle", cycles.stream()
				.filter(cycle -> cycle.getId().equals(selectedCycleId)).findFirst().orElse(null));
		return "feedbackrequest/feedback-360-cycle";
	}

	@PostMapping("/annual-360/assign")
	public String assignAnnual360(@RequestParam Long cycleId, Principal principal,
			RedirectAttributes redirectAttributes) {
		requireMenuPermission(principal, ANNUAL_360_MENU_PATH, "CREATE", "EDIT");
		try {
			String result = feedbackRequestService.assignAnnual360ForCycle(cycleId, principal.getName());
			if (result.contains("Incomplete evaluator mixes:")) {
				redirectAttributes.addFlashAttribute("warningMessage", result);
			} else {
				redirectAttributes.addFlashAttribute("successMessage", result);
			}
		} catch (IllegalArgumentException | IllegalStateException e) {
			redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
		}
		return "redirect:/feedback-requests/annual-360?cycleId=" + cycleId;
	}

	@PostMapping("/annual-360/{cycleId}/requests/{requestId}/open")
	public String openAnnual360Assignment(@PathVariable Long cycleId, @PathVariable Long requestId,
			Principal principal, RedirectAttributes redirectAttributes) {
		requireMenuPermission(principal, ANNUAL_360_MENU_PATH, "SUBMIT", "EDIT");
		try {
			FeedbackRequestDTO request = feedbackRequestService.getFeedbackRequestById(requestId);
			if (!"PERFORMANCE_CYCLE".equalsIgnoreCase(request.getContextType())
					|| !cycleId.equals(request.getContextId())) {
				throw new IllegalArgumentException("The appraisee assignment does not belong to this performance cycle.");
			}
			feedbackRequestService.openAnnual360Assignment(requestId, principal.getName());
			redirectAttributes.addFlashAttribute("successMessage",
					"Nominee invitations sent for " + request.getEmployeeName() + ".");
		} catch (IllegalArgumentException | IllegalStateException e) {
			redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
		}
		return "redirect:/feedback-requests/360-results?cycleId=" + cycleId;
	}

	@PostMapping("/annual-360/{cycleId}/close")
	public String closeAnnual360Cycle(@PathVariable Long cycleId, Principal principal,
			RedirectAttributes redirectAttributes) {
		requireMenuPermission(principal, ANNUAL_360_MENU_PATH, "SUBMIT", "EDIT");
		try {
			feedbackRequestService.closeAnnual360Cycle(cycleId, principal.getName());
			redirectAttributes.addFlashAttribute("successMessage", "360 feedback cycle closed.");
		} catch (IllegalArgumentException | IllegalStateException e) {
			redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
		}
		return "redirect:/feedback-requests/360-results?cycleId=" + cycleId;
	}

	@PostMapping("/annual-360/{cycleId}/approve")
	public String approveAnnual360Results(@PathVariable Long cycleId, Principal principal,
			RedirectAttributes redirectAttributes) {
		requireMenuPermission(principal, ANNUAL_360_MENU_PATH, "APPROVE");
		try {
			feedbackRequestService.approveAnnual360Results(cycleId, principal.getName());
			redirectAttributes.addFlashAttribute("successMessage", "360 results approved.");
		} catch (IllegalArgumentException | IllegalStateException e) {
			redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
		}
		return "redirect:/feedback-requests/360-results?cycleId=" + cycleId;
	}

	@PostMapping("/annual-360/{cycleId}/archive")
	public String archiveAnnual360Cycle(@PathVariable Long cycleId, Principal principal,
			RedirectAttributes redirectAttributes) {
		requireMenuPermission(principal, ANNUAL_360_MENU_PATH, "APPROVE");
		try {
			feedbackRequestService.archiveAnnual360Cycle(cycleId, principal.getName());
			redirectAttributes.addFlashAttribute("successMessage", "360 feedback cycle archived.");
		} catch (IllegalArgumentException | IllegalStateException e) {
			redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
		}
		return "redirect:/feedback-requests/annual-360?cycleId=" + cycleId;
	}

	@GetMapping("/360-results")
	public String showAnnual360ResultsWithoutAssignment(@RequestParam(required = false) Long cycleId, Model model,
			Principal principal) {
		requireMenuPermission(principal, RESULTS_360_MENU_PATH, "VIEW");
		model.addAttribute("canEdit360", hasMenuPermission(principal, ANNUAL_360_MENU_PATH, "EDIT"));
		model.addAttribute("canSubmit360", hasMenuPermission(principal, ANNUAL_360_MENU_PATH, "SUBMIT"));
		model.addAttribute("canApprove360", hasMenuPermission(principal, ANNUAL_360_MENU_PATH, "APPROVE"));
		model.addAttribute("canEdit360Nominations",
				hasMenuPermission(principal, NOMINATIONS_360_MENU_PATH, "EDIT"));
		List<FeedbackCycleDTO> cycles = feedbackRequestService.getAnnual360Cycles();
		Long selectedCycleId = cycleId != null ? cycleId
				: cycles.stream().findFirst().map(FeedbackCycleDTO::getId).orElse(null);
		if (selectedCycleId != null && cycles.stream().noneMatch(cycle -> cycle.getId().equals(selectedCycleId))) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "360 feedback cycle not found.");
		}
		List<FeedbackRequestDTO> cycleRequests = getAnnual360Requests(selectedCycleId);
		model.addAttribute("cycles", cycles);
		model.addAttribute("selectedCycleId", selectedCycleId);
		model.addAttribute("selectedCycle", cycles.stream()
				.filter(cycle -> cycle.getId().equals(selectedCycleId)).findFirst().orElse(null));
		model.addAttribute("cycleRequests", cycleRequests);
		return "feedbackrequest/feedback-360-progress";
	}

	@GetMapping("/my-360-summary")
	public String showMyAnnual360Summary(Model model, Principal principal) {
		Employee currentEmployee = getCurrentEmployee(principal);
		Map<Long, Employee> visibleEmployees = new LinkedHashMap<>();
		visibleEmployees.put(currentEmployee.getId(), currentEmployee);
		employeeRepository.findByManagerId(currentEmployee.getId())
				.forEach(employee -> visibleEmployees.putIfAbsent(employee.getId(), employee));

		List<Feedback360SummaryDTO> summaries = new ArrayList<>();
		for (Employee employee : visibleEmployees.values()) {
			feedbackRequestService.getByEmployeeId(employee.getId()).stream()
					.filter(request -> "360".equalsIgnoreCase(request.getFeedbackType())
							&& ("PERFORMANCE_CYCLE".equalsIgnoreCase(request.getContextType())
									|| "FEEDBACK_CYCLE".equalsIgnoreCase(request.getContextType()))
							&& "COMPLETED".equalsIgnoreCase(request.getStatus())
							&& feedbackRequestService.isAnnual360ResultsApproved(
									request.getContextType(), request.getContextId()))
					.forEach(request -> summaries.add(
							feedback360ReportService.getApprovedSummary(request.getId(), employee.getId())));
		}
		model.addAttribute("summaries", summaries);
		model.addAttribute("isSupervisor", visibleEmployees.size() > 1);
		return "feedbackrequest/feedback-360-summary";
	}

	@GetMapping("/360-results/{requestId}")
	public String showAnnual360Results(@PathVariable Long requestId, Model model, Principal principal) {
		requireMenuPermission(principal, RESULTS_360_MENU_PATH, "VIEW");
		FeedbackRequestDTO request = feedbackRequestService.getFeedbackRequestById(requestId);
		model.addAttribute("report", feedback360ReportService.getIndividualDetailedReport(requestId));
		model.addAttribute("requestId", requestId);
		model.addAttribute("cycleId", request.getContextId());
		return "feedbackrequest/feedback-360-results";
	}

	private List<FeedbackRequestDTO> getAnnual360Requests(Long cycleId) {
		return cycleId == null ? List.of()
				: feedbackRequestService.getByFeedbackType("360").stream()
						.filter(request -> ("PERFORMANCE_CYCLE".equalsIgnoreCase(request.getContextType())
								|| "FEEDBACK_CYCLE".equalsIgnoreCase(request.getContextType()))
								&& cycleId.equals(request.getContextId()))
						.toList();
	}

	@GetMapping("/360-nominations/{requestId}")
	public String editAnnual360Nominations(@PathVariable Long requestId, Model model, Principal principal) {
		requireMenuPermission(principal, NOMINATIONS_360_MENU_PATH, "VIEW");
		FeedbackRequestDTO request = feedbackRequestService.getFeedbackRequestById(requestId);
		if (!"360".equalsIgnoreCase(request.getFeedbackType())) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Annual 360 assignment not found.");
		}
		if (!"NOMINATIONS".equalsIgnoreCase(request.getStatus())) {
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					"Evaluator nominations can only be edited before the 360 cycle opens.");
		}
		if ((request.getResponsesReceived() != null && request.getResponsesReceived() > 0)
				|| Boolean.TRUE.equals(request.getSelfAssessmentSubmitted())) {
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					"Evaluator nominations are locked after the first response is received.");
		}
		populate360NominationForm(model, request, feedbackRequestService.getAnnual360Nominations(requestId));
		return "feedbackrequest/feedback-360-nominations";
	}

	@PostMapping("/360-nominations/{requestId}")
	public String saveAnnual360Nominations(@PathVariable Long requestId,
			@ModelAttribute("nominations") Feedback360NominationDTO nominations,
			Model model, RedirectAttributes redirectAttributes, Principal principal) {
		requireMenuPermission(principal, NOMINATIONS_360_MENU_PATH, "EDIT");
		FeedbackRequestDTO request = feedbackRequestService.getFeedbackRequestById(requestId);
		try {
			feedbackRequestService.updateAnnual360Nominations(requestId, nominations);
			redirectAttributes.addFlashAttribute("successMessage", "360 evaluator nominations updated.");
			return "redirect:/feedback-requests/annual-360?cycleId=" + request.getContextId();
		} catch (IllegalArgumentException | IllegalStateException e) {
			populate360NominationForm(model, request, nominations);
			model.addAttribute("error", e.getMessage());
			return "feedbackrequest/feedback-360-nominations";
		}
	}

	private void populate360NominationForm(Model model, FeedbackRequestDTO request,
			Feedback360NominationDTO nominations) {
		var options = feedbackRequestService.getAnnual360NominationCandidates(request.getId());
		model.addAttribute("request", request);
		model.addAttribute("nominations", nominations);
		model.addAttribute("peerCandidates", options.getPeers());
		model.addAttribute("subordinateCandidates", options.getSubordinates());
		model.addAttribute("supervisorCandidates", options.getSupervisors());
		model.addAttribute("subordinateOnly", options.isSubordinateOnly());
	}

	@GetMapping("/360-results/{requestId}/export")
	public ResponseEntity<byte[]> exportAnnual360Results(@PathVariable Long requestId, Principal principal) {
		requireMenuPermission(principal, RESULTS_360_MENU_PATH, "VIEW");
		var report = feedback360ReportService.getIndividualDetailedReport(requestId);
		StringBuilder csv = new StringBuilder("Cycle,Appraisee,Response type,Evaluator,Total score,Average score,Percentage score,Question,Category,Rating,Comment\r\n");
		for (var appraisee : report.getAppraisees()) {
			for (int index = 0; index < report.getQuestions().size(); index++) {
				var question = report.getQuestions().get(index);
				boolean hasResponses = !appraisee.getEvaluatorScores().isEmpty() || appraisee.getSelfResponseCount() > 0;
				if (!hasResponses) {
					csv.append(String.join(",", csvValue(report.getCycleName()),
							csvValue(appraisee.getEmployeeName()), csvValue("No responses"), "", "", "", "",
							csvValue(question.getQuestionText()), csvValue(question.getCategory()), "",
							csvValue("No evaluator or self-assessment responses were submitted."))).append("\r\n");
					continue;
				}
				for (var evaluator : appraisee.getEvaluatorScores()) {
					var score = evaluator.getQuestionScores().get(index);
					csv.append(String.join(",", csvValue(report.getCycleName()),
							csvValue(appraisee.getEmployeeName()), csvValue("External evaluator"),
							csvValue(evaluator.getLabel()), csvValue(evaluator.getTotalScore()),
							csvValue(evaluator.getAverageScore()), csvValue(evaluator.getPercentageScore()),
							csvValue(question.getQuestionText()), csvValue(question.getCategory()),
							csvValue(score.getScore()), "")).append("\r\n");
				}
				if (appraisee.getSelfResponseCount() > 0) {
					var score = appraisee.getSelfQuestionScores().get(index);
					csv.append(String.join(",", csvValue(report.getCycleName()),
							csvValue(appraisee.getEmployeeName()), csvValue("Self-assessment"),
							csvValue("Self-assessment"), csvValue(appraisee.getSelfTotalScore()),
							csvValue(appraisee.getSelfAverageScore()), csvValue(appraisee.getSelfPercentageScore()),
							csvValue(question.getQuestionText()), csvValue(question.getCategory()),
							csvValue(score.getScore()), "")).append("\r\n");
				}
			}
		}
		return ResponseEntity.ok()
				.header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"360-feedback-results.csv\"")
				.contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
				.body(csv.toString().getBytes(StandardCharsets.UTF_8));
	}

	@GetMapping("/360-results/{requestId}/export.xlsx")
	public ResponseEntity<byte[]> exportAnnual360ResultsExcel(@PathVariable Long requestId, Principal principal) {
		requireMenuPermission(principal, RESULTS_360_MENU_PATH, "VIEW");
		var report = feedback360ReportService.getIndividualDetailedReport(requestId);
		String[] headers = { "Cycle", "Appraisee", "Response type", "Evaluator", "Total score",
				"Average score", "Percentage score", "Question", "Category", "Rating", "Comment" };
		try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
			Sheet sheet = workbook.createSheet("360 Feedback");
			Font headerFont = workbook.createFont();
			headerFont.setBold(true);
			CellStyle headerStyle = workbook.createCellStyle();
			headerStyle.setFont(headerFont);
			Row header = sheet.createRow(0);
			for (int column = 0; column < headers.length; column++) {
				Cell cell = header.createCell(column);
				cell.setCellValue(headers[column]);
				cell.setCellStyle(headerStyle);
			}

			int rowNumber = 1;
			for (var appraisee : report.getAppraisees()) {
				for (int index = 0; index < report.getQuestions().size(); index++) {
					var question = report.getQuestions().get(index);
					boolean hasResponses = !appraisee.getEvaluatorScores().isEmpty()
							|| appraisee.getSelfResponseCount() > 0;
					if (!hasResponses) {
						Row row = sheet.createRow(rowNumber++);
						Object[] values = { report.getCycleName(), appraisee.getEmployeeName(), "No responses",
								null, null, null, null, question.getQuestionText(), question.getCategory(), null,
								"No evaluator or self-assessment responses were submitted." };
						for (int column = 0; column < values.length; column++) {
							setExcelCellValue(row.createCell(column), values[column]);
						}
						continue;
					}
					for (var evaluator : appraisee.getEvaluatorScores()) {
						var score = evaluator.getQuestionScores().get(index);
						Row row = sheet.createRow(rowNumber++);
						Object[] values = { report.getCycleName(), appraisee.getEmployeeName(), "External evaluator",
								evaluator.getLabel(), evaluator.getTotalScore(), evaluator.getAverageScore(),
								evaluator.getPercentageScore(), question.getQuestionText(),
								question.getCategory(), score.getScore(), null };
						for (int column = 0; column < values.length; column++) {
							setExcelCellValue(row.createCell(column), values[column]);
						}
					}
					if (appraisee.getSelfResponseCount() > 0) {
						var score = appraisee.getSelfQuestionScores().get(index);
						Row row = sheet.createRow(rowNumber++);
						Object[] values = { report.getCycleName(), appraisee.getEmployeeName(), "Self-assessment",
								"Self-assessment", appraisee.getSelfTotalScore(), appraisee.getSelfAverageScore(),
								appraisee.getSelfPercentageScore(), question.getQuestionText(),
								question.getCategory(), score.getScore(), null };
						for (int column = 0; column < values.length; column++) {
							setExcelCellValue(row.createCell(column), values[column]);
						}
					}
				}
			}
			sheet.createFreezePane(0, 1);
			sheet.setAutoFilter(new org.apache.poi.ss.util.CellRangeAddress(0, rowNumber - 1, 0, headers.length - 1));
			for (int column = 0; column < headers.length; column++) {
				sheet.setColumnWidth(column, Math.min(10000, Math.max(3000, headers[column].length() * 320)));
			}
			sheet.setColumnWidth(1, 7000);
			sheet.setColumnWidth(6, 12000);
			workbook.write(output);
			return ResponseEntity.ok()
					.header(HttpHeaders.CONTENT_DISPOSITION,
							"attachment; filename=\"360-feedback-results-" + requestId + ".xlsx\"")
					.contentType(MediaType.parseMediaType(
							"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
					.body(output.toByteArray());
		} catch (IOException e) {
			log.error("Could not generate Excel export for 360 feedback request {}", requestId, e);
			throw new IllegalStateException("Unable to generate the 360 feedback Excel export.", e);
		}
	}

	private void setExcelCellValue(Cell cell, Object value) {
		if (value == null) {
			return;
		}
		if (value instanceof Number number) {
			cell.setCellValue(number.doubleValue());
		} else if (value instanceof Boolean bool) {
			cell.setCellValue(bool);
		} else {
			cell.setCellValue(value.toString());
		}
	}

	private String csvValue(Object value) {
		String text = value == null ? "" : value.toString();
		if (!text.isEmpty() && "=+-@".indexOf(text.charAt(0)) >= 0) {
			text = "'" + text;
		}
		return "\"" + text.replace("\"", "\"\"") + "\"";
	}

	@GetMapping("/edit/{id}")
	public String editFeedbackRequest(@PathVariable Long id, Model model, Principal principal) {
		FeedbackRequestDTO request = feedbackRequestService.getFeedbackRequestById(id);
		if ("360".equalsIgnoreCase(request.getFeedbackType())) {
			requireMenuPermission(principal, RESULTS_360_MENU_PATH, "EDIT");
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					"Annual 360 assignments are immutable; rerun assignment only before responses are received.");
		}
		requireMenuPermission(principal, REQUESTS_MENU_PATH, "EDIT");
		model.addAttribute("request", request);
		populateFormOptions(model);
		return DISPLAY_REQUEST_FORM;
	}

	@GetMapping("/code/{requestCode}")
	public ResponseEntity<FeedbackRequestDTO> getFeedbackRequestByCode(@PathVariable String requestCode,
			Principal principal) {
		FeedbackRequestDTO request = feedbackRequestService.getFeedbackRequestByCode(requestCode);
		if ("360".equalsIgnoreCase(request.getFeedbackType())) {
			requireMenuPermission(principal, RESULTS_360_MENU_PATH, "VIEW");
		}
		return ResponseEntity.ok(request);
	}

	@GetMapping("/employee/{employeeId}")
	public ResponseEntity<List<FeedbackRequestDTO>> getByEmployeeId(@PathVariable Long employeeId, Principal principal) {
		return ResponseEntity.ok(feedbackRequestService.getByEmployeeId(employeeId).stream()
				.filter(request -> hasMenuPermission(principal, RESULTS_360_MENU_PATH, "VIEW")
						|| !"360".equalsIgnoreCase(request.getFeedbackType()))
				.toList());
	}

	@GetMapping("/type/{feedbackType}")
	public ResponseEntity<List<FeedbackRequestDTO>> getByFeedbackType(@PathVariable String feedbackType,
			Principal principal) {
		if ("360".equalsIgnoreCase(feedbackType)) {
			requireMenuPermission(principal, RESULTS_360_MENU_PATH, "VIEW");
		}
		return ResponseEntity.ok(feedbackRequestService.getByFeedbackType(feedbackType));
	}

	@GetMapping("/status/{status}")
	public ResponseEntity<List<FeedbackRequestDTO>> getByStatus(@PathVariable String status, Principal principal) {
		return ResponseEntity.ok(feedbackRequestService.getByStatus(status).stream()
				.filter(request -> hasMenuPermission(principal, RESULTS_360_MENU_PATH, "VIEW")
						|| !"360".equalsIgnoreCase(request.getFeedbackType()))
				.toList());
	}

	@PutMapping("/{id}")
	public ResponseEntity<FeedbackRequestDTO> updateFeedbackRequest(@PathVariable Long id,
			@RequestBody FeedbackRequestDTO dto, Principal principal) {
		FeedbackRequestDTO existing = feedbackRequestService.getFeedbackRequestById(id);
		if ("360".equalsIgnoreCase(existing.getFeedbackType()) || "360".equalsIgnoreCase(dto.getFeedbackType())) {
			requireMenuPermission(principal, RESULTS_360_MENU_PATH, "EDIT");
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					"Annual 360 assignments are managed by authorized users through the annual feedback workflow.");
		}
		requireMenuPermission(principal, REQUESTS_MENU_PATH, "EDIT");
		log.info("Request to update feedback request ID: {}", id);
		return ResponseEntity.ok(feedbackRequestService.updateFeedbackRequest(id, dto));
	}

	@PatchMapping("/{id}/status")
	public ResponseEntity<Void> updateStatus(@PathVariable Long id, @RequestParam String status, Principal principal) {
		FeedbackRequestDTO request = feedbackRequestService.getFeedbackRequestById(id);
		if ("360".equalsIgnoreCase(request.getFeedbackType())) {
			requireMenuPermission(principal, RESULTS_360_MENU_PATH, "EDIT");
		} else {
			requireMenuPermission(principal, REQUESTS_MENU_PATH, "EDIT");
		}
		log.info("Request to update feedback request status ID: {}", id);
		feedbackRequestService.updateStatus(id, status);
		return ResponseEntity.noContent().build();
	}

	@DeleteMapping("/{id}")
	public ResponseEntity<Void> deleteFeedbackRequest(@PathVariable Long id, Principal principal) {
		FeedbackRequestDTO request = feedbackRequestService.getFeedbackRequestById(id);
		if ("360".equalsIgnoreCase(request.getFeedbackType())) {
			requireMenuPermission(principal, RESULTS_360_MENU_PATH, "DELETE");
		} else {
			requireMenuPermission(principal, REQUESTS_MENU_PATH, "DELETE");
		}
		log.info("Request to delete feedback request ID: {}", id);
		feedbackRequestService.deleteFeedbackRequest(id);
		return ResponseEntity.noContent().build();
	}

	private void populateFormOptions(Model model) {
		model.addAttribute("employees", employeeRepository.findAll());
	}

	private Employee getCurrentEmployee(Principal principal) {
		if (principal == null) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Sign in with a linked employee account.");
		}
		User user = userRepository.findByUsername(principal.getName())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN,
						"No employee profile is linked to this account."));
		Employee employee = EmployeeIdentityResolver
				.resolve(employeeRepository, principal.getName(), user.getEmailAddress()).orElse(null);
		if (employee != null) {
			return employee;
		}
		throw new ResponseStatusException(HttpStatus.FORBIDDEN,
				"No unique employee profile is linked to this account. Use your employee code as the login ID or contact an administrator.");
	}

	private void requireMenuPermission(Principal principal, String menuPath, String... permissionCodes) {
		if (principal == null || java.util.Arrays.stream(permissionCodes)
				.noneMatch(permission -> hasMenuPermission(principal, menuPath, permission))) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN,
					"You do not have the required menu permission to access this feedback page or action.");
		}
	}

	private boolean hasMenuPermission(Principal principal, String menuPath, String permissionCode) {
		return principal != null
				&& roleMenuPermissionService.hasPermission(principal.getName(), menuPath, permissionCode);
	}

	private void addAnnual360Permissions(Model model, Principal principal) {
		model.addAttribute("canCreate360", hasMenuPermission(principal, ANNUAL_360_MENU_PATH, "CREATE"));
		model.addAttribute("canEdit360", hasMenuPermission(principal, ANNUAL_360_MENU_PATH, "EDIT"));
		model.addAttribute("canSubmit360", hasMenuPermission(principal, ANNUAL_360_MENU_PATH, "SUBMIT"));
		model.addAttribute("canApprove360", hasMenuPermission(principal, ANNUAL_360_MENU_PATH, "APPROVE"));
	}
}

package com.pms.system.feedbackrequest.controller;

import java.security.Principal;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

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
import com.pms.system.pms.entity.Employee;
import com.pms.system.user.entity.User;
import com.pms.system.user.repository.UserRepository;
import com.pms.system.pms.dto.FeedbackRequestDTO;
import com.pms.system.pms.dto.Feedback360NominationDTO;
import com.pms.system.pms.dto.FeedbackCycleDTO;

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

	private static String DISPLAY_REQUEST_FORM = "feedbackrequest/feedback-request-form";
	private static String DISPLAY_REQUEST_LIST = "feedbackrequest/feedback-request-list";

	@GetMapping
	public String index() {
		return "redirect:/feedback-requests/all";
	}

	@GetMapping("/form")
	public String showFeedbackRequestForm(Model model, Principal principal) {
		log.info("Get the feedback request form");
		FeedbackRequestDTO request = new FeedbackRequestDTO();
		if (!isAdmin(principal)) {
			request.setEmployeeId(getCurrentEmployee(principal).getId());
		}
		model.addAttribute("employees", employeeRepository.findAll());
		model.addAttribute("request", request);
		return DISPLAY_REQUEST_FORM;
	}

	@PostMapping("/save")
	public String saveFeedbackRequest(@Valid @ModelAttribute("request") FeedbackRequestDTO requestDTO, BindingResult result,
			Model model, RedirectAttributes redirectAttributes, Principal principal) {

		if (result.hasErrors()) {
			populateFormOptions(model);
			model.addAttribute("error", "Please correct the highlighted feedback request fields.");
			return DISPLAY_REQUEST_FORM;
		}

		try {
			requireCanRequestForEmployee(requestDTO.getEmployeeId(), principal);
			if ("360".equalsIgnoreCase(requestDTO.getFeedbackType())) {
				throw new ResponseStatusException(HttpStatus.FORBIDDEN,
						"360 evaluator assignments are managed by the annual HR assignment workflow.");
			}
			if (requestDTO.getId() != null) {
				FeedbackRequestDTO existing = feedbackRequestService.getFeedbackRequestById(requestDTO.getId());
				requireCanRequestForEmployee(existing.getEmployeeId(), principal);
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
		boolean hrAdministrator = isHrAdministrator(principal);
		List<FeedbackRequestDTO> requests = feedbackRequestService.getAllFeedbackRequests().stream()
				.filter(request -> !"360".equalsIgnoreCase(request.getFeedbackType()))
				.toList();
		model.addAttribute("requests", requests);
		model.addAttribute("canManage360", hrAdministrator);
		return DISPLAY_REQUEST_LIST;
	}

	@GetMapping("/annual-360")
	public String showAnnual360Dashboard(@RequestParam(required = false) Long cycleId, Model model,
			Principal principal) {
		requireHrAdministrator(principal);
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

	@PostMapping("/annual-360/cycles")
	public String createAnnual360Cycle(@ModelAttribute FeedbackCycleDTO cycle, Principal principal,
			RedirectAttributes redirectAttributes) {
		requireHrAdministrator(principal);
		try {
			FeedbackCycleDTO created = feedbackRequestService.createAnnual360Cycle(cycle, principal.getName());
			redirectAttributes.addFlashAttribute("successMessage", "360 feedback cycle created.");
			return "redirect:/feedback-requests/annual-360?cycleId=" + created.getId();
		} catch (IllegalArgumentException e) {
			redirectAttributes.addFlashAttribute("error", e.getMessage());
			return "redirect:/feedback-requests/annual-360";
		}
	}

	@PostMapping("/annual-360/assign")
	public String assignAnnual360(@RequestParam Long cycleId, Principal principal,
			RedirectAttributes redirectAttributes) {
		requireHrAdministrator(principal);
		try {
			String result = feedbackRequestService.assignAnnual360ForCycle(cycleId, principal.getName());
			if (result.contains("Incomplete evaluator mixes:")) {
				redirectAttributes.addFlashAttribute("warningMessage", result);
			} else {
				redirectAttributes.addFlashAttribute("successMessage", result);
			}
		} catch (IllegalArgumentException | IllegalStateException e) {
			redirectAttributes.addFlashAttribute("error", e.getMessage());
		}
		return "redirect:/feedback-requests/annual-360?cycleId=" + cycleId;
	}

	@PostMapping("/annual-360/{cycleId}/open")
	public String openAnnual360Cycle(@PathVariable Long cycleId, Principal principal,
			RedirectAttributes redirectAttributes) {
		requireHrAdministrator(principal);
		try {
			feedbackRequestService.openAnnual360Cycle(cycleId, principal.getName());
			redirectAttributes.addFlashAttribute("successMessage", "360 feedback cycle opened and invitations sent.");
		} catch (IllegalArgumentException | IllegalStateException e) {
			redirectAttributes.addFlashAttribute("error", e.getMessage());
		}
		return "redirect:/feedback-requests/annual-360?cycleId=" + cycleId;
	}

	@PostMapping("/annual-360/{cycleId}/requests/{requestId}/open")
	public String openAnnual360Assignment(@PathVariable Long cycleId, @PathVariable Long requestId,
			Principal principal, RedirectAttributes redirectAttributes) {
		requireHrAdministrator(principal);
		try {
			FeedbackRequestDTO request = feedbackRequestService.getFeedbackRequestById(requestId);
			if (!"FEEDBACK_CYCLE".equalsIgnoreCase(request.getContextType())
					|| !cycleId.equals(request.getContextId())) {
				throw new IllegalArgumentException("The appraisee assignment does not belong to this feedback cycle.");
			}
			feedbackRequestService.openAnnual360Assignment(requestId, principal.getName());
			redirectAttributes.addFlashAttribute("successMessage",
					"360 assignment opened and invitations sent for " + request.getEmployeeName() + ".");
		} catch (IllegalArgumentException | IllegalStateException e) {
			redirectAttributes.addFlashAttribute("error", e.getMessage());
		}
		return "redirect:/feedback-requests/annual-360?cycleId=" + cycleId;
	}

	@PostMapping("/annual-360/{cycleId}/close")
	public String closeAnnual360Cycle(@PathVariable Long cycleId, Principal principal,
			RedirectAttributes redirectAttributes) {
		requireHrAdministrator(principal);
		try {
			feedbackRequestService.closeAnnual360Cycle(cycleId, principal.getName());
			redirectAttributes.addFlashAttribute("successMessage", "360 feedback cycle closed.");
		} catch (IllegalArgumentException | IllegalStateException e) {
			redirectAttributes.addFlashAttribute("error", e.getMessage());
		}
		return "redirect:/feedback-requests/annual-360?cycleId=" + cycleId;
	}

	@PostMapping("/annual-360/{cycleId}/approve")
	public String approveAnnual360Results(@PathVariable Long cycleId, Principal principal,
			RedirectAttributes redirectAttributes) {
		requireHrAdministrator(principal);
		try {
			feedbackRequestService.approveAnnual360Results(cycleId, principal.getName());
			redirectAttributes.addFlashAttribute("successMessage", "360 results approved.");
		} catch (IllegalArgumentException | IllegalStateException e) {
			redirectAttributes.addFlashAttribute("error", e.getMessage());
		}
		return "redirect:/feedback-requests/annual-360?cycleId=" + cycleId;
	}

	@PostMapping("/annual-360/{cycleId}/archive")
	public String archiveAnnual360Cycle(@PathVariable Long cycleId, Principal principal,
			RedirectAttributes redirectAttributes) {
		requireHrAdministrator(principal);
		try {
			feedbackRequestService.archiveAnnual360Cycle(cycleId, principal.getName());
			redirectAttributes.addFlashAttribute("successMessage", "360 feedback cycle archived.");
		} catch (IllegalArgumentException | IllegalStateException e) {
			redirectAttributes.addFlashAttribute("error", e.getMessage());
		}
		return "redirect:/feedback-requests/annual-360?cycleId=" + cycleId;
	}

	@GetMapping("/360-results")
	public String showAnnual360ResultsWithoutAssignment(@RequestParam(required = false) Long cycleId, Model model,
			Principal principal) {
		requireHrAdministrator(principal);
		List<FeedbackCycleDTO> cycles = feedbackRequestService.getAnnual360Cycles();
		Long selectedCycleId = cycleId != null ? cycleId
				: cycles.stream().findFirst().map(FeedbackCycleDTO::getId).orElse(null);
		if (selectedCycleId != null && cycles.stream().noneMatch(cycle -> cycle.getId().equals(selectedCycleId))) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "360 feedback cycle not found.");
		}
		List<FeedbackRequestDTO> cycleRequests = getAnnual360Requests(selectedCycleId);
		addCurrent360Ratings(cycleRequests);
		model.addAttribute("cycles", cycles);
		model.addAttribute("selectedCycleId", selectedCycleId);
		model.addAttribute("selectedCycle", cycles.stream()
				.filter(cycle -> cycle.getId().equals(selectedCycleId)).findFirst().orElse(null));
		model.addAttribute("cycleRequests", cycleRequests);
		model.addAttribute("totalCycleAppraisees", cycleRequests.size());
		long completedCycleAppraisees = cycleRequests.stream()
				.filter(request -> "COMPLETED".equalsIgnoreCase(request.getCompletionStatus()))
				.count();
		model.addAttribute("completedCycleAppraisees", completedCycleAppraisees);
		model.addAttribute("inProgressCycleAppraisees", cycleRequests.size() - completedCycleAppraisees);
		return "feedbackrequest/feedback-360-progress";
	}

	@GetMapping("/360-results/{requestId}")
	public String showAnnual360Results(@PathVariable Long requestId, Model model, Principal principal) {
		requireHrAdministrator(principal);
		model.addAttribute("report", feedback360ReportService.getReport(requestId));
		model.addAttribute("requestId", requestId);
		model.addAttribute("cycleId", feedbackRequestService.getFeedbackRequestById(requestId).getContextId());
		return "feedbackrequest/feedback-360-results";
	}

	private List<FeedbackRequestDTO> getAnnual360Requests(Long cycleId) {
		return cycleId == null ? List.of()
				: feedbackRequestService.getByFeedbackType("360").stream()
						.filter(request -> "FEEDBACK_CYCLE".equalsIgnoreCase(request.getContextType())
								&& cycleId.equals(request.getContextId()))
						.toList();
	}

	private void addCurrent360Ratings(List<FeedbackRequestDTO> requests) {
		FeedbackRequestDTO openedRequest = requests.stream()
				.filter(request -> !"NOMINATIONS".equalsIgnoreCase(request.getStatus()))
				.findFirst().orElse(null);
		if (openedRequest == null) {
			return;
		}
		var report = feedback360ReportService.getReport(openedRequest.getId());
		var ratingsByEmployeeId = report.getAppraisees().stream()
				.filter(appraisee -> appraisee.getPmsRating() != null)
				.collect(java.util.stream.Collectors.toMap(
						com.pms.system.pms.dto.Feedback360ReportDTO.AppraiseeResult::getEmployeeId,
						com.pms.system.pms.dto.Feedback360ReportDTO.AppraiseeResult::getPmsRating,
						(existingRating, duplicateRating) -> existingRating));
		requests.forEach(request -> request.setPmsRating(ratingsByEmployeeId.get(request.getEmployeeId())));
	}

	@GetMapping("/360-nominations/{requestId}")
	public String editAnnual360Nominations(@PathVariable Long requestId, Model model, Principal principal) {
		requireHrAdministrator(principal);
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
		requireHrAdministrator(principal);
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
		requireHrAdministrator(principal);
		var report = feedback360ReportService.getReport(requestId);
		StringBuilder csv = new StringBuilder("Cycle,Appraisee,General responses,Self responses,Self average score,PMS rating,Question,Category,External average score,Self question average,Question rating,P35,P50,P75,P100,Individual evaluator scores\r\n");
		for (var appraisee : report.getAppraisees()) {
			for (int index = 0; index < report.getQuestions().size(); index++) {
				var question = report.getQuestions().get(index);
				var score = appraisee.getQuestionScores().get(index);
				csv.append(csvValue(report.getCycleName())).append(',')
						.append(csvValue(appraisee.getEmployeeName())).append(',')
						.append(appraisee.getResponseCount()).append(',')
								.append(appraisee.getSelfResponseCount()).append(',')
								.append(csvValue(appraisee.getSelfAverageScore())).append(',')
								.append(csvValue(appraisee.getPmsRating())).append(',')
						.append(csvValue(question.getQuestionText())).append(',')
						.append(csvValue(question.getCategory())).append(',')
						.append(csvValue(score.getAverageScore())).append(',')
								.append(csvValue(appraisee.getSelfQuestionScores().get(index).getAverageScore())).append(',')
								.append(csvValue(score.getRating())).append(',')
						.append(csvValue(question.getPercentile35())).append(',')
						.append(csvValue(question.getPercentile50())).append(',')
						.append(csvValue(question.getPercentile75())).append(',')
						.append(csvValue(question.getPercentile100())).append(',')
						.append(csvValue(evaluatorScoreSummary(appraisee, index))).append("\r\n");
			}
		}
		return ResponseEntity.ok()
				.header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"360-feedback-results.csv\"")
				.contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
				.body(csv.toString().getBytes(StandardCharsets.UTF_8));
	}

	@GetMapping("/360-results/{requestId}/export.xlsx")
	public ResponseEntity<byte[]> exportAnnual360ResultsExcel(@PathVariable Long requestId, Principal principal) {
		requireHrAdministrator(principal);
		var report = feedback360ReportService.getReport(requestId);
		String[] headers = { "Cycle", "Appraisee", "General responses", "Self responses", "Self average score",
				"PMS rating", "Question", "Category", "External average score", "Self question average",
				"Question rating", "P35", "P50", "P75", "P100", "Individual evaluator scores" };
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
					var score = appraisee.getQuestionScores().get(index);
					Row row = sheet.createRow(rowNumber++);
					Object[] values = { report.getCycleName(), appraisee.getEmployeeName(), appraisee.getResponseCount(),
							appraisee.getSelfResponseCount(), appraisee.getSelfAverageScore(), appraisee.getPmsRating(),
							question.getQuestionText(), question.getCategory(), score.getAverageScore(),
							appraisee.getSelfQuestionScores().get(index).getAverageScore(), score.getRating(),
							question.getPercentile35(), question.getPercentile50(), question.getPercentile75(),
							question.getPercentile100(), evaluatorScoreSummary(appraisee, index) };
					for (int column = 0; column < values.length; column++) {
						setExcelCellValue(row.createCell(column), values[column]);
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

	private String evaluatorScoreSummary(com.pms.system.pms.dto.Feedback360ReportDTO.AppraiseeResult appraisee,
			int questionIndex) {
		if (appraisee.getEvaluatorScores() == null) {
			return "";
		}
		return appraisee.getEvaluatorScores().stream()
				.map(evaluator -> evaluator.getLabel() + ": "
						+ (evaluator.getQuestionScores().get(questionIndex).getScore() == null
								? "—" : evaluator.getQuestionScores().get(questionIndex).getScore()))
				.collect(java.util.stream.Collectors.joining("; "));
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
			requireHrAdministrator(principal);
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					"Annual 360 assignments are immutable; rerun assignment only before responses are received.");
		}
		model.addAttribute("request", request);
		populateFormOptions(model);
		return DISPLAY_REQUEST_FORM;
	}

	@GetMapping("/code/{requestCode}")
	public ResponseEntity<FeedbackRequestDTO> getFeedbackRequestByCode(@PathVariable String requestCode,
			Principal principal) {
		FeedbackRequestDTO request = feedbackRequestService.getFeedbackRequestByCode(requestCode);
		if ("360".equalsIgnoreCase(request.getFeedbackType())) {
			requireHrAdministrator(principal);
		}
		return ResponseEntity.ok(request);
	}

	@GetMapping("/employee/{employeeId}")
	public ResponseEntity<List<FeedbackRequestDTO>> getByEmployeeId(@PathVariable Long employeeId, Principal principal) {
		return ResponseEntity.ok(feedbackRequestService.getByEmployeeId(employeeId).stream()
				.filter(request -> isHrAdministrator(principal) || !"360".equalsIgnoreCase(request.getFeedbackType()))
				.toList());
	}

	@GetMapping("/type/{feedbackType}")
	public ResponseEntity<List<FeedbackRequestDTO>> getByFeedbackType(@PathVariable String feedbackType,
			Principal principal) {
		if ("360".equalsIgnoreCase(feedbackType)) {
			requireHrAdministrator(principal);
		}
		return ResponseEntity.ok(feedbackRequestService.getByFeedbackType(feedbackType));
	}

	@GetMapping("/status/{status}")
	public ResponseEntity<List<FeedbackRequestDTO>> getByStatus(@PathVariable String status, Principal principal) {
		return ResponseEntity.ok(feedbackRequestService.getByStatus(status).stream()
				.filter(request -> isHrAdministrator(principal) || !"360".equalsIgnoreCase(request.getFeedbackType()))
				.toList());
	}

	@PutMapping("/{id}")
	public ResponseEntity<FeedbackRequestDTO> updateFeedbackRequest(@PathVariable Long id,
			@RequestBody FeedbackRequestDTO dto, Principal principal) {
		FeedbackRequestDTO existing = feedbackRequestService.getFeedbackRequestById(id);
		if ("360".equalsIgnoreCase(existing.getFeedbackType()) || "360".equalsIgnoreCase(dto.getFeedbackType())) {
			requireHrAdministrator(principal);
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					"Annual 360 assignments are managed by the annual HR assignment workflow.");
		}
		log.info("Request to update feedback request ID: {}", id);
		return ResponseEntity.ok(feedbackRequestService.updateFeedbackRequest(id, dto));
	}

	@PatchMapping("/{id}/status")
	public ResponseEntity<Void> updateStatus(@PathVariable Long id, @RequestParam String status, Principal principal) {
		FeedbackRequestDTO request = feedbackRequestService.getFeedbackRequestById(id);
		if ("360".equalsIgnoreCase(request.getFeedbackType())) {
			requireHrAdministrator(principal);
		}
		log.info("Request to update feedback request status ID: {}", id);
		feedbackRequestService.updateStatus(id, status);
		return ResponseEntity.noContent().build();
	}

	@DeleteMapping("/{id}")
	public ResponseEntity<Void> deleteFeedbackRequest(@PathVariable Long id, Principal principal) {
		FeedbackRequestDTO request = feedbackRequestService.getFeedbackRequestById(id);
		if ("360".equalsIgnoreCase(request.getFeedbackType())) {
			requireHrAdministrator(principal);
		}
		log.info("Request to delete feedback request ID: {}", id);
		feedbackRequestService.deleteFeedbackRequest(id);
		return ResponseEntity.noContent().build();
	}

	private void populateFormOptions(Model model) {
		model.addAttribute("employees", employeeRepository.findAll());
	}

	private void requireCanRequestForEmployee(Long employeeId, Principal principal) {
		if (isAdmin(principal)) {
			return;
		}
		Employee actor = getCurrentEmployee(principal);
		if (employeeId == null) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Select an employee for this request.");
		}
		if (actor.getId().equals(employeeId)) {
			return;
		}
		boolean isDirectReport = employeeRepository.findByManagerId(actor.getId()).stream()
				.anyMatch(employee -> employee.getId().equals(employeeId));
		if (!isDirectReport) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN,
					"You can request feedback only for yourself or your direct reports.");
		}
	}

	private Employee getCurrentEmployee(Principal principal) {
		if (principal == null) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sign in to request feedback.");
		}
		User user = userRepository.findByUsername(principal.getName())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "User account not found."));
		if (user.getEmailAddress() == null || user.getEmailAddress().isBlank()) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Your account is not linked to an employee profile.");
		}
		return employeeRepository.findByEmailIgnoreCase(user.getEmailAddress().trim())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "No employee profile matches your account."));
	}

	private boolean isAdmin(Principal principal) {
		return principal != null && userRepository.findByUsername(principal.getName()).stream()
				.flatMap(user -> user.getUserRoles().stream())
				.map(userRole -> userRole.getRole().getRoleName())
				.anyMatch(role -> "ADMIN".equalsIgnoreCase(role) || "ROLE_ADMIN".equalsIgnoreCase(role)
						|| "APPROVER".equalsIgnoreCase(role) || "ROLE_APPROVER".equalsIgnoreCase(role));
	}

	private void requireHrAdministrator(Principal principal) {
		if (!isHrAdministrator(principal)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN,
					"Only the HR Administrator can manage annual 360-degree feedback.");
		}
	}

	private boolean isHrAdministrator(Principal principal) {
		return principal != null && userRepository.findByUsername(principal.getName()).stream()
				.flatMap(user -> user.getUserRoles().stream())
				.map(userRole -> userRole.getRole().getRoleName())
				.anyMatch(role -> "ADMIN".equalsIgnoreCase(role) || "ROLE_ADMIN".equalsIgnoreCase(role)
						|| "APPROVER".equalsIgnoreCase(role) || "ROLE_APPROVER".equalsIgnoreCase(role)
						|| "HR_ADMIN".equalsIgnoreCase(role) || "ROLE_HR_ADMIN".equalsIgnoreCase(role)
						|| "HR_ADMINISTRATOR".equalsIgnoreCase(role)
						|| "ROLE_HR_ADMINISTRATOR".equalsIgnoreCase(role)
						|| "CHIEF_HR".equalsIgnoreCase(role) || "ROLE_CHIEF_HR".equalsIgnoreCase(role));
	}
}

package com.pms.system.calibration.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.pms.system.enums.CalibrationStatus;
import com.pms.system.pms.dto.CalibrationDTO;
import com.pms.system.pms.entity.Calibration;
import com.pms.system.pms.entity.Rating;
import com.pms.system.pms.repository.CalibrationRepository;

import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Controller
@RequestMapping("/calibration")
@RequiredArgsConstructor
@Slf4j
public class CalibrationController {

	private static final String CALIBRATION_MODEL_ATTRIBUTE = "calibration";
	private static final String STATUSES_MODEL_ATTRIBUTE = "statuses";
	private static final String CALIBRATION_REDIRECT = "redirect:/calibration/all";

	private final CalibrationRepository calibrationRepository;
	private final EntityManager entityManager;

	@GetMapping
	public String index() {
		return CALIBRATION_REDIRECT;
	}

	@GetMapping("/all")
	public String calibration(Model model) {
		log.info("Show all calibrations");
		List<CalibrationDTO> calibrations = calibrationRepository.findAll().stream()
				.map(this::toDTO)
				.toList();
		model.addAttribute("calibrations", calibrations);
		model.addAttribute(CALIBRATION_MODEL_ATTRIBUTE, new CalibrationDTO());
		model.addAttribute(STATUSES_MODEL_ATTRIBUTE, CalibrationStatus.values());
		return "calibration/calibration-list";
	}

	@GetMapping("/form")
	public String showForm(Model model) {
		model.addAttribute(CALIBRATION_MODEL_ATTRIBUTE, new CalibrationDTO());
		model.addAttribute(STATUSES_MODEL_ATTRIBUTE, CalibrationStatus.values());
		return "calibration/calibration-form";
	}

	@PostMapping("/save")
	public String save(@ModelAttribute CalibrationDTO calibrationDTO, RedirectAttributes redirectAttributes) {
		log.info("Save calibration");
		Calibration calibration = calibrationDTO.getId() == null
				? new Calibration()
				: calibrationRepository.findById(calibrationDTO.getId())
						.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
								"Calibration not found."));
		if (calibrationDTO.getRatingId() == null) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A rating is required for calibration.");
		}
		Rating rating = entityManager.find(Rating.class, calibrationDTO.getRatingId());
		if (rating == null) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Rating not found.");
		}
		calibration.setRating(rating);
		calibration.setOriginalScore(calibrationDTO.getOriginalScore());
		calibration.setCalibratedScore(calibrationDTO.getCalibratedScore());
		calibration.setOriginalRating(calibrationDTO.getOriginalRating());
		calibration.setCalibratedRating(calibrationDTO.getCalibratedRating());
		calibration.setCalibrationRemarks(calibrationDTO.getCalibrationRemarks());
		if (calibrationDTO.getStatus() != null) {
			calibration.setStatus(calibrationDTO.getStatus());
		}
		calibration.setCalibratedAt(calibrationDTO.getCalibratedAt());
		calibration.setCalibratedBy(calibrationDTO.getCalibratedBy());
		calibration.setApprovedAt(calibrationDTO.getApprovedAt());
		calibration.setApprovedBy(calibrationDTO.getApprovedBy());
		calibrationRepository.save(calibration);
		redirectAttributes.addFlashAttribute("successMessage", "Calibration saved successfully!");
		return CALIBRATION_REDIRECT;
	}

	@GetMapping("/edit/{id}")
	public String edit(@PathVariable Long id, Model model) {
		CalibrationDTO calibration = calibrationRepository.findById(id)
				.map(this::toDTO)
				.orElse(new CalibrationDTO());
		model.addAttribute(CALIBRATION_MODEL_ATTRIBUTE, calibration);
		model.addAttribute(STATUSES_MODEL_ATTRIBUTE, CalibrationStatus.values());
		return "calibration/calibration-form";
	}

	private CalibrationDTO toDTO(Calibration calibration) {
		return CalibrationDTO.builder()
				.id(calibration.getId())
				.ratingId(calibration.getRating() == null ? null : calibration.getRating().getId())
				.originalScore(calibration.getOriginalScore())
				.calibratedScore(calibration.getCalibratedScore())
				.originalRating(calibration.getOriginalRating())
				.calibratedRating(calibration.getCalibratedRating())
				.calibrationRemarks(calibration.getCalibrationRemarks())
				.status(calibration.getStatus())
				.calibratedAt(calibration.getCalibratedAt())
				.calibratedBy(calibration.getCalibratedBy())
				.approvedAt(calibration.getApprovedAt())
				.approvedBy(calibration.getApprovedBy())
				.build();
	}

	@GetMapping("/delete/{id}")
	public String delete(@PathVariable Long id, RedirectAttributes redirectAttributes) {
		log.info("Delete calibration: {}", id);
		calibrationRepository.deleteById(id);
		redirectAttributes.addFlashAttribute("successMessage", "Calibration deleted successfully!");
		return CALIBRATION_REDIRECT;
	}
}

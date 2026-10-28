package com.pms.system.designation.controller;

import java.util.List;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.pms.system.designation.service.DesignationService;
import com.pms.system.pms.dto.DesignationDTO;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Controller
@RequestMapping("/designations")
@RequiredArgsConstructor
@Slf4j
public class DesignationController {

	// call repo and service
	private final DesignationService designationService;

	// set the form to variable
	private static String DISPLAY_DWSIGNATION_ENTIRY_FROM = "designation/designation-form";
	private static String DISPLAY_DESIGNATION_LIST_FORM = "designation/designation-lst-form";

	// show the entry form
	@GetMapping("/designation-form")
	public String showDesignationForm(Model model) {

		log.info("show designation entry form");

		DesignationDTO designation = new DesignationDTO();
		model.addAttribute("designation", designation);

		return DISPLAY_DWSIGNATION_ENTIRY_FROM;
	}

	// post
	@PostMapping("/save")
	public String saveDesignation(@Valid @ModelAttribute("designation") DesignationDTO designationDTO,
			BindingResult result, RedirectAttributes redirectAttributes) {

		log.info("Calling the save procedure");
		
		if (result.hasErrors()) {
			return DISPLAY_DWSIGNATION_ENTIRY_FROM;
		}

		if (designationDTO.getId() == null) {

			designationService.createDesignation(designationDTO);

			redirectAttributes.addFlashAttribute("successMessage", "Designation created successfully.");

		} else {

			designationService.updateDesignation(designationDTO.getId(), designationDTO);

			redirectAttributes.addFlashAttribute("successMessage", "Designation updated successfully.");
		}

		return "redirect:/designations/designation-form";
	}

	// list the designation
	@GetMapping("/all")
	public String showDesignationList(Model model) {

		log.info("show all the designation");
		
		List<DesignationDTO> designations = designationService.getAllDesignation();

		model.addAttribute("designations", designations);
		model.addAttribute("totalDesignations", designations.size());
		model.addAttribute("activeDesignations",
				designations.stream().filter(designation -> Boolean.TRUE.equals(designation.getActive())).count());
		model.addAttribute("inactiveDesignations",
				designations.stream().filter(designation -> Boolean.FALSE.equals(designation.getActive())).count());

		return DISPLAY_DESIGNATION_LIST_FORM;
	}

	// edit the designation
	@GetMapping("/edit/{id}")
	public String editDesignation(@PathVariable Long id, Model model) {

		log.info("Edit the designation by Id");
		
		DesignationDTO designation = designationService.getDesignationById(id);

		model.addAttribute("designation", designation);

		return DISPLAY_DWSIGNATION_ENTIRY_FROM;
	}
}

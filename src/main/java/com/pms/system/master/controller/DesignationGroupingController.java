package com.pms.system.master.controller;

import java.util.ArrayList;
import java.util.Map;
import java.util.TreeMap;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.pms.system.designation.service.DesignationService;
import com.pms.system.designation.DesignationTitleKey;
import com.pms.system.master.service.DesignationGroupingService;
import com.pms.system.master.service.EmployeeGroupService;
import com.pms.system.pms.dto.DesignationDTO;
import com.pms.system.pms.dto.DesignationGroupingDTO;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@Controller
@RequiredArgsConstructor
@RequestMapping("/designation-groupings")
public class DesignationGroupingController {

	private static final String FORM = "master/designation-grouping-form";
	private static final String LIST = "master/designation-grouping-list";

	private final DesignationGroupingService groupingService;
	private final DesignationService designationService;
	private final EmployeeGroupService employeeGroupService;

	@GetMapping
	public String index() {
		return "redirect:/designation-groupings/all";
	}

	@GetMapping("/all")
	public String list(Model model) {
		var groupings = groupingService.getAllGroupedByTitle();
		model.addAttribute("groupings", groupings);
		model.addAttribute("totalGroupings", groupings.size());
		model.addAttribute("activeGroupings",
				groupings.stream().filter(grouping -> Boolean.TRUE.equals(grouping.getActive())).count());
		model.addAttribute("inactiveGroupings",
				groupings.stream().filter(grouping -> Boolean.FALSE.equals(grouping.getActive())).count());
		return LIST;
	}

	@GetMapping("/form")
	public String createForm(Model model) {
		model.addAttribute("grouping", new DesignationGroupingDTO());
		loadOptions(model);
		return FORM;
	}

	@GetMapping("/edit/{id}")
	public String editForm(@PathVariable Long id, Model model) {
		model.addAttribute("grouping", groupingService.getGroupedById(id));
		loadOptions(model);
		return FORM;
	}

	@PostMapping("/save")
	public String save(@Valid @ModelAttribute("grouping") DesignationGroupingDTO grouping,
			BindingResult bindingResult, Model model, RedirectAttributes redirectAttributes) {
		if (bindingResult.hasErrors()) {
			loadOptions(model);
			return FORM;
		}
		try {
			groupingService.save(grouping);
			redirectAttributes.addFlashAttribute("successMessage", "Designation performance group saved successfully.");
			return "redirect:/designation-groupings/all";
		} catch (IllegalArgumentException e) {
			model.addAttribute("error", e.getMessage());
			loadOptions(model);
			return FORM;
		}
	}

	private void loadOptions(Model model) {
		Map<String, DesignationDTO> designationsByTitle = new TreeMap<>();
		for (DesignationDTO designation : designationService.getAllDesignation()) {
			String label = DesignationTitleKey.label(designation);
			String titleKey = DesignationTitleKey.normalize(label);
			if (!titleKey.isEmpty()) {
				designationsByTitle.putIfAbsent(titleKey,
						new DesignationDTO(DesignationTitleKey.selector(label), label));
			}
		}
		model.addAttribute("designations", new ArrayList<>(designationsByTitle.values()));
		model.addAttribute("performanceGroups", employeeGroupService.getPerformanceGroups());
	}
}

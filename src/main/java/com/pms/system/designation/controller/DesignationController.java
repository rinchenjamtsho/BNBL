package com.pms.system.designation.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseBody;

import com.pms.system.designation.service.DesignationService;
import com.pms.system.pms.dto.DesignationDTO;

import lombok.RequiredArgsConstructor;

@Controller
@RequestMapping("/designations")
@RequiredArgsConstructor
public class DesignationController {

	private final DesignationService designationService;

	@GetMapping({ "", "/all" })
	public String getDesignationsPage(Model model) {
		List<DesignationDTO> designations = designationService.getAllDesignation();
		model.addAttribute("designations", designations);
		model.addAttribute("totalDesignations", designations.size());
		return "designation/designation-lst-form";
	}

	@ResponseBody
	@GetMapping("/active")
	public ResponseEntity<List<DesignationDTO>> getDesignations() {
		return ResponseEntity.ok(designationService.getAllDesignation());
	}

	@ResponseBody
	@GetMapping("/code/{designationCode}")
	public ResponseEntity<DesignationDTO> getDesignationByCode(@PathVariable String designationCode) {
		return ResponseEntity.ok(designationService.getDesignationByCode(designationCode));
	}
}

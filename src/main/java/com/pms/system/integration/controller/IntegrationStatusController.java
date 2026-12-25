package com.pms.system.integration.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import com.pms.system.pms.repository.ErpEmployeeEventRepository;
import lombok.RequiredArgsConstructor;

@Controller
@RequestMapping("/integration/status")
@RequiredArgsConstructor
public class IntegrationStatusController {

	private final ErpEmployeeEventRepository eventRepository;

	@GetMapping
	public String status(Model model) {
		var events = eventRepository.findAllByOrderByReceivedAtDesc();
		model.addAttribute("events", events);
		model.addAttribute("totalEvents", events.size());
		model.addAttribute("processedEvents",
				events.stream().filter(event -> "PROCESSED".equals(event.getProcessingStatus())).count());
		model.addAttribute("failedEvents",
				events.stream().filter(event -> "FAILED".equals(event.getProcessingStatus())).count());
		model.addAttribute("staleEvents",
				events.stream().filter(event -> "STALE".equals(event.getProcessingStatus())).count());
		return "integration/integration-status";
	}
}

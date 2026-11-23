package com.pms.system.analytics.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.pms.system.analytics.service.AnalyticsMeasure;
import com.pms.system.analytics.service.AnalyticsMeasureConfigurationService;
import com.pms.system.analytics.service.AnalyticsMeasureConfigurationService.MeasureSetting;
import com.pms.system.analytics.service.AnalyticsMeasureConfigurationService.MeasureSettingUpdate;

class AnalyticsMeasureConfigurationControllerTest {

	@Test
	void rendersApprovedMeasureSettingsForTheAuthorizedManager() {
		AnalyticsMeasureConfigurationService service = org.mockito.Mockito.mock(
				AnalyticsMeasureConfigurationService.class);
		AnalyticsMeasureConfigurationController controller = new AnalyticsMeasureConfigurationController(service);
		MeasureSetting setting = new MeasureSetting("GOAL_COUNT", "Goal count", "Goals monitored", true, false);
		when(service.settingsForManager("hr")).thenReturn(List.of(setting));
		ExtendedModelMap model = new ExtendedModelMap();

		String view = controller.configuration(() -> "hr", model);

		assertEquals("analytics/measure-configuration", view);
		assertEquals(List.of(setting), model.getAttribute("measures"));
		verify(service).settingsForManager("hr");
	}

	@Test
	void savesOnlyApprovedMeasureKeys() {
		AnalyticsMeasureConfigurationService service = org.mockito.Mockito.mock(
				AnalyticsMeasureConfigurationService.class);
		AnalyticsMeasureConfigurationController controller = new AnalyticsMeasureConfigurationController(service);
		Map<String, String> form = new HashMap<>();
		for (AnalyticsMeasure measure : AnalyticsMeasure.values()) {
			form.put("label_" + measure.name(), measure.defaultLabel());
			if (measure.enabledByDefault()) {
				form.put("enabled_" + measure.name(), "on");
			}
		}
		RedirectAttributes redirectAttributes = org.mockito.Mockito.mock(RedirectAttributes.class);

		String result = controller.save(form, () -> "hr", redirectAttributes);

		assertEquals("redirect:/analytics/measures/configuration", result);
		org.mockito.ArgumentCaptor<List<MeasureSettingUpdate>> updates =
				org.mockito.ArgumentCaptor.forClass(List.class);
		verify(service).save(org.mockito.ArgumentMatchers.eq("hr"), updates.capture());
		assertEquals(AnalyticsMeasure.values().length, updates.getValue().size());
		assertFalse(updates.getValue().stream()
				.filter(update -> update.key().equals("GOAL_COUNT"))
				.findFirst().orElseThrow().enabled());
	}

	@Test
	void rejectsRequestsWithoutAnAuthenticatedPrincipal() {
		AnalyticsMeasureConfigurationController controller = new AnalyticsMeasureConfigurationController(
				org.mockito.Mockito.mock(AnalyticsMeasureConfigurationService.class));

		assertThrows(ResponseStatusException.class,
				() -> controller.configuration(null, new ExtendedModelMap()));
	}
}

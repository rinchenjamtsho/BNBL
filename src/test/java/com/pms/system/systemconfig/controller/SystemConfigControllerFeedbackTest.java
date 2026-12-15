package com.pms.system.systemconfig.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;

import java.math.BigDecimal;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

import com.pms.system.menu.service.RoleMenuPermissionService;
import com.pms.system.systemconfig.service.SystemConfigService;

class SystemConfigControllerFeedbackTest {

	@Test
	void rejectedExecutiveWeightsUsePopupErrorFlashAttribute() {
		SystemConfigService systemConfigService = mock(SystemConfigService.class);
		SystemConfigController controller = new SystemConfigController(systemConfigService,
				mock(RoleMenuPermissionService.class));
		BigDecimal individualWeight = new BigDecimal("60");
		BigDecimal corporateWeight = new BigDecimal("30");
		doThrow(new IllegalArgumentException("Weights must add up to 100%."))
				.when(systemConfigService)
				.updateExecutiveAppraisalWeightConfiguration(individualWeight, corporateWeight, "admin");
		RedirectAttributesModelMap redirectAttributes = new RedirectAttributesModelMap();

		String redirect = controller.updateExecutiveAppraisalWeights(individualWeight, corporateWeight,
				() -> "admin", redirectAttributes);

		assertEquals("redirect:/system-config/executive-weights", redirect);
		assertEquals(Map.of("errorMessage", "Weights must add up to 100%."),
				redirectAttributes.getFlashAttributes());
	}
}

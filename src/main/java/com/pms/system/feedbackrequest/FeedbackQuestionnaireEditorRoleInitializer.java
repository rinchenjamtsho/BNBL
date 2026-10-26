package com.pms.system.feedbackrequest;

import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.pms.system.user.entity.Role;
import com.pms.system.user.repository.RoleRepository;
import com.pms.system.util.DateUtil;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class FeedbackQuestionnaireEditorRoleInitializer implements CommandLineRunner {

	private static final String ROLE_NAME = "360_QUESTIONNAIRE_EDITOR";

	private final RoleRepository roleRepository;

	@Override
	@Transactional
	public void run(String... args) {
		if (roleRepository.findByRoleName(ROLE_NAME).isPresent()) {
			return;
		}
		Role role = new Role();
		role.setRoleId(Long.parseLong(DateUtil.getUniqueID()));
		role.setRoleName(ROLE_NAME);
		roleRepository.save(role);
	}
}

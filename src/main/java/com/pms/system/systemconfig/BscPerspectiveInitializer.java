package com.pms.system.systemconfig;

import java.util.List;

import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.pms.system.pms.entity.BscPerspective;
import com.pms.system.pms.repository.BscPerspectiveRepository;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class BscPerspectiveInitializer implements CommandLineRunner {

	private final BscPerspectiveRepository bscPerspectiveRepository;

	@Override
	@Transactional
	public void run(String... args) {
		List<BscPerspective> standardPerspectives = List.of(
				perspective("FINANCIAL", "Financial", "Financial stewardship and sustainable value.", 1),
				perspective("CUSTOMER", "Customer", "Customer outcomes, service, and relationships.", 2),
				perspective("INTERNAL_PROCESSES", "Internal Processes",
						"Operational effectiveness, quality, and control.", 3),
				perspective("LEARNING_GROWTH", "Learning & Growth",
						"People, capability, innovation, and organizational learning.", 4));
		for (BscPerspective standard : standardPerspectives) {
			bscPerspectiveRepository.findByPerspectiveCode(standard.getPerspectiveCode()).ifPresentOrElse(
					existing -> {
						if (!Boolean.TRUE.equals(existing.getActive())) {
							existing.setActive(true);
							bscPerspectiveRepository.save(existing);
						}
					},
					() -> bscPerspectiveRepository.save(standard));
		}
	}

	private BscPerspective perspective(String code, String name, String description, int displayOrder) {
		BscPerspective perspective = new BscPerspective();
		perspective.setPerspectiveCode(code);
		perspective.setPerspectiveName(name);
		perspective.setDescription(description);
		perspective.setDisplayOrder(displayOrder);
		perspective.setActive(true);
		return perspective;
	}
}

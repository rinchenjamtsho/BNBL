package com.pms.system.strategicobjective.service.impl;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pms.system.pms.dto.StrategicObjectiveDTO;
import com.pms.system.pms.entity.BscPerspective;
import com.pms.system.pms.entity.PerformanceCycle;
import com.pms.system.pms.entity.StrategicObjective;
import com.pms.system.pms.mapper.StrategicObjectiveMapper;
import com.pms.system.pms.repository.BscPerspectiveRepository;
import com.pms.system.pms.repository.GoalRepository;
import com.pms.system.pms.repository.OkrRepository;
import com.pms.system.pms.repository.PerformanceCycleRepository;
import com.pms.system.pms.repository.StrategicObjectiveRepository;
import com.pms.system.strategicobjective.service.StrategicObjectiveService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class StrategicObjectiveServiceImpl implements StrategicObjectiveService {

	private final StrategicObjectiveRepository strategicObjectiveRepository;

	private final GoalRepository goalRepository;

	private final OkrRepository okrRepository;

	private final BscPerspectiveRepository bscPerspectiveRepository;

	private final PerformanceCycleRepository performanceCycleRepository;

	private final StrategicObjectiveMapper strategicObjectiveMapper;

	@Override
	public StrategicObjectiveDTO createStrategicObjective(StrategicObjectiveDTO dto) {

		log.info("Creating strategic objective: {}", dto.getObjectiveCode());

		if (strategicObjectiveRepository.existsByObjectiveCode(dto.getObjectiveCode())) {
			throw new RuntimeException("Strategic objective code already exists: " + dto.getObjectiveCode());
		}

		StrategicObjective objective = strategicObjectiveMapper.toEntity(dto);

		assignAndValidateAlignment(dto, objective);

		if (objective.getActive() == null) {
			objective.setActive(true);
		}

		StrategicObjective savedObjective = strategicObjectiveRepository.save(objective);

		log.info("Strategic objective created successfully. ID: {}", savedObjective.getId());

		return toDTO(savedObjective);
	}

	@Override
	@Transactional(readOnly = true)
	public List<StrategicObjectiveDTO> getAllStrategicObjectives() {
		return strategicObjectiveRepository.findAll().stream().map(this::toDTO).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<StrategicObjectiveDTO> getActiveStrategicObjectives() {
		return strategicObjectiveRepository.findByActiveTrueOrderByObjectiveNameAsc().stream()
				.map(this::toDTO).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public StrategicObjectiveDTO getStrategicObjectiveById(Long id) {
		StrategicObjective objective = strategicObjectiveRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Strategic objective not found with ID: " + id));
		return toDTO(objective);
	}

	@Override
	@Transactional(readOnly = true)
	public StrategicObjectiveDTO getStrategicObjectiveByCode(String objectiveCode) {
		StrategicObjective objective = strategicObjectiveRepository.findByObjectiveCode(objectiveCode)
				.orElseThrow(() -> new RuntimeException("Strategic objective not found with code: " + objectiveCode));
		return toDTO(objective);
	}

	@Override
	@Transactional(readOnly = true)
	public List<StrategicObjectiveDTO> getByBscPerspectiveId(Long bscPerspectiveId) {
		return strategicObjectiveRepository.findByBscPerspectiveIdOrderByObjectiveNameAsc(bscPerspectiveId).stream()
				.map(this::toDTO).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<StrategicObjectiveDTO> getByParentObjectiveId(Long parentObjectiveId) {
		return strategicObjectiveRepository.findByParentObjectiveIdOrderByObjectiveNameAsc(parentObjectiveId).stream()
				.map(this::toDTO).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<StrategicObjectiveDTO> getByObjectiveLevelAndYear(String objectiveLevel, Integer targetYear) {
		return strategicObjectiveRepository
				.findByObjectiveLevelAndTargetYearOrderByObjectiveNameAsc(objectiveLevel, targetYear).stream()
				.map(this::toDTO).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<StrategicObjectiveDTO> getRootObjectives() {
		return strategicObjectiveRepository.findRootObjectives().stream().map(this::toDTO).toList();
	}

	@Override
	public StrategicObjectiveDTO updateStrategicObjective(Long id, StrategicObjectiveDTO dto) {
		log.info("Updating strategic objective ID: {}", id);

		StrategicObjective objective = strategicObjectiveRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Strategic objective not found with ID: " + id));
		Long currentPerspectiveId = objective.getBscPerspective() == null
				? null
				: objective.getBscPerspective().getId();
		boolean alignmentChanged = !java.util.Objects.equals(currentPerspectiveId, dto.getBscPerspectiveId())
				|| !java.util.Objects.equals(objective.getPerformanceCycleId(), dto.getPerformanceCycleId());
		if (alignmentChanged && (goalRepository.existsByStrategicObjectiveId(id)
				|| okrRepository.existsByStrategicObjectiveId(id))) {
			throw new IllegalStateException(
					"An objective linked to OKRs or employee goals cannot be moved to another perspective or cycle.");
		}

		if (dto.getObjectiveCode() != null
				&& !dto.getObjectiveCode().equalsIgnoreCase(objective.getObjectiveCode())) {
			if (strategicObjectiveRepository.existsByObjectiveCode(dto.getObjectiveCode())) {
				throw new RuntimeException("Strategic objective code already exists: " + dto.getObjectiveCode());
			}
		}

		strategicObjectiveMapper.updateEntity(dto, objective);
		assignAndValidateAlignment(dto, objective);

		StrategicObjective updatedObjective = strategicObjectiveRepository.save(objective);

		log.info("Strategic objective updated successfully. ID: {}", updatedObjective.getId());

		return toDTO(updatedObjective);
	}

	private StrategicObjectiveDTO toDTO(StrategicObjective objective) {
		StrategicObjectiveDTO dto = strategicObjectiveMapper.toDTO(objective);
		if (objective.getBscPerspective() != null) {
			dto.setBscPerspectiveName(objective.getBscPerspective().getPerspectiveName());
		}
		if (objective.getParentObjectiveId() != null) {
			strategicObjectiveRepository.findById(objective.getParentObjectiveId())
					.ifPresent(parent -> dto.setParentObjectiveName(parent.getObjectiveName()));
		}
		if (objective.getPerformanceCycleId() != null) {
			dto.setPerformanceCycleName(performanceCycleRepository.findById(objective.getPerformanceCycleId())
					.map(PerformanceCycle::getCycleName).orElse(null));
		}
		return dto;
	}

	private void assignAndValidateAlignment(StrategicObjectiveDTO dto, StrategicObjective objective) {
		if (dto.getBscPerspectiveId() == null) {
			throw new IllegalArgumentException("Every strategic objective must belong to a BSC perspective.");
		}
		BscPerspective perspective = bscPerspectiveRepository.findById(dto.getBscPerspectiveId())
				.filter(item -> Boolean.TRUE.equals(item.getActive()))
				.orElseThrow(() -> new IllegalArgumentException("Select an active BSC perspective."));
		if (dto.getPerformanceCycleId() == null) {
			throw new IllegalArgumentException("Assign the strategic objective to a performance cycle.");
		}
		PerformanceCycle cycle = performanceCycleRepository.findById(dto.getPerformanceCycleId())
				.filter(item -> Boolean.TRUE.equals(item.getActive()))
				.orElseThrow(() -> new IllegalArgumentException("Select an active performance cycle."));
		String level = dto.getObjectiveLevel() == null ? "" : dto.getObjectiveLevel().trim().toUpperCase();
		if (!List.of("ORGANIZATIONAL", "VERTICAL", "DEPARTMENT", "INDIVIDUAL").contains(level)) {
			throw new IllegalArgumentException("Select a valid objective level.");
		}
		if ("ORGANIZATIONAL".equals(level)) {
			if (dto.getParentObjectiveId() != null) {
				throw new IllegalArgumentException("An organizational objective cannot have a parent objective.");
			}
		} else {
			if (dto.getParentObjectiveId() == null) {
				throw new IllegalArgumentException("Select the parent objective to preserve the strategy cascade.");
			}
			if (objective.getId() != null && objective.getId().equals(dto.getParentObjectiveId())) {
				throw new IllegalArgumentException("An objective cannot be its own parent.");
			}
			StrategicObjective parent = strategicObjectiveRepository.findById(dto.getParentObjectiveId())
					.filter(item -> Boolean.TRUE.equals(item.getActive()))
					.orElseThrow(() -> new IllegalArgumentException("Select an active parent objective."));
			String parentLevel = parent.getObjectiveLevel() == null ? "" : parent.getObjectiveLevel().toUpperCase();
			String requiredParentLevel = switch (level) {
				case "VERTICAL" -> "ORGANIZATIONAL";
				case "DEPARTMENT" -> "VERTICAL";
				case "INDIVIDUAL" -> "DEPARTMENT";
				default -> throw new IllegalArgumentException("Select a valid objective level.");
			};
			if (!requiredParentLevel.equals(parentLevel)) {
				throw new IllegalArgumentException(level + " objectives must cascade from a "
						+ requiredParentLevel.toLowerCase() + " objective.");
			}
			if (!cycle.getId().equals(parent.getPerformanceCycleId())) {
				throw new IllegalArgumentException("Parent and child objectives must belong to the same performance cycle.");
			}
			if (parent.getBscPerspective() == null
					|| !perspective.getId().equals(parent.getBscPerspective().getId())) {
				throw new IllegalArgumentException("Parent and child objectives must use the same BSC perspective.");
			}
		}
		if (objective.getId() != null) {
			for (StrategicObjective child : strategicObjectiveRepository
					.findByParentObjectiveIdOrderByObjectiveNameAsc(objective.getId())) {
				if (!cycle.getId().equals(child.getPerformanceCycleId())
						|| child.getBscPerspective() == null
						|| !perspective.getId().equals(child.getBscPerspective().getId())
						|| !expectedChildLevel(level).equalsIgnoreCase(child.getObjectiveLevel())) {
					throw new IllegalArgumentException(
							"Changing this objective would break the cycle, perspective, or level alignment of a child objective.");
				}
			}
		}
		objective.setBscPerspective(perspective);
		objective.setPerformanceCycleId(cycle.getId());
		objective.setObjectiveLevel(level);
		objective.setParentObjectiveId(dto.getParentObjectiveId());
		objective.setTargetYear(cycle.getPerformanceYear());
	}

	private String expectedChildLevel(String level) {
		return switch (level) {
			case "ORGANIZATIONAL" -> "VERTICAL";
			case "VERTICAL" -> "DEPARTMENT";
			case "DEPARTMENT" -> "INDIVIDUAL";
			default -> "";
		};
	}

	@Override
	public void deactivateStrategicObjective(Long id) {
		StrategicObjective objective = strategicObjectiveRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Strategic objective not found with ID: " + id));
		if (strategicObjectiveRepository.existsByParentObjectiveId(id)
				|| okrRepository.existsByStrategicObjectiveId(id)
				|| goalRepository.existsByStrategicObjectiveId(id)) {
			throw new IllegalStateException(
					"This objective is referenced by child objectives, OKRs, or employee goals and cannot be deactivated.");
		}
		objective.setActive(false);
		strategicObjectiveRepository.save(objective);
		log.info("Strategic objective deactivated successfully. ID: {}", id);
	}

	@Override
	public void activateStrategicObjective(Long id) {
		StrategicObjective objective = strategicObjectiveRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Strategic objective not found with ID: " + id));
		objective.setActive(true);
		strategicObjectiveRepository.save(objective);
		log.info("Strategic objective activated successfully. ID: {}", id);
	}
}

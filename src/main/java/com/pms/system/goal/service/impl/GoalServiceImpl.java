package com.pms.system.goal.service.impl;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pms.system.goal.service.GoalService;
import com.pms.system.pms.dto.GoalDTO;
import com.pms.system.pms.entity.Goal;
import com.pms.system.pms.entity.GoalSheet;
import com.pms.system.pms.entity.StrategicObjective;
import com.pms.system.pms.entity.Okr;
import com.pms.system.pms.entity.BscPerspective;
import com.pms.system.pms.mapper.GoalMapper;
import com.pms.system.pms.repository.GoalRepository;
import com.pms.system.pms.repository.GoalSheetRepository;
import com.pms.system.pms.repository.StrategicObjectiveRepository;
import com.pms.system.pms.repository.OkrRepository;
import com.pms.system.pms.repository.BscPerspectiveRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class GoalServiceImpl implements GoalService {

	private final GoalRepository goalRepository;

	private final GoalSheetRepository goalSheetRepository;
	private final StrategicObjectiveRepository strategicObjectiveRepository;
	private final OkrRepository okrRepository;
	private final BscPerspectiveRepository bscPerspectiveRepository;

	private final GoalMapper goalMapper;

	private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

	@Override
	public GoalDTO createGoal(GoalDTO dto) {

		log.info("Creating goal: {}", dto.getGoalCode());

		if (goalRepository.existsByGoalCode(dto.getGoalCode())) {
			throw new RuntimeException("Goal code already exists: " + dto.getGoalCode());
		}

		Goal goal = goalMapper.toEntity(dto);

		if (dto.getGoalSheetId() != null) {
			GoalSheet goalSheet = goalSheetRepository.findById(dto.getGoalSheetId())
					.orElseThrow(() -> new RuntimeException("Goal sheet not found with ID: " + dto.getGoalSheetId()));
			goal.setGoalSheetId(goalSheet.getId());
		}

		if (dto.getStrategicObjectiveId() != null) {
			StrategicObjective objective = strategicObjectiveRepository.findById(dto.getStrategicObjectiveId())
					.orElseThrow(() -> new RuntimeException("Strategic objective not found with ID: " + dto.getStrategicObjectiveId()));
			goal.setStrategicObjectiveId(objective.getId());
		}

		if (dto.getOkrId() != null) {
			Okr okr = okrRepository.findById(dto.getOkrId())
					.orElseThrow(() -> new RuntimeException("OKR not found with ID: " + dto.getOkrId()));
			goal.setOkrId(okr.getId());
		}

		if (dto.getBscPerspectiveId() != null) {
			BscPerspective perspective = bscPerspectiveRepository.findById(dto.getBscPerspectiveId())
					.orElseThrow(() -> new RuntimeException("BSC perspective not found with ID: " + dto.getBscPerspectiveId()));
			goal.setBscPerspectiveId(perspective.getId());
		}

		if (goal.getProgressPercentage() == null) {
			goal.setProgressPercentage(0.0);
		}

		Goal savedGoal = goalRepository.save(goal);

		log.info("Goal created successfully. ID: {}", savedGoal.getId());

		GoalDTO resultDto = goalMapper.toDTO(savedGoal);
		if (savedGoal.getGoalSheetId() != null) {
			goalSheetRepository.findById(savedGoal.getGoalSheetId()).ifPresent(sheet -> {
				resultDto.setGoalSheetTitle(sheet.getSheetTitle());
			});
		}
		if (savedGoal.getStrategicObjectiveId() != null) {
			strategicObjectiveRepository.findById(savedGoal.getStrategicObjectiveId()).ifPresent(objective -> {
				resultDto.setStrategicObjectiveName(objective.getObjectiveName());
			});
		}
		if (savedGoal.getOkrId() != null) {
			okrRepository.findById(savedGoal.getOkrId()).ifPresent(okr -> {
				resultDto.setOkrName(okr.getObjective());
			});
		}
		if (savedGoal.getBscPerspectiveId() != null) {
			bscPerspectiveRepository.findById(savedGoal.getBscPerspectiveId()).ifPresent(perspective -> {
				resultDto.setBscPerspectiveName(perspective.getPerspectiveName());
			});
		}
		return resultDto;
	}

	@Override
	@Transactional(readOnly = true)
	public List<GoalDTO> getAllGoals() {
		return goalRepository.findAll().stream().map(goal -> {
			GoalDTO dto = goalMapper.toDTO(goal);
			populateDisplayNames(goal, dto);
			return dto;
		}).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<GoalDTO> getActiveGoals() {
		return goalRepository.findByActiveTrueOrderByGoalTitleAsc().stream().map(goal -> {
			GoalDTO dto = goalMapper.toDTO(goal);
			populateDisplayNames(goal, dto);
			return dto;
		}).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public GoalDTO getGoalById(Long id) {
		Goal goal = goalRepository.findById(id).orElseThrow(() -> new RuntimeException("Goal not found with ID: " + id));
		GoalDTO dto = goalMapper.toDTO(goal);
		populateDisplayNames(goal, dto);
		return dto;
	}

	@Override
	@Transactional(readOnly = true)
	public GoalDTO getGoalByCode(String goalCode) {
		Goal goal = goalRepository.findByGoalCode(goalCode)
				.orElseThrow(() -> new RuntimeException("Goal not found with code: " + goalCode));
		GoalDTO dto = goalMapper.toDTO(goal);
		populateDisplayNames(goal, dto);
		return dto;
	}

	@Override
	@Transactional(readOnly = true)
	public List<GoalDTO> getByGoalSheetId(Long goalSheetId) {
		return goalRepository.findByGoalSheetIdOrderByGoalTitleAsc(goalSheetId).stream().map(goal -> {
			GoalDTO dto = goalMapper.toDTO(goal);
			populateDisplayNames(goal, dto);
			return dto;
		}).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<GoalDTO> getByStrategicObjectiveId(Long strategicObjectiveId) {
		return goalRepository.findByStrategicObjectiveIdOrderByGoalTitleAsc(strategicObjectiveId).stream()
				.map(goal -> {
					GoalDTO dto = goalMapper.toDTO(goal);
					populateDisplayNames(goal, dto);
					return dto;
				}).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<GoalDTO> getByOkrId(Long okrId) {
		return goalRepository.findByOkrIdOrderByGoalTitleAsc(okrId).stream().map(goal -> {
			GoalDTO dto = goalMapper.toDTO(goal);
			populateDisplayNames(goal, dto);
			return dto;
		}).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<GoalDTO> getByBscPerspectiveId(Long bscPerspectiveId) {
		return goalRepository.findByBscPerspectiveIdOrderByGoalTitleAsc(bscPerspectiveId).stream()
				.map(goal -> {
					GoalDTO dto = goalMapper.toDTO(goal);
					populateDisplayNames(goal, dto);
					return dto;
				}).toList();
	}

	private void populateDisplayNames(Goal goal, GoalDTO dto) {
		if (goal.getGoalSheetId() != null) {
			goalSheetRepository.findById(goal.getGoalSheetId()).ifPresent(sheet -> {
				dto.setGoalSheetTitle(sheet.getSheetTitle());
			});
		}
		if (goal.getStrategicObjectiveId() != null) {
			strategicObjectiveRepository.findById(goal.getStrategicObjectiveId()).ifPresent(objective -> {
				dto.setStrategicObjectiveName(objective.getObjectiveName());
			});
		}
		if (goal.getOkrId() != null) {
			okrRepository.findById(goal.getOkrId()).ifPresent(okr -> {
				dto.setOkrName(okr.getObjective());
			});
		}
		if (goal.getBscPerspectiveId() != null) {
			bscPerspectiveRepository.findById(goal.getBscPerspectiveId()).ifPresent(perspective -> {
				dto.setBscPerspectiveName(perspective.getPerspectiveName());
			});
		}
	}

	@Override
	public GoalDTO updateGoal(Long id, GoalDTO dto) {
		log.info("Updating goal ID: {}", id);

		Goal goal = goalRepository.findById(id).orElseThrow(() -> new RuntimeException("Goal not found with ID: " + id));

		if (dto.getGoalCode() != null && !dto.getGoalCode().equalsIgnoreCase(goal.getGoalCode())) {
			if (goalRepository.existsByGoalCode(dto.getGoalCode())) {
				throw new RuntimeException("Goal code already exists: " + dto.getGoalCode());
			}
		}

		if (dto.getGoalSheetId() != null) {
			GoalSheet goalSheet = goalSheetRepository.findById(dto.getGoalSheetId())
					.orElseThrow(() -> new RuntimeException("Goal sheet not found with ID: " + dto.getGoalSheetId()));
			goal.setGoalSheetId(goalSheet.getId());
		}

		if (dto.getStrategicObjectiveId() != null) {
			StrategicObjective objective = strategicObjectiveRepository.findById(dto.getStrategicObjectiveId())
					.orElseThrow(() -> new RuntimeException("Strategic objective not found with ID: " + dto.getStrategicObjectiveId()));
			goal.setStrategicObjectiveId(objective.getId());
		}

		if (dto.getOkrId() != null) {
			Okr okr = okrRepository.findById(dto.getOkrId())
					.orElseThrow(() -> new RuntimeException("OKR not found with ID: " + dto.getOkrId()));
			goal.setOkrId(okr.getId());
		}

		if (dto.getBscPerspectiveId() != null) {
			BscPerspective perspective = bscPerspectiveRepository.findById(dto.getBscPerspectiveId())
					.orElseThrow(() -> new RuntimeException("BSC perspective not found with ID: " + dto.getBscPerspectiveId()));
			goal.setBscPerspectiveId(perspective.getId());
		}

		if (dto.getDeadline() != null) {
			goal.setDeadline(LocalDateTime.parse(dto.getDeadline(), DATE_FORMATTER));
		}

		goalMapper.updateEntity(dto, goal);

		Goal updatedGoal = goalRepository.save(goal);

		log.info("Goal updated successfully. ID: {}", updatedGoal.getId());

		GoalDTO resultDto = goalMapper.toDTO(updatedGoal);
		populateDisplayNames(updatedGoal, resultDto);
		return resultDto;
	}

	@Override
	public void updateProgress(Long id, Double progressPercentage) {
		log.info("Updating goal progress ID: {} to {}%", id, progressPercentage);

		Goal goal = goalRepository.findById(id).orElseThrow(() -> new RuntimeException("Goal not found with ID: " + id));

		if (progressPercentage < 0 || progressPercentage > 100) {
			throw new RuntimeException("Progress percentage must be between 0 and 100");
		}

		goal.setProgressPercentage(progressPercentage);
		goalRepository.save(goal);

		log.info("Goal progress updated successfully. ID: {}", id);
	}

	@Override
	public void deactivateGoal(Long id) {
		Goal goal = goalRepository.findById(id).orElseThrow(() -> new RuntimeException("Goal not found with ID: " + id));
		goal.setActive(false);
		goalRepository.save(goal);
		log.info("Goal deactivated successfully. ID: {}", id);
	}

	@Override
	public void activateGoal(Long id) {
		Goal goal = goalRepository.findById(id).orElseThrow(() -> new RuntimeException("Goal not found with ID: " + id));
		goal.setActive(true);
		goalRepository.save(goal);
		log.info("Goal activated successfully. ID: {}", id);
	}
}

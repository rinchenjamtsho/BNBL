package com.pms.system.strategicobjective.service.impl;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pms.system.pms.dto.StrategicObjectiveDTO;
import com.pms.system.pms.entity.BscPerspective;
import com.pms.system.pms.entity.StrategicObjective;
import com.pms.system.pms.mapper.StrategicObjectiveMapper;
import com.pms.system.pms.repository.BscPerspectiveRepository;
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

	private final BscPerspectiveRepository bscPerspectiveRepository;

	private final StrategicObjectiveMapper strategicObjectiveMapper;

	@Override
	public StrategicObjectiveDTO createStrategicObjective(StrategicObjectiveDTO dto) {

		log.info("Creating strategic objective: {}", dto.getObjectiveCode());

		if (strategicObjectiveRepository.existsByObjectiveCode(dto.getObjectiveCode())) {
			throw new RuntimeException("Strategic objective code already exists: " + dto.getObjectiveCode());
		}

		StrategicObjective objective = strategicObjectiveMapper.toEntity(dto);

		if (dto.getBscPerspectiveId() != null) {
			BscPerspective perspective = bscPerspectiveRepository.findById(dto.getBscPerspectiveId())
					.orElseThrow(() -> new RuntimeException("BSC perspective not found with ID: " + dto.getBscPerspectiveId()));
			objective.setBscPerspective(perspective);
		}

		if (objective.getActive() == null) {
			objective.setActive(true);
		}

		StrategicObjective savedObjective = strategicObjectiveRepository.save(objective);

		log.info("Strategic objective created successfully. ID: {}", savedObjective.getId());

		StrategicObjectiveDTO resultDto = strategicObjectiveMapper.toDTO(savedObjective);
		if (savedObjective.getBscPerspective() != null) {
			resultDto.setBscPerspectiveName(savedObjective.getBscPerspective().getPerspectiveName());
		}
		return resultDto;
	}

	@Override
	@Transactional(readOnly = true)
	public List<StrategicObjectiveDTO> getAllStrategicObjectives() {
		return strategicObjectiveRepository.findAll().stream().map(objective -> {
			StrategicObjectiveDTO dto = strategicObjectiveMapper.toDTO(objective);
			if (objective.getBscPerspective() != null) {
				dto.setBscPerspectiveName(objective.getBscPerspective().getPerspectiveName());
			}
			return dto;
		}).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<StrategicObjectiveDTO> getActiveStrategicObjectives() {
		return strategicObjectiveRepository.findByActiveTrueOrderByObjectiveNameAsc().stream()
				.map(objective -> {
					StrategicObjectiveDTO dto = strategicObjectiveMapper.toDTO(objective);
					if (objective.getBscPerspective() != null) {
						dto.setBscPerspectiveName(objective.getBscPerspective().getPerspectiveName());
					}
					return dto;
				}).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public StrategicObjectiveDTO getStrategicObjectiveById(Long id) {
		StrategicObjective objective = strategicObjectiveRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Strategic objective not found with ID: " + id));
		StrategicObjectiveDTO dto = strategicObjectiveMapper.toDTO(objective);
		if (objective.getBscPerspective() != null) {
			dto.setBscPerspectiveName(objective.getBscPerspective().getPerspectiveName());
		}
		return dto;
	}

	@Override
	@Transactional(readOnly = true)
	public StrategicObjectiveDTO getStrategicObjectiveByCode(String objectiveCode) {
		StrategicObjective objective = strategicObjectiveRepository.findByObjectiveCode(objectiveCode)
				.orElseThrow(() -> new RuntimeException("Strategic objective not found with code: " + objectiveCode));
		StrategicObjectiveDTO dto = strategicObjectiveMapper.toDTO(objective);
		if (objective.getBscPerspective() != null) {
			dto.setBscPerspectiveName(objective.getBscPerspective().getPerspectiveName());
		}
		return dto;
	}

	@Override
	@Transactional(readOnly = true)
	public List<StrategicObjectiveDTO> getByBscPerspectiveId(Long bscPerspectiveId) {
		return strategicObjectiveRepository.findByBscPerspectiveIdOrderByObjectiveNameAsc(bscPerspectiveId).stream()
				.map(objective -> {
					StrategicObjectiveDTO dto = strategicObjectiveMapper.toDTO(objective);
					if (objective.getBscPerspective() != null) {
						dto.setBscPerspectiveName(objective.getBscPerspective().getPerspectiveName());
					}
					return dto;
				}).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<StrategicObjectiveDTO> getByParentObjectiveId(Long parentObjectiveId) {
		return strategicObjectiveRepository.findByParentObjectiveIdOrderByObjectiveNameAsc(parentObjectiveId).stream()
				.map(objective -> {
					StrategicObjectiveDTO dto = strategicObjectiveMapper.toDTO(objective);
					if (objective.getBscPerspective() != null) {
						dto.setBscPerspectiveName(objective.getBscPerspective().getPerspectiveName());
					}
					return dto;
				}).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<StrategicObjectiveDTO> getByObjectiveLevelAndYear(String objectiveLevel, Integer targetYear) {
		return strategicObjectiveRepository
				.findByObjectiveLevelAndTargetYearOrderByObjectiveNameAsc(objectiveLevel, targetYear).stream()
				.map(objective -> {
					StrategicObjectiveDTO dto = strategicObjectiveMapper.toDTO(objective);
					if (objective.getBscPerspective() != null) {
						dto.setBscPerspectiveName(objective.getBscPerspective().getPerspectiveName());
					}
					return dto;
				}).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<StrategicObjectiveDTO> getRootObjectives() {
		return strategicObjectiveRepository.findRootObjectives().stream()
				.map(objective -> {
					StrategicObjectiveDTO dto = strategicObjectiveMapper.toDTO(objective);
					if (objective.getBscPerspective() != null) {
						dto.setBscPerspectiveName(objective.getBscPerspective().getPerspectiveName());
					}
					return dto;
				}).toList();
	}

	@Override
	public StrategicObjectiveDTO updateStrategicObjective(Long id, StrategicObjectiveDTO dto) {
		log.info("Updating strategic objective ID: {}", id);

		StrategicObjective objective = strategicObjectiveRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Strategic objective not found with ID: " + id));

		if (dto.getObjectiveCode() != null
				&& !dto.getObjectiveCode().equalsIgnoreCase(objective.getObjectiveCode())) {
			if (strategicObjectiveRepository.existsByObjectiveCode(dto.getObjectiveCode())) {
				throw new RuntimeException("Strategic objective code already exists: " + dto.getObjectiveCode());
			}
		}

		if (dto.getBscPerspectiveId() != null) {
			BscPerspective perspective = bscPerspectiveRepository.findById(dto.getBscPerspectiveId())
					.orElseThrow(() -> new RuntimeException("BSC perspective not found with ID: " + dto.getBscPerspectiveId()));
			objective.setBscPerspective(perspective);
		}

		strategicObjectiveMapper.updateEntity(dto, objective);

		StrategicObjective updatedObjective = strategicObjectiveRepository.save(objective);

		log.info("Strategic objective updated successfully. ID: {}", updatedObjective.getId());

		StrategicObjectiveDTO resultDto = strategicObjectiveMapper.toDTO(updatedObjective);
		if (updatedObjective.getBscPerspective() != null) {
			resultDto.setBscPerspectiveName(updatedObjective.getBscPerspective().getPerspectiveName());
		}
		return resultDto;
	}

	@Override
	public void deactivateStrategicObjective(Long id) {
		StrategicObjective objective = strategicObjectiveRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Strategic objective not found with ID: " + id));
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

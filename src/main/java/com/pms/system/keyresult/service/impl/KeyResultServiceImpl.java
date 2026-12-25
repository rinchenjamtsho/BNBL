package com.pms.system.keyresult.service.impl;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pms.system.keyresult.service.KeyResultService;
import com.pms.system.pms.dto.KeyResultDTO;
import com.pms.system.pms.entity.Goal;
import com.pms.system.pms.entity.KeyResult;
import com.pms.system.pms.mapper.KeyResultMapper;
import com.pms.system.pms.repository.GoalRepository;
import com.pms.system.pms.repository.KeyResultRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class KeyResultServiceImpl implements KeyResultService {

	private final KeyResultRepository keyResultRepository;

	private final GoalRepository goalRepository;

	private final KeyResultMapper keyResultMapper;

	private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");

	@Override
	public KeyResultDTO createKeyResult(KeyResultDTO dto) {

		log.info("Creating measure: {}", dto.getKeyResultCode());

		if (keyResultRepository.existsByKeyResultCode(dto.getKeyResultCode())) {
			throw new RuntimeException("Key result code already exists: " + dto.getKeyResultCode());
		}

		KeyResult keyResult = keyResultMapper.toEntity(dto);

		if (dto.getGoalId() != null) {
			Goal goal = goalRepository.findById(dto.getGoalId())
					.orElseThrow(() -> new RuntimeException("Goal not found with ID: " + dto.getGoalId()));
			keyResult.setGoalId(goal.getId());
		}

		if (keyResult.getProgressPercentage() == null) {
			keyResult.setProgressPercentage(0.0);
		}

		if (keyResult.getAchieved() == null) {
			keyResult.setAchieved(false);
		}

		KeyResult savedKeyResult = keyResultRepository.save(keyResult);

		log.info("Key result created successfully. ID: {}", savedKeyResult.getId());

		KeyResultDTO resultDto = keyResultMapper.toDTO(savedKeyResult);
		if (savedKeyResult.getGoalId() != null) {
			goalRepository.findById(savedKeyResult.getGoalId()).ifPresent(goal -> {
				resultDto.setGoalTitle(goal.getGoalTitle());
			});
		}
		return resultDto;
	}

	@Override
	@Transactional(readOnly = true)
	public List<KeyResultDTO> getAllKeyResults() {
		return keyResultRepository.findAll().stream().map(keyResult -> {
			KeyResultDTO dto = keyResultMapper.toDTO(keyResult);
			if (keyResult.getGoalId() != null) {
				goalRepository.findById(keyResult.getGoalId()).ifPresent(goal -> {
					dto.setGoalTitle(goal.getGoalTitle());
				});
			}
			return dto;
		}).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public KeyResultDTO getKeyResultById(Long id) {
		KeyResult keyResult = keyResultRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Key result not found with ID: " + id));
		KeyResultDTO dto = keyResultMapper.toDTO(keyResult);
		if (keyResult.getGoalId() != null) {
			goalRepository.findById(keyResult.getGoalId()).ifPresent(goal -> {
				dto.setGoalTitle(goal.getGoalTitle());
			});
		}
		return dto;
	}

	@Override
	@Transactional(readOnly = true)
	public KeyResultDTO getKeyResultByCode(String keyResultCode) {
		KeyResult keyResult = keyResultRepository.findByKeyResultCode(keyResultCode)
				.orElseThrow(() -> new RuntimeException("Key result not found with code: " + keyResultCode));
		KeyResultDTO dto = keyResultMapper.toDTO(keyResult);
		if (keyResult.getGoalId() != null) {
			goalRepository.findById(keyResult.getGoalId()).ifPresent(goal -> {
				dto.setGoalTitle(goal.getGoalTitle());
			});
		}
		return dto;
	}

	@Override
	@Transactional(readOnly = true)
	public List<KeyResultDTO> getByGoalId(Long goalId) {
		return keyResultRepository.findByGoalIdOrderByKeyResultTitleAsc(goalId).stream().map(keyResult -> {
			KeyResultDTO dto = keyResultMapper.toDTO(keyResult);
			if (keyResult.getGoalId() != null) {
				goalRepository.findById(keyResult.getGoalId()).ifPresent(goal -> {
					dto.setGoalTitle(goal.getGoalTitle());
				});
			}
			return dto;
		}).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<KeyResultDTO> getAchievedKeyResults() {
		return keyResultRepository.findByAchievedTrueOrderByAchievedAtDesc().stream().map(keyResult -> {
			KeyResultDTO dto = keyResultMapper.toDTO(keyResult);
			if (keyResult.getGoalId() != null) {
				goalRepository.findById(keyResult.getGoalId()).ifPresent(goal -> {
					dto.setGoalTitle(goal.getGoalTitle());
				});
			}
			return dto;
		}).toList();
	}

	@Override
	public KeyResultDTO updateKeyResult(Long id, KeyResultDTO dto) {
		log.info("Updating measure ID: {}", id);

		KeyResult keyResult = keyResultRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Key result not found with ID: " + id));

		if (dto.getKeyResultCode() != null && !dto.getKeyResultCode().equalsIgnoreCase(keyResult.getKeyResultCode())) {
			if (keyResultRepository.existsByKeyResultCode(dto.getKeyResultCode())) {
				throw new RuntimeException("Key result code already exists: " + dto.getKeyResultCode());
			}
		}

		if (dto.getGoalId() != null) {
			Goal goal = goalRepository.findById(dto.getGoalId())
					.orElseThrow(() -> new RuntimeException("Goal not found with ID: " + dto.getGoalId()));
			keyResult.setGoalId(goal.getId());
		}

		if (dto.getDeadline() != null) {
			keyResult.setDeadline(dto.getDeadline().isBlank() ? null
					: LocalDateTime.parse(dto.getDeadline(), DATE_FORMATTER));
		}

		keyResultMapper.updateEntity(dto, keyResult);

		KeyResult updatedKeyResult = keyResultRepository.save(keyResult);

		log.info("Key result updated successfully. ID: {}", updatedKeyResult.getId());

		KeyResultDTO resultDto = keyResultMapper.toDTO(updatedKeyResult);
		if (updatedKeyResult.getGoalId() != null) {
			goalRepository.findById(updatedKeyResult.getGoalId()).ifPresent(goal -> {
				resultDto.setGoalTitle(goal.getGoalTitle());
			});
		}
		return resultDto;
	}

	@Override
	public void updateCurrentValue(Long id, Double currentValue) {
		log.info("Updating measure current value ID: {}", id);

		KeyResult keyResult = keyResultRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Key result not found with ID: " + id));

		keyResult.setCurrentValue(currentValue);

		// Calculate progress percentage
		if (keyResult.getTargetValue() != null && keyResult.getTargetValue() > 0) {
			double progress = (currentValue / keyResult.getTargetValue()) * 100;
			keyResult.setProgressPercentage(Math.min(progress, 100.0));
		}

		keyResultRepository.save(keyResult);

		log.info("Key result current value updated successfully. ID: {}", id);
	}

	@Override
	public void markAsAchieved(Long id) {
		log.info("Marking measure as achieved ID: {}", id);

		KeyResult keyResult = keyResultRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Key result not found with ID: " + id));

		keyResult.setAchieved(true);
		keyResult.setAchievedAt(LocalDateTime.now(com.pms.system.util.DateUtil.APPLICATION_ZONE));
		keyResult.setProgressPercentage(100.0);
		keyResultRepository.save(keyResult);

		log.info("Key result marked as achieved successfully. ID: {}", id);
	}

	@Override
	public void deleteKeyResult(Long id) {
		log.info("Deleting measure ID: {}", id);

		KeyResult keyResult = keyResultRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Key result not found with ID: " + id));

		keyResultRepository.delete(keyResult);

		log.info("Key result deleted successfully. ID: {}", id);
	}
}

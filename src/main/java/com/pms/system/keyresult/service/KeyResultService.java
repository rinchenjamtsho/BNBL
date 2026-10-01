package com.pms.system.keyresult.service;

import java.util.List;

import com.pms.system.pms.dto.KeyResultDTO;

public interface KeyResultService {

	KeyResultDTO createKeyResult(KeyResultDTO dto);

	List<KeyResultDTO> getAllKeyResults();

	KeyResultDTO getKeyResultById(Long id);

	KeyResultDTO getKeyResultByCode(String keyResultCode);

	List<KeyResultDTO> getByGoalId(Long goalId);

	List<KeyResultDTO> getAchievedKeyResults();

	KeyResultDTO updateKeyResult(Long id, KeyResultDTO dto);

	void updateCurrentValue(Long id, Double currentValue);

	void markAsAchieved(Long id);

	void deleteKeyResult(Long id);
}

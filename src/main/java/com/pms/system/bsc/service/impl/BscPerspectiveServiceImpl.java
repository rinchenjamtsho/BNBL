package com.pms.system.bsc.service.impl;

import java.util.List;

import jakarta.persistence.EntityNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pms.system.bsc.service.BscPerspectiveService;
import com.pms.system.pms.dto.BscPerspectiveDTO;
import com.pms.system.pms.entity.BscPerspective;
import com.pms.system.pms.mapper.BscPerspectiveMapper;
import com.pms.system.pms.repository.BscPerspectiveRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class BscPerspectiveServiceImpl implements BscPerspectiveService {

	private static final String PERSPECTIVE_NOT_FOUND_WITH_ID = "BSC perspective not found with ID: ";

	private final BscPerspectiveRepository bscPerspectiveRepository;

	private final BscPerspectiveMapper bscPerspectiveMapper;

	@Override
	public BscPerspectiveDTO createBscPerspective(BscPerspectiveDTO dto) {

		log.info("Creating BSC perspective: {}", dto.getPerspectiveCode());

		if (bscPerspectiveRepository.existsByPerspectiveCode(dto.getPerspectiveCode())) {
			throw new IllegalStateException("BSC perspective code already exists: " + dto.getPerspectiveCode());
		}

		BscPerspective perspective = bscPerspectiveMapper.toEntity(dto);

		if (perspective.getActive() == null) {
			perspective.setActive(true);
		}

		BscPerspective savedPerspective = bscPerspectiveRepository.save(perspective);

		log.info("BSC perspective created successfully. ID: {}", savedPerspective.getId());

		return bscPerspectiveMapper.toDTO(savedPerspective);
	}

	@Override
	@Transactional(readOnly = true)
	public List<BscPerspectiveDTO> getAllBscPerspectives() {
		return bscPerspectiveRepository.findAll().stream().map(bscPerspectiveMapper::toDTO).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<BscPerspectiveDTO> getActiveBscPerspectives() {
		return bscPerspectiveRepository.findByActiveTrueOrderByDisplayOrderAsc().stream()
				.map(bscPerspectiveMapper::toDTO).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public BscPerspectiveDTO getBscPerspectiveById(Long id) {
		BscPerspective perspective = bscPerspectiveRepository.findById(id)
				.orElseThrow(() -> new EntityNotFoundException(PERSPECTIVE_NOT_FOUND_WITH_ID + id));
		return bscPerspectiveMapper.toDTO(perspective);
	}

	@Override
	@Transactional(readOnly = true)
	public BscPerspectiveDTO getBscPerspectiveByCode(String perspectiveCode) {
		BscPerspective perspective = bscPerspectiveRepository.findByPerspectiveCode(perspectiveCode)
				.orElseThrow(() -> new EntityNotFoundException("BSC perspective not found with code: " + perspectiveCode));
		return bscPerspectiveMapper.toDTO(perspective);
	}

	@Override
	public BscPerspectiveDTO updateBscPerspective(Long id, BscPerspectiveDTO dto) {
		log.info("Updating BSC perspective ID: {}", id);

		BscPerspective perspective = bscPerspectiveRepository.findById(id)
				.orElseThrow(() -> new EntityNotFoundException(PERSPECTIVE_NOT_FOUND_WITH_ID + id));

		if (dto.getPerspectiveCode() != null
				&& !dto.getPerspectiveCode().equalsIgnoreCase(perspective.getPerspectiveCode())
				&& bscPerspectiveRepository.existsByPerspectiveCode(dto.getPerspectiveCode())) {
			throw new IllegalStateException("BSC perspective code already exists: " + dto.getPerspectiveCode());
		}

		bscPerspectiveMapper.updateEntity(dto, perspective);

		BscPerspective updatedPerspective = bscPerspectiveRepository.save(perspective);

		log.info("BSC perspective updated successfully. ID: {}", updatedPerspective.getId());

		return bscPerspectiveMapper.toDTO(updatedPerspective);
	}

	@Override
	public void deactivateBscPerspective(Long id) {
		BscPerspective perspective = bscPerspectiveRepository.findById(id)
				.orElseThrow(() -> new EntityNotFoundException(PERSPECTIVE_NOT_FOUND_WITH_ID + id));
		perspective.setActive(false);
		bscPerspectiveRepository.save(perspective);
		log.info("BSC perspective deactivated successfully. ID: {}", id);
	}

	@Override
	public void activateBscPerspective(Long id) {
		BscPerspective perspective = bscPerspectiveRepository.findById(id)
				.orElseThrow(() -> new EntityNotFoundException(PERSPECTIVE_NOT_FOUND_WITH_ID + id));
		perspective.setActive(true);
		bscPerspectiveRepository.save(perspective);
		log.info("BSC perspective activated successfully. ID: {}", id);
	}
}

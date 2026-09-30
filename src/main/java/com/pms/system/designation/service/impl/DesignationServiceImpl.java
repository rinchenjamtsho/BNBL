package com.pms.system.designation.service.impl;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pms.system.designation.repository.DesignationRepository;
import com.pms.system.designation.service.DesignationService;
import com.pms.system.pms.dto.DesignationDTO;
import com.pms.system.pms.entity.Designation;
import com.pms.system.pms.mapper.DesignationMapper;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;

@Setter
@Getter
@RequiredArgsConstructor
@Slf4j
@Service
public class DesignationServiceImpl implements DesignationService {

	// call the repository
	private final DesignationRepository designationRepository;

	private final DesignationMapper designationMapper;

	@Override
	public List<DesignationDTO> getAllDesignation() {

		log.info("Get all the designation");

		return designationRepository.findAll().stream().map(designationMapper::toDto).toList();
	}

	// =====================================================
	// GET DESIGNATION BY ID
	// =====================================================

	@Override
	@Transactional(readOnly = true)
	public DesignationDTO getDesignationById(Long id) {

		log.info("Getting designation by id: {}", id);

		Designation designation = designationRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Designation not found with id: " + id));

		return designationMapper.toDto(designation);
	}

	// =====================================================
	// CREATE DESIGNATION
	// =====================================================

	@Override
	public DesignationDTO createDesignation(DesignationDTO dto) {

		log.info("Creating designation: {}", dto.getDesignationCode());

		// Check duplicate designation code
		if (designationRepository.existsByDesignationCode(dto.getDesignationCode())) {

			throw new RuntimeException("Designation code already exists: " + dto.getDesignationCode());
		}

		// Check duplicate designation name
		if (designationRepository.existsByDesignationName(dto.getDesignationName())) {

			throw new RuntimeException("Designation name already exists: " + dto.getDesignationName());
		}

		Designation designation = designationMapper.toEntity(dto);

		// Default status
		if (designation.getActive() == null) {
			designation.setActive(true);
		}

		Designation savedDesignation = designationRepository.save(designation);

		log.info("Designation created successfully with id: {}", savedDesignation.getId());

		return designationMapper.toDto(savedDesignation);
	}

	// =====================================================
	// UPDATE DESIGNATION
	// =====================================================

	@Override
	public DesignationDTO updateDesignation(Long id, DesignationDTO dto) {

		log.info("Updating designation id: {}", id);

		Designation designation = designationRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Designation not found with id: " + id));

		// Check duplicate designation code
		if (designationRepository.existsByDesignationCodeAndIdNot(dto.getDesignationCode(), id)) {

			throw new RuntimeException("Designation code already exists: " + dto.getDesignationCode());
		}

		// Check duplicate designation name
		if (designationRepository.existsByDesignationNameAndIdNot(dto.getDesignationName(), id)) {

			throw new RuntimeException("Designation name already exists: " + dto.getDesignationName());
		}

		// Update fields using MapStruct
		designationMapper.updateEntityFromDto(dto, designation);

		Designation updatedDesignation = designationRepository.save(designation);

		log.info("Designation updated successfully: {}", updatedDesignation.getId());

		return designationMapper.toDto(updatedDesignation);
	}

}

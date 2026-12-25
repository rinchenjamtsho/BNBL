package com.pms.system.appraisal.service.impl;

import java.util.List;

import jakarta.persistence.EntityNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pms.system.appraisal.service.AppraisalTemplateService;
import com.pms.system.pms.dto.AppraisalTemplateDTO;
import com.pms.system.pms.entity.AppraisalTemplate;
import com.pms.system.pms.entity.EmployeeGroup;
import com.pms.system.pms.mapper.AppraisalTemplateMapper;
import com.pms.system.pms.repository.AppraisalTemplateRepository;
import com.pms.system.master.repository.EmployeeGroupRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class AppraisalTemplateServiceImpl implements AppraisalTemplateService {

	private static final String TEMPLATE_NOT_FOUND_WITH_ID = "Appraisal template not found with ID: ";

	private final AppraisalTemplateRepository appraisalTemplateRepository;

	private final EmployeeGroupRepository employeeGroupRepository;

	private final AppraisalTemplateMapper appraisalTemplateMapper;

	@Override
	public AppraisalTemplateDTO createAppraisalTemplate(AppraisalTemplateDTO dto) {

		log.info("Creating appraisal template: {}", dto.getTemplateCode());

		if (appraisalTemplateRepository.existsByTemplateCode(dto.getTemplateCode())) {
			throw new IllegalStateException("Appraisal template code already exists: " + dto.getTemplateCode());
		}

		AppraisalTemplate template = appraisalTemplateMapper.toEntity(dto);

		if (dto.getEmployeeGroupId() != null) {
			EmployeeGroup employeeGroup = employeeGroupRepository.findById(dto.getEmployeeGroupId())
					.orElseThrow(() -> new EntityNotFoundException(
							"Employee group not found with ID: " + dto.getEmployeeGroupId()));
			template.setEmployeeGroupId(employeeGroup.getId());
		}

		if (template.getActive() == null) {
			template.setActive(true);
		}

		AppraisalTemplate savedTemplate = appraisalTemplateRepository.save(template);

		log.info("Appraisal template created successfully. ID: {}", savedTemplate.getId());

		return appraisalTemplateMapper.toDTO(savedTemplate);
	}

	@Override
	@Transactional(readOnly = true)
	public List<AppraisalTemplateDTO> getAllAppraisalTemplates() {
		return appraisalTemplateRepository.findAll().stream().map(appraisalTemplateMapper::toDTO).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<AppraisalTemplateDTO> getActiveAppraisalTemplates() {
		return appraisalTemplateRepository.findByActiveTrueOrderByTemplateNameAsc().stream()
				.map(appraisalTemplateMapper::toDTO).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public AppraisalTemplateDTO getAppraisalTemplateById(Long id) {
		AppraisalTemplate template = appraisalTemplateRepository.findById(id)
				.orElseThrow(() -> new EntityNotFoundException(TEMPLATE_NOT_FOUND_WITH_ID + id));
		return appraisalTemplateMapper.toDTO(template);
	}

	@Override
	@Transactional(readOnly = true)
	public AppraisalTemplateDTO getAppraisalTemplateByCode(String templateCode) {
		AppraisalTemplate template = appraisalTemplateRepository.findByTemplateCode(templateCode)
				.orElseThrow(() -> new EntityNotFoundException("Appraisal template not found with code: " + templateCode));
		return appraisalTemplateMapper.toDTO(template);
	}

	@Override
	@Transactional(readOnly = true)
	public List<AppraisalTemplateDTO> getByEmployeeGroupId(Long employeeGroupId) {
		return appraisalTemplateRepository.findByEmployeeGroupIdOrderByTemplateNameAsc(employeeGroupId).stream()
				.map(appraisalTemplateMapper::toDTO).toList();
	}

	@Override
	public AppraisalTemplateDTO updateAppraisalTemplate(Long id, AppraisalTemplateDTO dto) {
		log.info("Updating appraisal template ID: {}", id);

		AppraisalTemplate template = appraisalTemplateRepository.findById(id)
				.orElseThrow(() -> new EntityNotFoundException(TEMPLATE_NOT_FOUND_WITH_ID + id));

		if (dto.getTemplateCode() != null && !dto.getTemplateCode().equalsIgnoreCase(template.getTemplateCode())
				&& appraisalTemplateRepository.existsByTemplateCode(dto.getTemplateCode())) {
			throw new IllegalStateException("Appraisal template code already exists: " + dto.getTemplateCode());
		}

		if (dto.getEmployeeGroupId() != null) {
			EmployeeGroup employeeGroup = employeeGroupRepository.findById(dto.getEmployeeGroupId())
					.orElseThrow(() -> new EntityNotFoundException(
							"Employee group not found with ID: " + dto.getEmployeeGroupId()));
			template.setEmployeeGroupId(employeeGroup.getId());
		}

		appraisalTemplateMapper.updateEntity(dto, template);

		AppraisalTemplate updatedTemplate = appraisalTemplateRepository.save(template);

		log.info("Appraisal template updated successfully. ID: {}", updatedTemplate.getId());

		return appraisalTemplateMapper.toDTO(updatedTemplate);
	}

	@Override
	public void deactivateAppraisalTemplate(Long id) {
		AppraisalTemplate template = appraisalTemplateRepository.findById(id)
				.orElseThrow(() -> new EntityNotFoundException(TEMPLATE_NOT_FOUND_WITH_ID + id));
		template.setActive(false);
		appraisalTemplateRepository.save(template);
		log.info("Appraisal template deactivated successfully. ID: {}", id);
	}

	@Override
	public void activateAppraisalTemplate(Long id) {
		AppraisalTemplate template = appraisalTemplateRepository.findById(id)
				.orElseThrow(() -> new EntityNotFoundException(TEMPLATE_NOT_FOUND_WITH_ID + id));
		template.setActive(true);
		appraisalTemplateRepository.save(template);
		log.info("Appraisal template activated successfully. ID: {}", id);
	}
}

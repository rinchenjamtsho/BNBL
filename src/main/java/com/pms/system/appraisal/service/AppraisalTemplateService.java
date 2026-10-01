package com.pms.system.appraisal.service;

import java.util.List;

import com.pms.system.pms.dto.AppraisalTemplateDTO;

public interface AppraisalTemplateService {

	AppraisalTemplateDTO createAppraisalTemplate(AppraisalTemplateDTO dto);

	List<AppraisalTemplateDTO> getAllAppraisalTemplates();

	List<AppraisalTemplateDTO> getActiveAppraisalTemplates();

	AppraisalTemplateDTO getAppraisalTemplateById(Long id);

	AppraisalTemplateDTO getAppraisalTemplateByCode(String templateCode);

	List<AppraisalTemplateDTO> getByEmployeeGroupId(Long employeeGroupId);

	AppraisalTemplateDTO updateAppraisalTemplate(Long id, AppraisalTemplateDTO dto);

	void deactivateAppraisalTemplate(Long id);

	void activateAppraisalTemplate(Long id);
}

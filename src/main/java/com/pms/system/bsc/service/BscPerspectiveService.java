package com.pms.system.bsc.service;

import java.util.List;

import com.pms.system.pms.dto.BscPerspectiveDTO;

public interface BscPerspectiveService {

	BscPerspectiveDTO createBscPerspective(BscPerspectiveDTO dto);

	List<BscPerspectiveDTO> getAllBscPerspectives();

	List<BscPerspectiveDTO> getActiveBscPerspectives();

	BscPerspectiveDTO getBscPerspectiveById(Long id);

	BscPerspectiveDTO getBscPerspectiveByCode(String perspectiveCode);

	BscPerspectiveDTO updateBscPerspective(Long id, BscPerspectiveDTO dto);

	void deactivateBscPerspective(Long id);

	void activateBscPerspective(Long id);
}

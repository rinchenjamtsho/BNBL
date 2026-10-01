package com.pms.system.okr.service.impl;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pms.system.department.repository.DepartmentRepository;
import com.pms.system.okr.service.OkrService;
import com.pms.system.pms.dto.OkrDTO;
import com.pms.system.pms.entity.Department;
import com.pms.system.pms.entity.Okr;
import com.pms.system.pms.entity.StrategicObjective;
import com.pms.system.pms.mapper.OkrMapper;
import com.pms.system.pms.repository.OkrRepository;
import com.pms.system.pms.repository.StrategicObjectiveRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class OkrServiceImpl implements OkrService {

	private final OkrRepository okrRepository;

	private final StrategicObjectiveRepository strategicObjectiveRepository;

	private final DepartmentRepository departmentRepository;

	private final OkrMapper okrMapper;

	private static final DateTimeFormatter DATE_FORMATTER_WITH_SECONDS = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");
	private static final DateTimeFormatter DATE_FORMATTER_WITHOUT_SECONDS = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");

	private LocalDateTime parseDate(String dateString) {
		if (dateString == null || dateString.isEmpty()) {
			return null;
		}
		try {
			return LocalDateTime.parse(dateString, DATE_FORMATTER_WITH_SECONDS);
		} catch (Exception e) {
			try {
				return LocalDateTime.parse(dateString, DATE_FORMATTER_WITHOUT_SECONDS);
			} catch (Exception e2) {
				throw new RuntimeException("Invalid date format: " + dateString + ". Expected yyyy-MM-ddTHH:mm or yyyy-MM-ddTHH:mm:ss");
			}
		}
	}

	@Override
	public OkrDTO createOkr(OkrDTO dto) {

		log.info("Creating OKR: {}", dto.getOkrCode());

		if (okrRepository.existsByOkrCode(dto.getOkrCode())) {
			throw new RuntimeException("OKR code already exists: " + dto.getOkrCode());
		}

		Okr okr = okrMapper.toEntity(dto);

		if (dto.getStrategicObjectiveId() != null) {
			StrategicObjective objective = strategicObjectiveRepository.findById(dto.getStrategicObjectiveId())
					.orElseThrow(() -> new RuntimeException(
							"Strategic objective not found with ID: " + dto.getStrategicObjectiveId()));
			okr.setStrategicObjectiveId(objective.getId());
		}

		if (dto.getDepartmentId() != null) {
			departmentRepository.findById(dto.getDepartmentId()).ifPresentOrElse(
					department -> okr.setDepartmentId(department.getId()),
					() -> log.warn("Department not found with ID: {}, proceeding without department assignment", dto.getDepartmentId())
			);
		}

		if (dto.getStartDate() != null) {
			okr.setStartDate(parseDate(dto.getStartDate()));
		}

		if (dto.getEndDate() != null) {
			okr.setEndDate(parseDate(dto.getEndDate()));
		}

		if (okr.getActive() == null) {
			okr.setActive(true);
		}

		if (okr.getProgressPercentage() == null) {
			okr.setProgressPercentage(0.0);
		}

		Okr savedOkr = okrRepository.save(okr);

		log.info("OKR created successfully. ID: {}", savedOkr.getId());

		OkrDTO resultDto = okrMapper.toDTO(savedOkr);
		if (savedOkr.getStrategicObjectiveId() != null) {
			strategicObjectiveRepository.findById(savedOkr.getStrategicObjectiveId()).ifPresent(objective -> {
				resultDto.setStrategicObjectiveName(objective.getObjectiveName());
			});
		}
		if (savedOkr.getDepartmentId() != null) {
			departmentRepository.findById(savedOkr.getDepartmentId()).ifPresent(department -> {
				resultDto.setDepartmentCode(department.getDepartmentCode());
				resultDto.setDepartmentName(department.getDepartmentName());
			});
		}
		return resultDto;
	}

	@Override
	@Transactional(readOnly = true)
	public List<OkrDTO> getAllOkrs() {
		return okrRepository.findAll().stream().map(okr -> {
			OkrDTO dto = okrMapper.toDTO(okr);
			if (okr.getStrategicObjectiveId() != null) {
				strategicObjectiveRepository.findById(okr.getStrategicObjectiveId()).ifPresent(objective -> {
					dto.setStrategicObjectiveName(objective.getObjectiveName());
				});
			}
			if (okr.getDepartmentId() != null) {
				departmentRepository.findById(okr.getDepartmentId()).ifPresent(department -> {
					dto.setDepartmentCode(department.getDepartmentCode());
					dto.setDepartmentName(department.getDepartmentName());
				});
			}
			return dto;
		}).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<OkrDTO> getActiveOkrs() {
		return okrRepository.findByActiveTrueOrderByObjectiveAsc().stream().map(okr -> {
			OkrDTO dto = okrMapper.toDTO(okr);
			if (okr.getStrategicObjectiveId() != null) {
				strategicObjectiveRepository.findById(okr.getStrategicObjectiveId()).ifPresent(objective -> {
					dto.setStrategicObjectiveName(objective.getObjectiveName());
				});
			}
			if (okr.getDepartmentId() != null) {
				departmentRepository.findById(okr.getDepartmentId()).ifPresent(department -> {
					dto.setDepartmentCode(department.getDepartmentCode());
					dto.setDepartmentName(department.getDepartmentName());
				});
			}
			return dto;
		}).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public OkrDTO getOkrById(Long id) {
		Okr okr = okrRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("OKR not found with ID: " + id));
		OkrDTO dto = okrMapper.toDTO(okr);
		if (okr.getStrategicObjectiveId() != null) {
			strategicObjectiveRepository.findById(okr.getStrategicObjectiveId()).ifPresent(objective -> {
				dto.setStrategicObjectiveName(objective.getObjectiveName());
			});
		}
		if (okr.getDepartmentId() != null) {
			departmentRepository.findById(okr.getDepartmentId()).ifPresent(department -> {
				dto.setDepartmentCode(department.getDepartmentCode());
				dto.setDepartmentName(department.getDepartmentName());
			});
		}
		return dto;
	}

	@Override
	@Transactional(readOnly = true)
	public OkrDTO getOkrByCode(String okrCode) {
		Okr okr = okrRepository.findByOkrCode(okrCode)
				.orElseThrow(() -> new RuntimeException("OKR not found with code: " + okrCode));
		OkrDTO dto = okrMapper.toDTO(okr);
		if (okr.getStrategicObjectiveId() != null) {
			strategicObjectiveRepository.findById(okr.getStrategicObjectiveId()).ifPresent(objective -> {
				dto.setStrategicObjectiveName(objective.getObjectiveName());
			});
		}
		if (okr.getDepartmentId() != null) {
			departmentRepository.findById(okr.getDepartmentId()).ifPresent(department -> {
				dto.setDepartmentCode(department.getDepartmentCode());
				dto.setDepartmentName(department.getDepartmentName());
			});
		}
		return dto;
	}

	@Override
	@Transactional(readOnly = true)
	public List<OkrDTO> getByStrategicObjectiveId(Long strategicObjectiveId) {
		return okrRepository.findByStrategicObjectiveIdOrderByObjectiveAsc(strategicObjectiveId).stream()
				.map(okr -> {
					OkrDTO dto = okrMapper.toDTO(okr);
					if (okr.getStrategicObjectiveId() != null) {
						strategicObjectiveRepository.findById(okr.getStrategicObjectiveId()).ifPresent(objective -> {
							dto.setStrategicObjectiveName(objective.getObjectiveName());
						});
					}
					if (okr.getDepartmentId() != null) {
						departmentRepository.findById(okr.getDepartmentId()).ifPresent(department -> {
							dto.setDepartmentCode(department.getDepartmentCode());
							dto.setDepartmentName(department.getDepartmentName());
						});
					}
					return dto;
				}).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<OkrDTO> getByDepartmentId(Long departmentId) {
		return okrRepository.findByDepartmentIdOrderByObjectiveAsc(departmentId).stream()
				.map(okr -> {
					OkrDTO dto = okrMapper.toDTO(okr);
					if (okr.getStrategicObjectiveId() != null) {
						strategicObjectiveRepository.findById(okr.getStrategicObjectiveId()).ifPresent(objective -> {
							dto.setStrategicObjectiveName(objective.getObjectiveName());
						});
					}
					if (okr.getDepartmentId() != null) {
						departmentRepository.findById(okr.getDepartmentId()).ifPresent(department -> {
							dto.setDepartmentCode(department.getDepartmentCode());
							dto.setDepartmentName(department.getDepartmentName());
						});
					}
					return dto;
				}).toList();
	}

	@Override
	public OkrDTO updateOkr(Long id, OkrDTO dto) {
		log.info("Updating OKR ID: {}", id);

		Okr okr = okrRepository.findById(id).orElseThrow(() -> new RuntimeException("OKR not found with ID: " + id));

		if (dto.getOkrCode() != null && !dto.getOkrCode().equalsIgnoreCase(okr.getOkrCode())) {
			if (okrRepository.existsByOkrCode(dto.getOkrCode())) {
				throw new RuntimeException("OKR code already exists: " + dto.getOkrCode());
			}
		}

		if (dto.getStrategicObjectiveId() != null) {
			StrategicObjective objective = strategicObjectiveRepository.findById(dto.getStrategicObjectiveId())
					.orElseThrow(() -> new RuntimeException(
							"Strategic objective not found with ID: " + dto.getStrategicObjectiveId()));
			okr.setStrategicObjectiveId(objective.getId());
		}

		if (dto.getDepartmentId() != null) {
			departmentRepository.findById(dto.getDepartmentId()).ifPresentOrElse(
					department -> okr.setDepartmentId(department.getId()),
					() -> log.warn("Department not found with ID: {}, proceeding without department assignment", dto.getDepartmentId())
			);
		}

		if (dto.getStartDate() != null) {
			okr.setStartDate(parseDate(dto.getStartDate()));
		}

		if (dto.getEndDate() != null) {
			okr.setEndDate(parseDate(dto.getEndDate()));
		}

		okrMapper.updateEntity(dto, okr);

		Okr updatedOkr = okrRepository.save(okr);

		log.info("OKR updated successfully. ID: {}", updatedOkr.getId());

		OkrDTO resultDto = okrMapper.toDTO(updatedOkr);
		if (updatedOkr.getStrategicObjectiveId() != null) {
			strategicObjectiveRepository.findById(updatedOkr.getStrategicObjectiveId()).ifPresent(objective -> {
				resultDto.setStrategicObjectiveName(objective.getObjectiveName());
			});
		}
		if (updatedOkr.getDepartmentId() != null) {
			departmentRepository.findById(updatedOkr.getDepartmentId()).ifPresent(department -> {
				resultDto.setDepartmentCode(department.getDepartmentCode());
				resultDto.setDepartmentName(department.getDepartmentName());
			});
		}
		return resultDto;
	}

	@Override
	public void updateProgress(Long id, Double progressPercentage) {
		log.info("Updating OKR progress ID: {} to {}%", id, progressPercentage);

		Okr okr = okrRepository.findById(id).orElseThrow(() -> new RuntimeException("OKR not found with ID: " + id));

		if (progressPercentage < 0 || progressPercentage > 100) {
			throw new RuntimeException("Progress percentage must be between 0 and 100");
		}

		okr.setProgressPercentage(progressPercentage);
		okrRepository.save(okr);

		log.info("OKR progress updated successfully. ID: {}", id);
	}

	@Override
	public void deactivateOkr(Long id) {
		Okr okr = okrRepository.findById(id).orElseThrow(() -> new RuntimeException("OKR not found with ID: " + id));
		okr.setActive(false);
		okrRepository.save(okr);
		log.info("OKR deactivated successfully. ID: {}", id);
	}

	@Override
	public void activateOkr(Long id) {
		Okr okr = okrRepository.findById(id).orElseThrow(() -> new RuntimeException("OKR not found with ID: " + id));
		okr.setActive(true);
		okrRepository.save(okr);
		log.info("OKR activated successfully. ID: {}", id);
	}
}

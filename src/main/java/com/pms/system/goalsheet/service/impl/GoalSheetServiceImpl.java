package com.pms.system.goalsheet.service.impl;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pms.system.enums.ApplicationStatus;
import com.pms.system.goalsheet.service.GoalSheetService;
import com.pms.system.pms.dto.GoalSheetDTO;
import com.pms.system.pms.entity.Employee;
import com.pms.system.pms.entity.GoalSheet;
import com.pms.system.pms.entity.PerformanceCycle;
import com.pms.system.pms.mapper.GoalSheetMapper;
import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.pms.repository.GoalSheetRepository;
import com.pms.system.pms.repository.PerformanceCycleRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class GoalSheetServiceImpl implements GoalSheetService {

	private final GoalSheetRepository goalSheetRepository;

	private final EmployeeRepository employeeRepository;

	private final PerformanceCycleRepository performanceCycleRepository;

	private final GoalSheetMapper goalSheetMapper;

	private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

	@Override
	public GoalSheetDTO createGoalSheet(GoalSheetDTO dto) {

		log.info("Creating goal sheet: {}", dto.getSheetCode());

		if (goalSheetRepository.existsBySheetCode(dto.getSheetCode())) {
			throw new RuntimeException("Goal sheet code already exists: " + dto.getSheetCode());
		}

		GoalSheet goalSheet = goalSheetMapper.toEntity(dto);

		if (dto.getEmployeeId() != null) {
			employeeRepository.findById(dto.getEmployeeId()).ifPresentOrElse(
					employee -> goalSheet.setEmployeeId(employee.getId()),
					() -> log.warn("Employee not found with ID: {}, proceeding without employee assignment", dto.getEmployeeId())
			);
		}

		if (dto.getPerformanceCycleId() != null) {
			PerformanceCycle cycle = performanceCycleRepository.findById(dto.getPerformanceCycleId())
					.orElseThrow(() -> new RuntimeException(
							"Performance cycle not found with ID: " + dto.getPerformanceCycleId()));
			goalSheet.setPerformanceCycleId(cycle.getId());
		}

		if (dto.getSupervisorId() != null) {
			employeeRepository.findById(dto.getSupervisorId()).ifPresentOrElse(
					supervisor -> goalSheet.setSupervisorId(supervisor.getId()),
					() -> log.warn("Supervisor not found with ID: {}, proceeding without supervisor assignment", dto.getSupervisorId())
			);
		}

		if (goalSheet.getActive() == null) {
			goalSheet.setActive(true);
		}

		if (goalSheet.getStatus() == null) {
			goalSheet.setStatus(ApplicationStatus.DRAFT);
		}

		GoalSheet savedGoalSheet = goalSheetRepository.save(goalSheet);

		log.info("Goal sheet created successfully. ID: {}", savedGoalSheet.getId());

		GoalSheetDTO resultDto = goalSheetMapper.toDTO(savedGoalSheet);
		if (savedGoalSheet.getPerformanceCycleId() != null) {
			performanceCycleRepository.findById(savedGoalSheet.getPerformanceCycleId()).ifPresent(cycle -> {
				resultDto.setPerformanceCycleName(cycle.getCycleName());
			});
		}
		return resultDto;
	}

	@Override
	@Transactional(readOnly = true)
	public List<GoalSheetDTO> getAllGoalSheets() {
		return goalSheetRepository.findAll().stream().map(goalSheet -> {
			GoalSheetDTO dto = goalSheetMapper.toDTO(goalSheet);
			if (goalSheet.getPerformanceCycleId() != null) {
				performanceCycleRepository.findById(goalSheet.getPerformanceCycleId()).ifPresent(cycle -> {
					dto.setPerformanceCycleName(cycle.getCycleName());
				});
			}
			return dto;
		}).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<GoalSheetDTO> getActiveGoalSheets() {
		return goalSheetRepository.findByActiveTrueOrderByCreatedAtDesc().stream().map(goalSheet -> {
			GoalSheetDTO dto = goalSheetMapper.toDTO(goalSheet);
			if (goalSheet.getPerformanceCycleId() != null) {
				performanceCycleRepository.findById(goalSheet.getPerformanceCycleId()).ifPresent(cycle -> {
					dto.setPerformanceCycleName(cycle.getCycleName());
				});
			}
			return dto;
		}).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public GoalSheetDTO getGoalSheetById(Long id) {
		GoalSheet goalSheet = goalSheetRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Goal sheet not found with ID: " + id));
		GoalSheetDTO dto = goalSheetMapper.toDTO(goalSheet);
		if (goalSheet.getPerformanceCycleId() != null) {
			performanceCycleRepository.findById(goalSheet.getPerformanceCycleId()).ifPresent(cycle -> {
				dto.setPerformanceCycleName(cycle.getCycleName());
			});
		}
		return dto;
	}

	@Override
	@Transactional(readOnly = true)
	public GoalSheetDTO getGoalSheetByCode(String sheetCode) {
		GoalSheet goalSheet = goalSheetRepository.findBySheetCode(sheetCode)
				.orElseThrow(() -> new RuntimeException("Goal sheet not found with code: " + sheetCode));
		GoalSheetDTO dto = goalSheetMapper.toDTO(goalSheet);
		if (goalSheet.getPerformanceCycleId() != null) {
			performanceCycleRepository.findById(goalSheet.getPerformanceCycleId()).ifPresent(cycle -> {
				dto.setPerformanceCycleName(cycle.getCycleName());
			});
		}
		return dto;
	}

	@Override
	@Transactional(readOnly = true)
	public List<GoalSheetDTO> getByEmployeeId(Long employeeId) {
		return goalSheetRepository.findByEmployeeIdOrderByCreatedAtDesc(employeeId).stream()
				.map(goalSheet -> {
					GoalSheetDTO dto = goalSheetMapper.toDTO(goalSheet);
					if (goalSheet.getPerformanceCycleId() != null) {
						performanceCycleRepository.findById(goalSheet.getPerformanceCycleId()).ifPresent(cycle -> {
							dto.setPerformanceCycleName(cycle.getCycleName());
						});
					}
					return dto;
				}).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<GoalSheetDTO> getBySupervisorId(Long supervisorId) {
		return goalSheetRepository.findBySupervisorIdOrderByCreatedAtDesc(supervisorId).stream()
				.map(goalSheet -> {
					GoalSheetDTO dto = goalSheetMapper.toDTO(goalSheet);
					if (goalSheet.getPerformanceCycleId() != null) {
						performanceCycleRepository.findById(goalSheet.getPerformanceCycleId()).ifPresent(cycle -> {
							dto.setPerformanceCycleName(cycle.getCycleName());
						});
					}
					return dto;
				}).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<GoalSheetDTO> getByPerformanceCycleId(Long performanceCycleId) {
		return goalSheetRepository.findByPerformanceCycleIdOrderByCreatedAtDesc(performanceCycleId).stream()
				.map(goalSheet -> {
					GoalSheetDTO dto = goalSheetMapper.toDTO(goalSheet);
					if (goalSheet.getPerformanceCycleId() != null) {
						performanceCycleRepository.findById(goalSheet.getPerformanceCycleId()).ifPresent(cycle -> {
							dto.setPerformanceCycleName(cycle.getCycleName());
						});
					}
					return dto;
				}).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<GoalSheetDTO> getByStatus(ApplicationStatus status) {
		return goalSheetRepository.findByStatusOrderByCreatedAtDesc(status).stream().map(goalSheet -> {
			GoalSheetDTO dto = goalSheetMapper.toDTO(goalSheet);
			if (goalSheet.getPerformanceCycleId() != null) {
				performanceCycleRepository.findById(goalSheet.getPerformanceCycleId()).ifPresent(cycle -> {
					dto.setPerformanceCycleName(cycle.getCycleName());
				});
			}
			return dto;
		}).toList();
	}

	@Override
	public GoalSheetDTO updateGoalSheet(Long id, GoalSheetDTO dto) {
		log.info("Updating goal sheet ID: {}", id);

		GoalSheet goalSheet = goalSheetRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Goal sheet not found with ID: " + id));

		if (dto.getSheetCode() != null && !dto.getSheetCode().equalsIgnoreCase(goalSheet.getSheetCode())) {
			if (goalSheetRepository.existsBySheetCode(dto.getSheetCode())) {
				throw new RuntimeException("Goal sheet code already exists: " + dto.getSheetCode());
			}
		}

		if (dto.getEmployeeId() != null) {
			employeeRepository.findById(dto.getEmployeeId()).ifPresentOrElse(
					employee -> goalSheet.setEmployeeId(employee.getId()),
					() -> log.warn("Employee not found with ID: {}, proceeding without employee assignment", dto.getEmployeeId())
			);
		}

		if (dto.getPerformanceCycleId() != null) {
			PerformanceCycle cycle = performanceCycleRepository.findById(dto.getPerformanceCycleId())
					.orElseThrow(() -> new RuntimeException(
							"Performance cycle not found with ID: " + dto.getPerformanceCycleId()));
			goalSheet.setPerformanceCycleId(cycle.getId());
		}

		if (dto.getSupervisorId() != null) {
			employeeRepository.findById(dto.getSupervisorId()).ifPresentOrElse(
					supervisor -> goalSheet.setSupervisorId(supervisor.getId()),
					() -> log.warn("Supervisor not found with ID: {}, proceeding without supervisor assignment", dto.getSupervisorId())
			);
		}

		goalSheetMapper.updateEntity(dto, goalSheet);

		GoalSheet updatedGoalSheet = goalSheetRepository.save(goalSheet);

		log.info("Goal sheet updated successfully. ID: {}", updatedGoalSheet.getId());

		GoalSheetDTO resultDto = goalSheetMapper.toDTO(updatedGoalSheet);
		if (updatedGoalSheet.getPerformanceCycleId() != null) {
			performanceCycleRepository.findById(updatedGoalSheet.getPerformanceCycleId()).ifPresent(cycle -> {
				resultDto.setPerformanceCycleName(cycle.getCycleName());
			});
		}
		return resultDto;
	}

	@Override
	public void submitGoalSheet(Long id) {
		log.info("Submitting goal sheet ID: {}", id);

		GoalSheet goalSheet = goalSheetRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Goal sheet not found with ID: " + id));

		if (goalSheet.getStatus() != ApplicationStatus.DRAFT) {
			throw new RuntimeException("Goal sheet can only be submitted from DRAFT status");
		}

		goalSheet.setStatus(ApplicationStatus.SUBMITTED);
		goalSheet.setSubmittedAt(LocalDateTime.now());
		goalSheetRepository.save(goalSheet);

		log.info("Goal sheet submitted successfully. ID: {}", id);
	}

	@Override
	public void approveGoalSheet(Long id, String comments) {
		log.info("Approving goal sheet ID: {}", id);

		GoalSheet goalSheet = goalSheetRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Goal sheet not found with ID: " + id));

		if (goalSheet.getStatus() != ApplicationStatus.SUBMITTED) {
			throw new RuntimeException("Goal sheet can only be approved from SUBMITTED status");
		}

		goalSheet.setStatus(ApplicationStatus.APPROVED);
		goalSheet.setApprovedAt(LocalDateTime.now());
		goalSheet.setSupervisorComments(comments);
		goalSheetRepository.save(goalSheet);

		log.info("Goal sheet approved successfully. ID: {}", id);
	}

	@Override
	public void requestRevision(Long id, String comments) {
		log.info("Requesting revision for goal sheet ID: {}", id);

		GoalSheet goalSheet = goalSheetRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Goal sheet not found with ID: " + id));

		if (goalSheet.getStatus() != ApplicationStatus.SUBMITTED) {
			throw new RuntimeException("Goal sheet revision can only be requested from SUBMITTED status");
		}

		goalSheet.setStatus(ApplicationStatus.REVISION_REQUESTED);
		goalSheet.setRevisionRequestedAt(LocalDateTime.now());
		goalSheet.setSupervisorComments(comments);
		goalSheetRepository.save(goalSheet);

		log.info("Goal sheet revision requested successfully. ID: {}", id);
	}

	@Override
	public void acceptGoalSheet(Long id) {
		log.info("Accepting goal sheet ID: {}", id);

		GoalSheet goalSheet = goalSheetRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Goal sheet not found with ID: " + id));

		if (goalSheet.getStatus() != ApplicationStatus.APPROVED) {
			throw new RuntimeException("Goal sheet can only be accepted from APPROVED status");
		}

		goalSheet.setStatus(ApplicationStatus.ACCEPTED);
		goalSheetRepository.save(goalSheet);

		log.info("Goal sheet accepted successfully. ID: {}", id);
	}

	@Override
	public void extendDeadline(Long id, String newDeadline) {
		log.info("Extending deadline for goal sheet ID: {}", id);

		GoalSheet goalSheet = goalSheetRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Goal sheet not found with ID: " + id));

		goalSheet.setExtendedDeadline(LocalDateTime.parse(newDeadline, DATE_FORMATTER));
		goalSheetRepository.save(goalSheet);

		log.info("Goal sheet deadline extended successfully. ID: {}", id);
	}

	@Override
	public void deactivateGoalSheet(Long id) {
		GoalSheet goalSheet = goalSheetRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Goal sheet not found with ID: " + id));
		goalSheet.setActive(false);
		goalSheetRepository.save(goalSheet);
		log.info("Goal sheet deactivated successfully. ID: {}", id);
	}

	@Override
	public void activateGoalSheet(Long id) {
		GoalSheet goalSheet = goalSheetRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Goal sheet not found with ID: " + id));
		goalSheet.setActive(true);
		goalSheetRepository.save(goalSheet);
		log.info("Goal sheet activated successfully. ID: {}", id);
	}
}

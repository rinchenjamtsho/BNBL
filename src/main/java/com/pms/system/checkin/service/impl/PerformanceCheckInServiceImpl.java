package com.pms.system.checkin.service.impl;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;

import jakarta.persistence.EntityNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pms.system.checkin.service.PerformanceCheckInService;
import com.pms.system.enums.CheckInType;
import com.pms.system.pms.dto.PerformanceCheckInDTO;
import com.pms.system.pms.entity.PerformanceCheckIn;
import com.pms.system.pms.mapper.PerformanceCheckInMapper;
import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.pms.repository.GoalSheetRepository;
import com.pms.system.pms.repository.PerformanceCheckInRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class PerformanceCheckInServiceImpl implements PerformanceCheckInService {

	private static final String CHECK_IN_NOT_FOUND_WITH_ID = "Performance check-in not found with ID: ";

	private final PerformanceCheckInRepository performanceCheckInRepository;

	private final EmployeeRepository employeeRepository;

	private final GoalSheetRepository goalSheetRepository;

	private final PerformanceCheckInMapper performanceCheckInMapper;

	private static final DateTimeFormatter DATE_FORMATTER_WITH_SECONDS = DateTimeFormatter
			.ofPattern("yyyy-MM-dd'T'HH:mm:ss");
	private static final DateTimeFormatter DATE_FORMATTER_WITHOUT_SECONDS = DateTimeFormatter
			.ofPattern("yyyy-MM-dd'T'HH:mm");

	private LocalDateTime parseDate(String dateString) {
		if (dateString == null || dateString.isEmpty()) {
			return null;
		}
		try {
			return LocalDateTime.parse(dateString, DATE_FORMATTER_WITH_SECONDS);
		} catch (DateTimeParseException firstFormatFailure) {
			try {
				return LocalDateTime.parse(dateString, DATE_FORMATTER_WITHOUT_SECONDS);
			} catch (DateTimeParseException secondFormatFailure) {
				secondFormatFailure.addSuppressed(firstFormatFailure);
				throw new DateTimeParseException(
						"Invalid date format: " + dateString
								+ ". Expected yyyy-MM-ddTHH:mm or yyyy-MM-ddTHH:mm:ss.",
						dateString, 0, secondFormatFailure);
			}
		}
	}

	@Override
	public PerformanceCheckInDTO createPerformanceCheckIn(PerformanceCheckInDTO dto) {

		log.info("Creating performance check-in: {}", dto.getCheckInCode());

		if (performanceCheckInRepository.existsByCheckInCode(dto.getCheckInCode())) {
			throw new IllegalStateException("Performance check-in code already exists: " + dto.getCheckInCode());
		}

		PerformanceCheckIn checkIn = performanceCheckInMapper.toEntity(dto);

		if (dto.getEmployeeId() != null) {
			employeeRepository.findById(dto.getEmployeeId()).ifPresentOrElse(
					employee -> checkIn.setEmployeeId(employee.getId()),
					() -> log.warn("Employee not found with ID: {}, proceeding without employee assignment", dto.getEmployeeId())
			);
		}

		if (dto.getSupervisorId() != null) {
			employeeRepository.findById(dto.getSupervisorId()).ifPresentOrElse(
					supervisor -> checkIn.setSupervisorId(supervisor.getId()),
					() -> log.warn("Supervisor not found with ID: {}, proceeding without supervisor assignment", dto.getSupervisorId())
			);
		}

		if (dto.getGoalSheetId() != null) {
			goalSheetRepository.findById(dto.getGoalSheetId()).ifPresentOrElse(
					goalSheet -> checkIn.setGoalSheetId(goalSheet.getId()),
					() -> log.warn("Goal sheet not found with ID: {}, proceeding without goal sheet assignment", dto.getGoalSheetId())
			);
		}

		if (dto.getNextCheckInDate() != null) {
			checkIn.setNextCheckInDate(parseDate(dto.getNextCheckInDate()));
		}

		PerformanceCheckIn savedCheckIn = performanceCheckInRepository.save(checkIn);

		log.info("Performance check-in created successfully. ID: {}", savedCheckIn.getId());

		return performanceCheckInMapper.toDTO(savedCheckIn);
	}

	@Override
	@Transactional(readOnly = true)
	public List<PerformanceCheckInDTO> getAllPerformanceCheckIns() {
		return performanceCheckInRepository.findAll().stream().map(checkIn -> {
			PerformanceCheckInDTO dto = performanceCheckInMapper.toDTO(checkIn);
			if (checkIn.getGoalSheetId() != null) {
				goalSheetRepository.findById(checkIn.getGoalSheetId())
						.ifPresent(goalSheet -> dto.setGoalSheetTitle(goalSheet.getSheetTitle()));
			}
			return dto;
		}).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public PerformanceCheckInDTO getPerformanceCheckInById(Long id) {
		PerformanceCheckIn checkIn = performanceCheckInRepository.findById(id)
				.orElseThrow(() -> new EntityNotFoundException(CHECK_IN_NOT_FOUND_WITH_ID + id));
		return performanceCheckInMapper.toDTO(checkIn);
	}

	@Override
	@Transactional(readOnly = true)
	public PerformanceCheckInDTO getPerformanceCheckInByCode(String checkInCode) {
		PerformanceCheckIn checkIn = performanceCheckInRepository.findByCheckInCode(checkInCode)
				.orElseThrow(() -> new EntityNotFoundException(
						"Performance check-in not found with code: " + checkInCode));
		return performanceCheckInMapper.toDTO(checkIn);
	}

	@Override
	@Transactional(readOnly = true)
	public List<PerformanceCheckInDTO> getByEmployeeId(Long employeeId) {
		return performanceCheckInRepository.findByEmployeeIdOrderByCreatedAtDesc(employeeId).stream()
				.map(performanceCheckInMapper::toDTO).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<PerformanceCheckInDTO> getBySupervisorId(Long supervisorId) {
		return performanceCheckInRepository.findBySupervisorIdOrderByCreatedAtDesc(supervisorId).stream()
				.map(performanceCheckInMapper::toDTO).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<PerformanceCheckInDTO> getByGoalSheetId(Long goalSheetId) {
		return performanceCheckInRepository.findByGoalSheetIdOrderByCreatedAtDesc(goalSheetId).stream()
				.map(performanceCheckInMapper::toDTO).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<PerformanceCheckInDTO> getByGoalId(Long goalId) {
		return performanceCheckInRepository.findByGoalIdOrderByCreatedAtDesc(goalId).stream()
				.map(performanceCheckInMapper::toDTO).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<PerformanceCheckInDTO> getByCheckInType(CheckInType checkInType) {
		return performanceCheckInRepository.findByCheckInTypeOrderByCreatedAtDesc(checkInType).stream()
				.map(performanceCheckInMapper::toDTO).toList();
	}

	@Override
	public PerformanceCheckInDTO updatePerformanceCheckIn(Long id, PerformanceCheckInDTO dto) {
		log.info("Updating performance check-in ID: {}", id);

		PerformanceCheckIn checkIn = performanceCheckInRepository.findById(id)
				.orElseThrow(() -> new EntityNotFoundException(CHECK_IN_NOT_FOUND_WITH_ID + id));

		if (dto.getCheckInCode() != null && !dto.getCheckInCode().equalsIgnoreCase(checkIn.getCheckInCode())
				&& performanceCheckInRepository.existsByCheckInCode(dto.getCheckInCode())) {
			throw new IllegalStateException("Performance check-in code already exists: " + dto.getCheckInCode());
		}

		if (dto.getEmployeeId() != null) {
			employeeRepository.findById(dto.getEmployeeId()).ifPresentOrElse(
					employee -> checkIn.setEmployeeId(employee.getId()),
					() -> log.warn("Employee not found with ID: {}, proceeding without employee assignment", dto.getEmployeeId())
			);
		}

		if (dto.getSupervisorId() != null) {
			employeeRepository.findById(dto.getSupervisorId()).ifPresentOrElse(
					supervisor -> checkIn.setSupervisorId(supervisor.getId()),
					() -> log.warn("Supervisor not found with ID: {}, proceeding without supervisor assignment", dto.getSupervisorId())
			);
		}

		if (dto.getGoalSheetId() != null) {
			goalSheetRepository.findById(dto.getGoalSheetId()).ifPresentOrElse(
					goalSheet -> checkIn.setGoalSheetId(goalSheet.getId()),
					() -> log.warn("Goal sheet not found with ID: {}, proceeding without goal sheet assignment", dto.getGoalSheetId())
			);
		}

		if (dto.getNextCheckInDate() != null) {
			checkIn.setNextCheckInDate(parseDate(dto.getNextCheckInDate()));
		}

		performanceCheckInMapper.updateEntity(dto, checkIn);

		PerformanceCheckIn updatedCheckIn = performanceCheckInRepository.save(checkIn);

		log.info("Performance check-in updated successfully. ID: {}", updatedCheckIn.getId());

		return performanceCheckInMapper.toDTO(updatedCheckIn);
	}

	@Override
	public void deletePerformanceCheckIn(Long id) {
		log.info("Deleting performance check-in ID: {}", id);

		PerformanceCheckIn checkIn = performanceCheckInRepository.findById(id)
				.orElseThrow(() -> new EntityNotFoundException(CHECK_IN_NOT_FOUND_WITH_ID + id));

		performanceCheckInRepository.delete(checkIn);

		log.info("Performance check-in deleted successfully. ID: {}", id);
	}
}

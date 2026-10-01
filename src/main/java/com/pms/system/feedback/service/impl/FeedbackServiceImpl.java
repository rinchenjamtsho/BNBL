package com.pms.system.feedback.service.impl;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pms.system.feedback.service.FeedbackService;
import com.pms.system.pms.dto.FeedbackDTO;
import com.pms.system.pms.entity.Employee;
import com.pms.system.pms.entity.Feedback;
import com.pms.system.pms.mapper.FeedbackMapper;
import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.pms.repository.FeedbackRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class FeedbackServiceImpl implements FeedbackService {

	private final FeedbackRepository feedbackRepository;

	private final EmployeeRepository employeeRepository;

	private final FeedbackMapper feedbackMapper;

	@Override
	public FeedbackDTO createFeedback(FeedbackDTO dto) {

		log.info("Creating feedback: {}", dto.getFeedbackCode());

		if (feedbackRepository.existsByFeedbackCode(dto.getFeedbackCode())) {
			throw new RuntimeException("Feedback code already exists: " + dto.getFeedbackCode());
		}

		Feedback feedback = feedbackMapper.toEntity(dto);

		if (dto.getEmployeeId() != null) {
			Employee employee = employeeRepository.findById(dto.getEmployeeId())
					.orElseThrow(() -> new RuntimeException("Employee not found with ID: " + dto.getEmployeeId()));
			feedback.setEmployeeId(employee.getId());
		}

		if (dto.getReviewerId() != null) {
			Employee reviewer = employeeRepository.findById(dto.getReviewerId())
					.orElseThrow(() -> new RuntimeException("Reviewer not found with ID: " + dto.getReviewerId()));
			feedback.setReviewerId(reviewer.getId());
		}

		if (feedback.getIsAnonymous() == null) {
			feedback.setIsAnonymous(false);
		}

		if (feedback.getAcknowledged() == null) {
			feedback.setAcknowledged(false);
		}

		Feedback savedFeedback = feedbackRepository.save(feedback);

		log.info("Feedback created successfully. ID: {}", savedFeedback.getId());

		return feedbackMapper.toDTO(savedFeedback);
	}

	@Override
	@Transactional(readOnly = true)
	public List<FeedbackDTO> getAllFeedback() {
		return feedbackRepository.findAll().stream().map(feedbackMapper::toDTO).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public FeedbackDTO getFeedbackById(Long id) {
		Feedback feedback = feedbackRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Feedback not found with ID: " + id));
		return feedbackMapper.toDTO(feedback);
	}

	@Override
	@Transactional(readOnly = true)
	public FeedbackDTO getFeedbackByCode(String feedbackCode) {
		Feedback feedback = feedbackRepository.findByFeedbackCode(feedbackCode)
				.orElseThrow(() -> new RuntimeException("Feedback not found with code: " + feedbackCode));
		return feedbackMapper.toDTO(feedback);
	}

	@Override
	@Transactional(readOnly = true)
	public List<FeedbackDTO> getByEmployeeId(Long employeeId) {
		return feedbackRepository.findByEmployeeIdOrderByCreatedAtDesc(employeeId).stream()
				.map(feedbackMapper::toDTO).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<FeedbackDTO> getByReviewerId(Long reviewerId) {
		return feedbackRepository.findByReviewerIdOrderByCreatedAtDesc(reviewerId).stream()
				.map(feedbackMapper::toDTO).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<FeedbackDTO> getByGoalSheetId(Long goalSheetId) {
		return feedbackRepository.findByGoalSheetIdOrderByCreatedAtDesc(goalSheetId).stream()
				.map(feedbackMapper::toDTO).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<FeedbackDTO> getByGoalId(Long goalId) {
		return feedbackRepository.findByGoalIdOrderByCreatedAtDesc(goalId).stream().map(feedbackMapper::toDTO)
				.toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<FeedbackDTO> getByFeedbackType(String feedbackType) {
		return feedbackRepository.findByFeedbackTypeOrderByCreatedAtDesc(feedbackType).stream()
				.map(feedbackMapper::toDTO).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<FeedbackDTO> getByFeedbackSource(String feedbackSource) {
		return feedbackRepository.findByFeedbackSourceOrderByCreatedAtDesc(feedbackSource).stream()
				.map(feedbackMapper::toDTO).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<FeedbackDTO> getUnacknowledgedFeedback(Long employeeId) {
		return feedbackRepository.findByEmployeeIdAndAcknowledgedFalseOrderByCreatedAtAsc(employeeId).stream()
				.map(feedbackMapper::toDTO).toList();
	}

	@Override
	public FeedbackDTO updateFeedback(Long id, FeedbackDTO dto) {
		log.info("Updating feedback ID: {}", id);

		Feedback feedback = feedbackRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Feedback not found with ID: " + id));

		if (dto.getFeedbackCode() != null && !dto.getFeedbackCode().equalsIgnoreCase(feedback.getFeedbackCode())) {
			if (feedbackRepository.existsByFeedbackCode(dto.getFeedbackCode())) {
				throw new RuntimeException("Feedback code already exists: " + dto.getFeedbackCode());
			}
		}

		if (dto.getEmployeeId() != null) {
			Employee employee = employeeRepository.findById(dto.getEmployeeId())
					.orElseThrow(() -> new RuntimeException("Employee not found with ID: " + dto.getEmployeeId()));
			feedback.setEmployeeId(employee.getId());
		}

		if (dto.getReviewerId() != null) {
			Employee reviewer = employeeRepository.findById(dto.getReviewerId())
					.orElseThrow(() -> new RuntimeException("Reviewer not found with ID: " + dto.getReviewerId()));
			feedback.setReviewerId(reviewer.getId());
		}

		feedbackMapper.updateEntity(dto, feedback);

		Feedback updatedFeedback = feedbackRepository.save(feedback);

		log.info("Feedback updated successfully. ID: {}", updatedFeedback.getId());

		return feedbackMapper.toDTO(updatedFeedback);
	}

	@Override
	public void acknowledgeFeedback(Long id) {
		log.info("Acknowledging feedback ID: {}", id);

		Feedback feedback = feedbackRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Feedback not found with ID: " + id));

		feedback.setAcknowledged(true);
		feedback.setAcknowledgedAt(LocalDateTime.now());
		feedbackRepository.save(feedback);

		log.info("Feedback acknowledged successfully. ID: {}", id);
	}

	@Override
	public void deleteFeedback(Long id) {
		log.info("Deleting feedback ID: {}", id);

		Feedback feedback = feedbackRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Feedback not found with ID: " + id));

		feedbackRepository.delete(feedback);

		log.info("Feedback deleted successfully. ID: {}", id);
	}
}

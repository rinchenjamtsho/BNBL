package com.pms.system.performancereview.service.impl;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pms.system.enums.ReviewStatus;
import com.pms.system.performancereview.service.PerformanceReviewService;
import com.pms.system.pms.dto.PerformanceReviewDTO;
import com.pms.system.pms.entity.PerformanceReview;
import com.pms.system.pms.mapper.PerformanceReviewMapper;
import com.pms.system.pms.repository.PerformancePlanRepository;
import com.pms.system.pms.repository.PerformanceReviewRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class PerformanceReviewServiceImpl implements PerformanceReviewService {

	private final PerformanceReviewRepository performanceReviewRepository;
	private final PerformancePlanRepository performancePlanRepository;
	private final PerformanceReviewMapper performanceReviewMapper;

	@Override
	public PerformanceReviewDTO createPerformanceReview(PerformanceReviewDTO dto) {
		log.info("Creating performance review");
		if (dto.getPerformancePlanId() != null && dto.getReviewType() != null
				&& performanceReviewRepository
						.findByPerformancePlanIdAndReviewType(dto.getPerformancePlanId(), dto.getReviewType())
						.isPresent()) {
			throw new IllegalArgumentException("A review of this type already exists for the selected performance plan.");
		}

		PerformanceReview review = performanceReviewMapper.toEntity(dto);

		if (dto.getPerformancePlanId() != null) {
			performancePlanRepository.findById(dto.getPerformancePlanId()).ifPresentOrElse(
					plan -> review.setPerformancePlanId(plan.getId()),
					() -> log.warn("Performance plan not found with ID: {}, proceeding without plan assignment", dto.getPerformancePlanId())
			);
		}

		if (review.getStatus() == null) {
			review.setStatus(ReviewStatus.DRAFT);
		}

		PerformanceReview savedReview = performanceReviewRepository.save(review);
		log.info("Performance review created successfully. ID: {}", savedReview.getId());

		return performanceReviewMapper.toDTO(savedReview);
	}

	@Override
	public PerformanceReviewDTO updatePerformanceReview(Long id, PerformanceReviewDTO dto) {
		log.info("Updating performance review ID: {}", id);

		PerformanceReview review = performanceReviewRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Performance review not found with ID: " + id));

		if (dto.getPerformancePlanId() != null) {
			performancePlanRepository.findById(dto.getPerformancePlanId()).ifPresentOrElse(
					plan -> review.setPerformancePlanId(plan.getId()),
					() -> log.warn("Performance plan not found with ID: {}, proceeding without plan assignment", dto.getPerformancePlanId())
			);
		}

		performanceReviewMapper.updateEntity(dto, review);

		PerformanceReview updatedReview = performanceReviewRepository.save(review);
		log.info("Performance review updated successfully. ID: {}", updatedReview.getId());

		return performanceReviewMapper.toDTO(updatedReview);
	}

	@Override
	@Transactional(readOnly = true)
	public PerformanceReviewDTO getPerformanceReviewById(Long id) {
		PerformanceReview review = performanceReviewRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Performance review not found with ID: " + id));
		return performanceReviewMapper.toDTO(review);
	}

	@Override
	@Transactional(readOnly = true)
	public List<PerformanceReviewDTO> getAllPerformanceReviews() {
		return performanceReviewRepository.findAll().stream().map(review -> {
			PerformanceReviewDTO dto = performanceReviewMapper.toDTO(review);
			if (review.getPerformancePlanId() != null) {
				performancePlanRepository.findById(review.getPerformancePlanId()).ifPresent(plan -> {
					dto.setPerformancePlanTitle(plan.getPlanTitle());
				});
			}
			return dto;
		}).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<PerformanceReviewDTO> getActivePerformanceReviews() {
		return performanceReviewRepository.findAll().stream().map(performanceReviewMapper::toDTO).toList();
	}

	@Override
	@Transactional(readOnly = true)
	public List<PerformanceReviewDTO> getByPerformancePlanId(Long performancePlanId) {
		return performanceReviewRepository.findByPerformancePlanIdOrderByCreatedAtDesc(performancePlanId).stream()
				.map(performanceReviewMapper::toDTO).toList();
	}

	@Override
	public void deletePerformanceReview(Long id) {
		log.info("Deleting performance review ID: {}", id);
		PerformanceReview review = performanceReviewRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Performance review not found with ID: " + id));
		performanceReviewRepository.delete(review);
		log.info("Performance review deleted successfully. ID: {}", id);
	}

	@Override
	public void deactivatePerformanceReview(Long id) {
		PerformanceReview review = performanceReviewRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Performance review not found with ID: " + id));
		review.setStatus(ReviewStatus.COMPLETED);
		performanceReviewRepository.save(review);
		log.info("Performance review deactivated successfully. ID: {}", id);
	}

	@Override
	public void activatePerformanceReview(Long id) {
		PerformanceReview review = performanceReviewRepository.findById(id)
				.orElseThrow(() -> new RuntimeException("Performance review not found with ID: " + id));
		review.setStatus(ReviewStatus.DRAFT);
		performanceReviewRepository.save(review);
		log.info("Performance review activated successfully. ID: {}", id);
	}
}

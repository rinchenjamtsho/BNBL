package com.pms.system.pms.repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.pms.system.enums.NotificationDeliveryStatus;
import com.pms.system.pms.entity.NotificationDelivery;

@Repository
public interface NotificationDeliveryRepository extends JpaRepository<NotificationDelivery, Long> {

	Optional<NotificationDelivery> findByNotificationIdAndChannel(Long notificationId, String channel);

	List<NotificationDelivery> findByStatusOrderByUpdatedAtDesc(NotificationDeliveryStatus status);

	List<NotificationDelivery> findTop100ByStatusInAndNextAttemptAtLessThanEqualOrderByNextAttemptAtAsc(
			Collection<NotificationDeliveryStatus> statuses, LocalDateTime dueAt);

	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("UPDATE NotificationDelivery d SET d.status = :processing, d.updatedAt = :now "
			+ "WHERE d.id = :id AND d.status IN :claimableStatuses AND d.nextAttemptAt <= :now")
	int claimForProcessing(@Param("id") Long id,
			@Param("claimableStatuses") Collection<NotificationDeliveryStatus> claimableStatuses,
			@Param("processing") NotificationDeliveryStatus processing, @Param("now") LocalDateTime now);
}

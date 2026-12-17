package com.erp.notification;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationRepository extends JpaRepository<Notification, Long> {
    boolean existsByRefKeyAndSeenFalse(String refKey);
    Page<Notification> findBySeenFalseOrderByIdDesc(Pageable pageable);
    long countBySeenFalse();
}

package com.erp.notification;

import com.erp.common.NotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class NotificationService {
    private final NotificationRepository repo;

    @Transactional
    public void notifyOnce(String type, String refKey, String message) {
        if (repo.existsByRefKeyAndSeenFalse(refKey)) return;
        Notification n = new Notification();
        n.setType(type);
        n.setRefKey(refKey);
        n.setMessage(message);
        repo.save(n);
    }

    @Transactional(readOnly = true)
    public Page<Notification> unseen(Pageable p) {
        return repo.findBySeenFalseOrderByIdDesc(p);
    }

    @Transactional
    public void markSeen(Long id) {
        Notification n = repo.findById(id).orElseThrow(() -> new NotFoundException("Notification", id));
        n.setSeen(true);
    }
}

package com.erp.notification;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {
    private final NotificationService service;

    @GetMapping
    public Page<Notification> unseen(Pageable pageable) {
        return service.unseen(pageable);
    }

    @PostMapping("/{id}/seen")
    public void seen(@PathVariable Long id) {
        service.markSeen(id);
    }
}

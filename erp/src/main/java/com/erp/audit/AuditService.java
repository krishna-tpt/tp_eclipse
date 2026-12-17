package com.erp.audit;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuditService {
    private final AuditLogRepository repo;

    @Transactional
    public void log(String action, String entityType, Object entityId, String details) {
        AuditLog l = new AuditLog();
        l.setAction(action);
        l.setEntityType(entityType);
        l.setEntityId(String.valueOf(entityId));
        l.setDetails(details == null ? null : (details.length() > 990 ? details.substring(0, 990) : details));
        repo.save(l);
    }
}

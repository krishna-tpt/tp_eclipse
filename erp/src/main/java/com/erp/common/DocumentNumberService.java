package com.erp.common;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Year;

/** Gap-tolerant, concurrency-safe document numbers like PO-2026-000001 (PostgreSQL upsert). */
@Service
@RequiredArgsConstructor
public class DocumentNumberService {
    private final JdbcTemplate jdbc;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public String next(String prefix) {
        String key = prefix + "-" + Year.now().getValue();
        Long v = jdbc.queryForObject(
                "insert into doc_sequences(seq_key, last_number) values (?, 1) "
                        + "on conflict (seq_key) do update set last_number = doc_sequences.last_number + 1 "
                        + "returning last_number", Long.class, key);
        return String.format("%s-%06d", key, v);
    }
}

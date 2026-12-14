package org.exemple.daretbe.service;

import java.net.InetAddress;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Lightweight ShedLock-style PostgreSQL distributed lock for scheduled jobs.
 */
@Service
@RequiredArgsConstructor
public class SchedulerLockService {

    private final JdbcTemplate jdbcTemplate;
    private final Clock clock;

    @Transactional
    public boolean tryAcquire(String lockName, Duration lockDuration) {
        Instant now = Instant.now(clock);
        Instant lockUntil = now.plus(lockDuration);
        String host = resolveHost();

        int updated = jdbcTemplate.update(
                """
                INSERT INTO scheduler_lock (name, lock_until, locked_at, locked_by)
                VALUES (?, ?, ?, ?)
                ON CONFLICT (name) DO UPDATE
                    SET lock_until = EXCLUDED.lock_until,
                        locked_at = EXCLUDED.locked_at,
                        locked_by = EXCLUDED.locked_by
                    WHERE scheduler_lock.lock_until <= ?
                """,
                lockName,
                Timestamp.from(lockUntil),
                Timestamp.from(now),
                host,
                Timestamp.from(now));

        return updated > 0;
    }

    private String resolveHost() {
        try {
            return InetAddress.getLocalHost().getHostName();
        } catch (Exception ex) {
            return "daret-node";
        }
    }
}

package com.iacademy.pms.config;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/**
 * Limits online bookings per visitor (IP address) per hour, so the public form can't be used to flood the shop.
 * Kept in memory: fine for the single-instance SQLite deployment this project uses.
 */
@Component
public class BookingRateLimiter {
    private static final Duration WINDOW = Duration.ofHours(1);
    private final Map<String, Deque<Instant>> hits = new ConcurrentHashMap<>();
    private final int perHour;
    private final Clock clock;

    public BookingRateLimiter(@Value("${app.booking.rate-limit-per-hour:5}") int perHour, Clock clock) {
        this.perHour = perHour;
        this.clock = clock;
    }

    public void check(String clientKey) {
        Instant now = clock.instant();
        Deque<Instant> times = hits.computeIfAbsent(clientKey == null ? "unknown" : clientKey, k -> new ArrayDeque<>());
        synchronized (times) {
            while (!times.isEmpty() && times.peekFirst().isBefore(now.minus(WINDOW))) times.pollFirst();
            if (times.size() >= perHour)
                throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                        "Too many online bookings from this connection. Please try again later or call the shop.");
            times.addLast(now);
        }
        if (hits.size() > 10_000) hits.entrySet().removeIf(e -> e.getValue().isEmpty()); // keep memory bounded
    }
}

package com.construction.construction_management.assistant;

import com.construction.construction_management.exception.TooManyRequestsException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;

/**
 * In-memory per-user and per-IP sliding window limiter for the public assistant endpoint.
 * Stricter limits apply to unauthenticated visitors so anonymous traffic cannot exhaust quota.
 */
@Component
public class AssistantRateLimiter {

    private final int ipLimitPerHour;
    private final int userLimitPerHour;
    private final Duration window = Duration.ofHours(1);
    private final Map<String, Deque<Instant>> requests = new ConcurrentHashMap<>();

    public AssistantRateLimiter(
            @Value("${assistant.rate-limit.ip-per-hour:15}") int ipLimitPerHour,
            @Value("${assistant.rate-limit.user-per-hour:30}") int userLimitPerHour) {
        this.ipLimitPerHour = ipLimitPerHour;
        this.userLimitPerHour = userLimitPerHour;
    }

    public void checkAndRecord(String key, boolean authenticated) {
        int limit = authenticated ? userLimitPerHour : ipLimitPerHour;
        Instant now = Instant.now();
        Instant cutoff = now.minus(window);

        boolean[] allowed = {false};
        requests.compute(key, (ignored, deque) -> {
            Deque<Instant> current = deque == null ? new ConcurrentLinkedDeque<>() : deque;
            while (!current.isEmpty() && current.peekFirst().isBefore(cutoff)) {
                current.removeFirst();
            }
            if (current.size() < limit) {
                current.addLast(now);
                allowed[0] = true;
            }
            return current;
        });

        if (!allowed[0]) {
            throw new TooManyRequestsException(
                    authenticated
                            ? "You have reached the hourly assistant limit. Please try again shortly."
                            : "Too many questions from this network. Please sign in or try again later.");
        }
    }

    @Scheduled(fixedDelay = 600_000)
    void purgeExpired() {
        Instant cutoff = Instant.now().minus(window);
        requests.entrySet().removeIf(entry -> {
            Deque<Instant> deque = entry.getValue();
            while (!deque.isEmpty() && deque.peekFirst().isBefore(cutoff)) {
                deque.removeFirst();
            }
            return deque.isEmpty();
        });
    }
}

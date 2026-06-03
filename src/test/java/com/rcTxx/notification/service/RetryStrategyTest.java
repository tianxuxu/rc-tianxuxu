package com.rcTxx.notification.service;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class RetryStrategyTest {

    private final RetryStrategy strategy = new RetryStrategy(10, 3600);

    @Test
    void shouldRetry_withinLimit_returnsTrue() {
        assertTrue(strategy.shouldRetry(0, 5));
        assertTrue(strategy.shouldRetry(4, 5));
    }

    @Test
    void shouldRetry_atLimit_returnsFalse() {
        assertFalse(strategy.shouldRetry(5, 5));
        assertFalse(strategy.shouldRetry(6, 5));
    }

    @Test
    void calculateNextExecuteTime_exponentialBackoff() {
        LocalDateTime before = LocalDateTime.now();

        LocalDateTime t0 = strategy.calculateNextExecuteTime(0);
        LocalDateTime t1 = strategy.calculateNextExecuteTime(1);
        LocalDateTime t2 = strategy.calculateNextExecuteTime(2);
        LocalDateTime t3 = strategy.calculateNextExecuteTime(3);

        // retry 0 => 10s, retry 1 => 20s, retry 2 => 40s, retry 3 => 80s
        assertTrue(t0.isAfter(before.plusSeconds(9)));
        assertTrue(t0.isBefore(before.plusSeconds(12)));

        assertTrue(t1.isAfter(before.plusSeconds(19)));
        assertTrue(t1.isBefore(before.plusSeconds(22)));

        assertTrue(t2.isAfter(before.plusSeconds(39)));
        assertTrue(t2.isBefore(before.plusSeconds(42)));

        assertTrue(t3.isAfter(before.plusSeconds(79)));
        assertTrue(t3.isBefore(before.plusSeconds(82)));
    }

    @Test
    void calculateNextExecuteTime_cappedAtMaxDelay() {
        // retry 20 would be 10 * 2^20 = 10485760s, but capped at 3600s
        LocalDateTime before = LocalDateTime.now();
        LocalDateTime t = strategy.calculateNextExecuteTime(20);

        assertTrue(t.isAfter(before.plusSeconds(3599)));
        assertTrue(t.isBefore(before.plusSeconds(3602)));
    }
}

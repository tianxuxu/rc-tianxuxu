package com.rcTxx.notification.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component
public class RetryStrategy {

    private final long baseDelaySeconds;
    private final long maxDelaySeconds;

    public RetryStrategy(
            @Value("${notification.retry.base-delay-seconds:10}") long baseDelaySeconds,
            @Value("${notification.retry.max-delay-seconds:3600}") long maxDelaySeconds) {
        this.baseDelaySeconds = baseDelaySeconds;
        this.maxDelaySeconds = maxDelaySeconds;
    }

    public LocalDateTime calculateNextExecuteTime(int retryCount) {
        long delay = Math.min(baseDelaySeconds * (1L << retryCount), maxDelaySeconds);
        return LocalDateTime.now().plusSeconds(delay);
    }

    public boolean shouldRetry(int currentRetryCount, int maxRetries) {
        return currentRetryCount < maxRetries;
    }
}

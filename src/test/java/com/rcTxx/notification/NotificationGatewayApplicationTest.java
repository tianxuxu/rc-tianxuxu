package com.rcTxx.notification;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

@SpringBootTest
@TestPropertySource(properties = {"mock.enabled=true", "mock.port=9092"})
class NotificationGatewayApplicationTest {

    @Test
    void contextLoads() {
    }
}

package com.notification.api;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
        "bootstrap.connection-validation.enabled=false",
        "spring.mongodb.auto-index-creation=false",
        "logging.structured.format.console="
})
class NotificationApiServiceApplicationTests {

    @Test
    void contextLoads() {
    }
}

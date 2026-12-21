package com.audit.service;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
        "spring.mongodb.auto-index-creation=false",
        "logging.structured.format.console="
})
class AuditServiceApplicationTests {

    @Test
    void contextLoads() {
    }
}

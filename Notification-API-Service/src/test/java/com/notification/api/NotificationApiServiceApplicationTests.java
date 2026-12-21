package com.notification.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import com.notification.api.filters.NotificationAuthFilter;

@SpringBootTest(properties = {
        "bootstrap.connection-validation.enabled=false",
        "spring.mongodb.auto-index-creation=false",
        "logging.structured.format.console="
})
class NotificationApiServiceApplicationTests {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private NotificationAuthFilter notificationAuthFilter;

    @Test
    void contextLoads() {
    }

    @Test
    void openApiDocsAreAccessibleWithoutTenantHeader() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(notificationAuthFilter)
                .build();

        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("Notification API Service"))
                .andExpect(jsonPath("$.components.securitySchemes.TenantIdHeader.name").value("x-tenant-id"));
    }
}

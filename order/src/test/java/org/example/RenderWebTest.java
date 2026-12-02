package org.example;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@Testcontainers
@SpringBootTest(properties = "app.frontend-url=https://portfolio.example")
class RenderWebTest {
    @Container
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:18-alpine");
    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "create-drop");
    }
    @Autowired WebApplicationContext context;
    private MockMvc mvc() { return MockMvcBuilders.webAppContextSetup(context).build(); }

    @Test
    void publicHealthEndpointWorks() throws Exception {
        mvc().perform(get("/health")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("UP"));
    }
    @Test
    void allowsFrontendPreflightWithAuthorization() throws Exception {
        mvc().perform(options("/api/users/1/cart")
                .header("Origin", "https://portfolio.example")
                .header("Access-Control-Request-Method", "GET")
                .header("Access-Control-Request-Headers", "authorization"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "https://portfolio.example"))
                .andExpect(header().string("Access-Control-Allow-Credentials", "true"));
    }
    @Test
    void rejectsUnconfiguredOrigin() throws Exception {
        mvc().perform(options("/api/users/1/cart")
                .header("Origin", "https://untrusted.example")
                .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isForbidden());
    }
    @Test
    void anonymousVisitorsCannotAdministerOrders() throws Exception {
        mvc().perform(get("/api/admin/orders")).andExpect(status().isUnauthorized());
        mvc().perform(put("/api/admin/orders/1/status").param("status", "DELIVERED"))
                .andExpect(status().isUnauthorized());
        mvc().perform(delete("/api/admin/orders/1")).andExpect(status().isUnauthorized());
    }}


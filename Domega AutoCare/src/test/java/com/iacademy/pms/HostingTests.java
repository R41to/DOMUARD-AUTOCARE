package com.iacademy.pms;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import com.iacademy.pms.config.ProductionSafetyCheck;
import com.iacademy.pms.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** A fresh online install: demo accounts off, first admin created from ADMIN_EMAIL / ADMIN_PASSWORD. */
@SpringBootTest(properties = {"app.demo.enabled=false", "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.admin.email=Owner@Domega.test", "app.admin.password=FirstAdmin123", "app.admin.first-name=Eduard"})
@AutoConfigureMockMvc
class HostingTests {
    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) throws IOException {
        Path file = Files.createTempFile("pms-hosting-", ".db");
        file.toFile().deleteOnExit();
        registry.add("spring.datasource.url", () -> "jdbc:sqlite:" + file + "?foreign_keys=on");
    }

    @Autowired MockMvc mvc;
    @Autowired UserRepository users;

    @Test void firstAdminIsCreatedAndCanSignIn() throws Exception {
        assertThat(users.findByEmail("admin@pms.test")).isEmpty(); // no demo accounts
        var login = mvc.perform(MockMvcRequestBuilders.post("/api/auth/login").contentType("application/json")
                        .content("{\"email\":\"owner@domega.test\",\"password\":\"FirstAdmin123\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String token = com.jayway.jsonpath.JsonPath.read(login, "$.token");
        mvc.perform(MockMvcRequestBuilders.get("/api/admin/users").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].fullName").value("Eduard Owner"));
    }

    @Test void productionModeRejectsUnsafeSettings() {
        String classroom = ProductionSafetyCheck.CLASSROOM_SECRET;
        String strong = "q3Vb7M1pYfJ0k8xZ2sT6wN4rC9uE5hL1aD3gK7mP0oQ2iR8vB6nX4yW1cS5tF9jH"; // 48 bytes
        assertThat(ProductionSafetyCheck.problems(false, classroom, true)).isEmpty();
        assertThat(ProductionSafetyCheck.problems(true, classroom, false))
                .anyMatch(p -> p.contains("JWT_SECRET"));
        assertThat(ProductionSafetyCheck.problems(true, "c2hvcnQ=", false))
                .anyMatch(p -> p.contains("32 bytes"));
        assertThat(ProductionSafetyCheck.problems(true, strong, true))
                .anyMatch(p -> p.contains("APP_DEMO_ENABLED"));
        assertThat(ProductionSafetyCheck.problems(true, strong, false)).isEmpty();
    }
}

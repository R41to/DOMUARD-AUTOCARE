package com.iacademy.pms;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import com.iacademy.pms.entity.Authority;
import com.iacademy.pms.entity.User;
import com.iacademy.pms.repository.*;
import com.iacademy.pms.service.JwtService;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/** Boots the real app against a throw-away SQLite file and gives each test a clean slate. */
@SpringBootTest(properties = {"app.demo.enabled=false", "spring.jpa.hibernate.ddl-auto=create-drop"})
@AutoConfigureMockMvc
abstract class AbstractApiTest {
    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) throws IOException {
        Path file = Files.createTempFile("pms-test-", ".db");
        file.toFile().deleteOnExit();
        registry.add("spring.datasource.url", () -> "jdbc:sqlite:" + file + "?foreign_keys=on");
    }

    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired CustomerRepository customers;
    @Autowired VehicleRepository vehicles;
    @Autowired MechanicRepository mechanics;
    @Autowired ServicePackageRepository packages;
    @Autowired AppointmentRepository appointments;
    @Autowired InspectionResultRepository inspections;
    @Autowired MaintenanceProcedureRepository procedures;
    @Autowired PaymentRepository payments;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired JwtService jwt;

    User admin, staff, plain;
    String adminToken, staffToken, plainToken;

    @BeforeEach
    void resetData() {
        SecurityContextHolder.clearContext();
        payments.deleteAll(); procedures.deleteAll(); inspections.deleteAll(); appointments.deleteAll();
        vehicles.deleteAll(); customers.deleteAll(); mechanics.deleteAll(); users.deleteAll();
        admin = user("admin@pms.test", "ROLE_USER", "ROLE_STAFF", "ROLE_ADMIN");
        staff = user("staff@pms.test", "ROLE_USER", "ROLE_STAFF");
        plain = user("plain@pms.test", "ROLE_USER");
        adminToken = bearer(admin); staffToken = bearer(staff); plainToken = bearer(plain);
    }

    User user(String email, String... roles) {
        User u = new User();
        u.setFirstName("Test"); u.setLastName("User"); u.setEmail(email);
        u.setPassword(passwordEncoder.encode("Password123!"));
        List<Authority> list = new ArrayList<>();
        for (String r : roles) list.add(new Authority(r));
        u.setAuthorities(list);
        return users.save(u);
    }

    String bearer(User u) { return "Bearer " + jwt.generateToken(Map.of(), u); }

    ResultActions doGet(String url, String token) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.get(url).header("Authorization", token));
    }
    ResultActions doPost(String url, String token, String body) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.post(url).header("Authorization", token)
                .contentType("application/json").content(body));
    }
    ResultActions doPut(String url, String token, String body) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.put(url).header("Authorization", token)
                .contentType("application/json").content(body));
    }
    ResultActions doDelete(String url, String token) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.delete(url).header("Authorization", token));
    }

    String body(ResultActions r) throws Exception { return r.andReturn().getResponse().getContentAsString(); }
    long idOf(ResultActions r) throws Exception { return ((Number) JsonPath.read(body(r), "$.id")).longValue(); }

    /** Tomorrow at the given hour, so "not in the past" always holds. */
    LocalDateTime tomorrowAt(int hour) { return LocalDateTime.now().plusDays(1).withHour(hour).withMinute(0).withSecond(0).withNano(0); }
}

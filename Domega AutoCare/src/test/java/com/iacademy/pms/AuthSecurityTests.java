package com.iacademy.pms;

import java.util.Date;
import java.util.List;
import com.iacademy.pms.entity.Authority;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AuthSecurityTests extends AbstractApiTest {
    @Value("${spring.jwt.secret}") String secret;

    @Test void loginReturnsTokenAndProfileHidesPassword() throws Exception {
        var login = mvc.perform(MockMvcRequestBuilders.post("/api/auth/login").contentType("application/json")
                .content("{\"email\":\"STAFF@pms.test\",\"password\":\"Password123!\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.token").isNotEmpty());
        String token = com.jayway.jsonpath.JsonPath.read(body(login), "$.token");
        doGet("/api/users/me", "Bearer " + token).andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("staff@pms.test"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test void wrongPasswordIs401() throws Exception {
        mvc.perform(MockMvcRequestBuilders.post("/api/auth/login").contentType("application/json")
                .content("{\"email\":\"staff@pms.test\",\"password\":\"Wrong123!\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test void registrationCreatesPlainUserWithoutShopAccess() throws Exception {
        mvc.perform(MockMvcRequestBuilders.post("/api/auth/register").contentType("application/json").content("""
                {"firstName":"New","lastName":"Person","email":"New@pms.test","password":"Password123!",
                 "authorities":[{"authority":"ROLE_ADMIN"}]}""")).andExpect(status().isCreated());
        var created = users.findByEmail("new@pms.test").orElseThrow();
        assertThat(created.getAuthorities()).extracting(a -> a.getAuthority()).containsExactly("ROLE_USER");
        assertThat(created.getPassword()).isNotEqualTo("Password123!");
        doGet("/api/customers", bearer(created)).andExpect(status().isForbidden());
        mvc.perform(MockMvcRequestBuilders.post("/api/auth/register").contentType("application/json").content("""
                {"firstName":"New","lastName":"Person","email":"new@pms.test","password":"Password123!"}"""))
                .andExpect(status().isConflict());
    }

    @Test void missingMalformedExpiredAndTamperedTokensAre401() throws Exception {
        mvc.perform(MockMvcRequestBuilders.get("/api/customers")).andExpect(status().isUnauthorized());
        for (String header : List.of("Bearer garbage", "Bearer ", "Basic abc", staffToken + "broken")) {
            mvc.perform(MockMvcRequestBuilders.get("/api/customers").header("Authorization", header))
                    .andExpect(status().isUnauthorized());
        }
        String expired = Jwts.builder().issuer("iacademy-pms").subject(staff.getEmail())
                .claim("version", 0).claim("uid", staff.getId())
                .expiration(new Date(System.currentTimeMillis() - 60000))
                .signWith(Keys.hmacShaKeyFor(Decoders.BASE64.decode(secret))).compact();
        doGet("/api/customers", "Bearer " + expired).andExpect(status().isUnauthorized());
    }

    @Test void rolesGateTheRoutes() throws Exception {
        // plain registered user: no shop data at all
        for (String url : List.of("/api/customers", "/api/vehicles", "/api/appointments", "/api/packages", "/api/mechanics"))
            doGet(url, plainToken).andExpect(status().isForbidden());
        // staff: shop data yes, owner-only no
        doGet("/api/customers", staffToken).andExpect(status().isOk());
        doGet("/api/packages", staffToken).andExpect(status().isOk());
        doGet("/api/admin/users", staffToken).andExpect(status().isForbidden());
        doPost("/api/mechanics", staffToken, "{\"firstName\":\"A\",\"lastName\":\"B\"}").andExpect(status().isForbidden());
        doPut("/api/packages/1", staffToken, "{}").andExpect(status().isForbidden());
        doDelete("/api/customers/1", staffToken).andExpect(status().isForbidden());
        // admin
        doGet("/api/admin/users", adminToken).andExpect(status().isOk());
    }

    @Test void rolesComeFromTheDatabaseNotTheToken() throws Exception {
        doGet("/api/customers", staffToken).andExpect(status().isOk());
        staff.setAuthorities(new java.util.ArrayList<>(List.of(new Authority("ROLE_USER"))));
        users.save(staff);
        doGet("/api/customers", staffToken).andExpect(status().isForbidden());
    }

    @Test void adminCanGrantStaffAccessAndOldTokensStopWorking() throws Exception {
        doGet("/api/customers", plainToken).andExpect(status().isForbidden());
        doPut("/api/admin/users/" + plain.getId() + "/role/staff", adminToken, "")
                .andExpect(status().isOk());
        doPut("/api/admin/users/" + plain.getId() + "/role/staff", adminToken, "").andExpect(status().isConflict());
        doGet("/api/customers", plainToken).andExpect(status().isUnauthorized()); // must log in again
        doGet("/api/customers", bearer(users.findById(plain.getId()).orElseThrow())).andExpect(status().isOk());
    }

    @Test void adminCannotDeleteAdminButCanDeleteStaff() throws Exception {
        doDelete("/api/admin/users/" + admin.getId(), adminToken).andExpect(status().isConflict());
        doDelete("/api/admin/users/" + staff.getId(), adminToken).andExpect(status().isNoContent());
        assertThat(users.findById(staff.getId())).isEmpty();
    }

    @Test void profileUpdateChangesOnlyNames() throws Exception {
        doPut("/api/users/me", staffToken, "{\"firstName\":\"  Front \",\"lastName\":\"Desk\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.fullName").value("Front Desk"));
        assertThat(users.findById(staff.getId()).orElseThrow().getEmail()).isEqualTo("staff@pms.test");
    }

    @Test void changingPasswordInvalidatesTokens() throws Exception {
        doPut("/api/users/me/password", staffToken, """
                {"oldPassword":"Password123!","newPassword":"NewPassword123!","newPassword2":"NewPassword123!"}""")
                .andExpect(status().isNoContent());
        doGet("/api/users/me", staffToken).andExpect(status().isUnauthorized());
    }

    @Test void swaggerIsPublicAndDescribesThePmsApi() throws Exception {
        mvc.perform(MockMvcRequestBuilders.get("/v3/api-docs")).andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/appointments']").exists())
                .andExpect(jsonPath("$.paths['/api/payments/{paymentId}/receipt']").exists())
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth").exists());
    }

    @Test void localFrontendCorsPreflightWorks() throws Exception {
        mvc.perform(MockMvcRequestBuilders.options("/api/customers").header("Origin", "http://localhost:3000")
                .header("Access-Control-Request-Method", "GET").header("Access-Control-Request-Headers", "Authorization"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:3000"));
    }
}

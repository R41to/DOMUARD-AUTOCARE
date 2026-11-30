package com.iacademy.pms;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** The public website and its read-only API work without a token; staff data stays locked. */
class PublicSiteTests extends AbstractApiTest {

    @Test void homePageAndAssetsArePublic() throws Exception {
        mvc.perform(MockMvcRequestBuilders.get("/index.html")).andExpect(status().isOk());
        mvc.perform(MockMvcRequestBuilders.get("/css/theme.css")).andExpect(status().isOk());
        mvc.perform(MockMvcRequestBuilders.get("/css/home.css")).andExpect(status().isOk());
        mvc.perform(MockMvcRequestBuilders.get("/js/home.js")).andExpect(status().isOk());
    }

    @Test void staffAppFilesArePublicButItsDataIsNot() throws Exception {
        mvc.perform(MockMvcRequestBuilders.get("/app")).andExpect(status().isFound())
                .andExpect(header().string("Location", "/app/index.html"));
        mvc.perform(MockMvcRequestBuilders.get("/app/index.html")).andExpect(status().isOk());
        mvc.perform(MockMvcRequestBuilders.get("/app/js/main.js")).andExpect(status().isOk());
        mvc.perform(MockMvcRequestBuilders.get("/vendor/bootstrap/bootstrap.min.css")).andExpect(status().isOk());
        mvc.perform(MockMvcRequestBuilders.get("/api/appointments")).andExpect(status().isUnauthorized());
    }

    @Test void publicPackagesNeedNoToken() throws Exception {
        mvc.perform(MockMvcRequestBuilders.get("/api/public/packages"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].tier").value("BASIC"));
        mvc.perform(MockMvcRequestBuilders.get("/api/public/site-info"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").exists());
    }

    @Test void publicRoutesDoNotOpenStaffRoutes() throws Exception {
        mvc.perform(MockMvcRequestBuilders.get("/api/packages")).andExpect(status().isUnauthorized());
        mvc.perform(MockMvcRequestBuilders.get("/api/customers")).andExpect(status().isUnauthorized());
        mvc.perform(MockMvcRequestBuilders.post("/api/public/packages")).andExpect(status().isUnauthorized());
    }
}

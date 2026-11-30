package com.iacademy.pms;

import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicInteger;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** The website's "Get me on the lift" form creates a real appointment, safely. */
@TestPropertySource(properties = "app.booking.rate-limit-per-hour=3")
class OnlineBookingTests extends AbstractApiTest {
    private static final AtomicInteger ip = new AtomicInteger(1);

    String when(int days) { return LocalDateTime.now().plusDays(days).withHour(9).withMinute(0).withSecond(0).withNano(0).toString(); }

    long basic() { return packages.findAll().stream().filter(p -> p.getTier().name().equals("BASIC")).findFirst().orElseThrow().getId(); }

    String body(String phone, String plate, String scheduledAt, String website) {
        return """
            {"firstName":"Rosa","lastName":"Lim","phone":"%s","email":"rosa@example.com","plateNumber":"%s",
             "make":"Mitsubishi","model":"Mirage","year":2021,"fuelType":"GASOLINE","transmission":"CVT",
             "odometerKm":15000,"packageId":%d,"scheduledAt":"%s","notes":"Aircon smells","website":%s}"""
            .formatted(phone, plate, basic(), scheduledAt, website == null ? "null" : "\"" + website + "\"");
    }

    ResultActions book(String json, String fromIp) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.post("/api/public/bookings").contentType("application/json").content(json)
                .with(r -> { r.setRemoteAddr(fromIp); return r; }));
    }

    String freshIp() { return "10.0.0." + ip.getAndIncrement(); }

    @Test void newCustomerBookingCreatesCustomerVehicleAndAppointment() throws Exception {
        String res = book(body("0917 555 1234", "nbk 1001", when(2), null), freshIp())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.packageName").value("Basic PMS"))
                .andExpect(jsonPath("$.plateNumber").value("NBK1001"))
                .andReturn().getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(res, "$.reference")).longValue();
        doGet("/api/appointments/" + id, staffToken).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SCHEDULED"))
                .andExpect(jsonPath("$.createdBy").value("website"))
                .andExpect(jsonPath("$.customerName").value("Rosa Lim"))
                .andExpect(jsonPath("$.mechanicId").doesNotExist())
                .andExpect(jsonPath("$.notes").value("Booked online: Aircon smells"));
        assertThat(customers.count()).isEqualTo(1);
        assertThat(vehicles.count()).isEqualTo(1);
    }

    @Test void returningCustomerIsMatchedByPhoneDigitsAndCar() throws Exception {
        book(body("0917 555 1234", "NBK-1001", when(2), null), freshIp()).andExpect(status().isCreated());
        book(body("09175551234", "nbk1001", when(40), null), freshIp()).andExpect(status().isCreated());
        assertThat(customers.count()).isEqualTo(1);
        assertThat(vehicles.count()).isEqualTo(1);
        assertThat(appointments.count()).isEqualTo(2);
    }

    @Test void someoneElsesPlateIsRefusedWithoutSayingWhose() throws Exception {
        book(body("0917 555 1234", "NBK1001", when(2), null), freshIp()).andExpect(status().isCreated());
        book(body("0918 000 0000", "NBK1001", when(5), null), freshIp())
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("Rosa"))));
        assertThat(appointments.count()).isEqualTo(1);
    }

    @Test void badInputIsRejectedWithFieldErrors() throws Exception {
        book("{\"firstName\":\"\",\"phone\":\"abc\"}", freshIp())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.firstName").exists())
                .andExpect(jsonPath("$.fieldErrors.phone").exists())
                .andExpect(jsonPath("$.fieldErrors.plateNumber").exists());
        book(body("0917 555 1234", "NBK1001", LocalDateTime.now().minusDays(1).toString(), null), freshIp())
                .andExpect(status().isBadRequest());
        book(body("0917 555 1234", "NBK1001", when(200), null), freshIp())
                .andExpect(status().isBadRequest());
        assertThat(appointments.count()).isZero();
    }

    @Test void spamBotsFillingTheHiddenFieldAreRejected() throws Exception {
        book(body("0917 555 1234", "NBK1001", when(2), "http://spam.example"), freshIp()).andExpect(status().isBadRequest());
        assertThat(customers.count()).isZero();
    }

    @Test void bookingsAreRateLimitedPerVisitor() throws Exception {
        String same = freshIp();
        book(body("0917 000 0001", "RL0001", when(2), null), same).andExpect(status().isCreated());
        book(body("0917 000 0002", "RL0002", when(2), null), same).andExpect(status().isCreated());
        book(body("0917 000 0003", "RL0003", when(2), null), same).andExpect(status().isCreated());
        book(body("0917 000 0004", "RL0004", when(2), null), same).andExpect(status().isTooManyRequests());
        book(body("0917 000 0004", "RL0004", when(2), null), freshIp()).andExpect(status().isCreated());
    }

    @Test void bookingNeedsNoTokenButOtherPublicWritesStayClosed() throws Exception {
        mvc.perform(MockMvcRequestBuilders.post("/api/public/packages").contentType("application/json").content("{}"))
                .andExpect(status().isUnauthorized());
    }
}

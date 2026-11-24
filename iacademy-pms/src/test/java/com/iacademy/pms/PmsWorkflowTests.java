package com.iacademy.pms;

import java.time.LocalDateTime;
import java.util.List;
import com.iacademy.pms.entity.*;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class PmsWorkflowTests extends AbstractApiTest {

    // ---------- catalogue ----------
    @Test void threePackagesAreSeededWithCumulativeItems() throws Exception {
        doGet("/api/packages", staffToken).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].tier").value("BASIC")).andExpect(jsonPath("$[0].itemCount").value(11))
                .andExpect(jsonPath("$[1].tier").value("STANDARD")).andExpect(jsonPath("$[1].itemCount").value(22))
                .andExpect(jsonPath("$[2].tier").value("FULL")).andExpect(jsonPath("$[2].itemCount").value(35));
        doGet("/api/packages/" + packageId(PackageTier.FULL) + "/items", staffToken)
                .andExpect(jsonPath("$.length()").value(35));
    }

    @Test void adminCanChangeAPackagePrice() throws Exception {
        long id = packageId(PackageTier.BASIC);
        doPut("/api/packages/" + id, adminToken, """
                {"name":"Basic PMS","description":"Updated","price":1799.99,"intervalKm":5000,
                 "intervalMonths":6,"durationMinutes":60,"active":true}""")
                .andExpect(status().isOk()).andExpect(jsonPath("$.price").value(1799.99));
        doPut("/api/packages/" + id, adminToken, """
                {"name":"Basic PMS","description":"Oil change and essential safety checks.","price":1500.00,
                 "intervalKm":5000,"intervalMonths":6,"durationMinutes":60,"active":true}""")
                .andExpect(status().isOk());
        doPut("/api/packages/" + id, adminToken, """
                {"name":"Basic PMS","price":-5,"intervalKm":5000,"intervalMonths":6,"durationMinutes":60,"active":true}""")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.price").exists());
    }

    // ---------- the whole job, from booking to receipt ----------
    @Test void fullBasicPmsFromBookingToReceipt() throws Exception {
        long customerId = createCustomer();
        long vehicleId = createVehicle(customerId, "abc 1234", 40000);
        long mechanicId = createMechanic("Juan", "Dela Cruz");
        long basic = packageId(PackageTier.BASIC);

        long appt = idOf(doPost("/api/appointments", staffToken, appointmentJson(vehicleId, basic, mechanicId, tomorrowAt(9)))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("SCHEDULED"))
                .andExpect(jsonPath("$.quotedPrice").value(1500.0))
                .andExpect(jsonPath("$.plateNumber").value("ABC1234"))
                .andExpect(jsonPath("$.mechanicName").value("Juan Dela Cruz")));

        // check-in generates the checklist from the Basic package (11 items, all pending)
        doPost("/api/appointments/" + appt + "/start", staffToken, "{\"odometerKm\":41000}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("IN_PROGRESS"));
        var checklist = doGet("/api/appointments/" + appt + "/checklist", staffToken)
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(11))
                .andExpect(jsonPath("$[0].status").value("PENDING"));
        List<Number> itemIds = JsonPath.read(body(checklist), "$[*].id");

        // cannot finish while items are pending
        doPost("/api/appointments/" + appt + "/complete", staffToken, "").andExpect(status().isConflict());

        // inspect every component; one needs replacement
        StringBuilder bulk = new StringBuilder("{\"results\":[");
        for (int i = 0; i < itemIds.size(); i++) {
            if (i > 0) bulk.append(',');
            String status = i == 7 ? "NEEDS_REPLACEMENT" : "GOOD"; // 8th item = brake pad inspection
            bulk.append("{\"resultId\":").append(itemIds.get(i).longValue()).append(",\"status\":\"").append(status).append("\"")
                .append(i == 7 ? ",\"remarks\":\"Pads at 1mm\"" : "").append('}');
        }
        bulk.append("]}");
        doPut("/api/appointments/" + appt + "/checklist", staffToken, bulk.toString())
                .andExpect(status().isOk()).andExpect(jsonPath("$[7].itemName").value("Brake pad inspection"))
                .andExpect(jsonPath("$[7].status").value("NEEDS_REPLACEMENT"));

        // procedures performed, one with an extra charge for parts
        doPost("/api/appointments/" + appt + "/procedures", staffToken,
                "{\"description\":\"Replaced engine oil (4L 5W-30) and oil filter\"}").andExpect(status().isCreated());
        doPost("/api/appointments/" + appt + "/procedures", staffToken,
                "{\"description\":\"Replaced front brake pads\",\"additionalCost\":250.50}").andExpect(status().isCreated());

        doPost("/api/appointments/" + appt + "/complete", staffToken, "")
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.billing.total").value(1750.5))
                .andExpect(jsonPath("$.billing.paymentStatus").value("UNPAID"));
        // finished work can no longer be edited
        doPost("/api/appointments/" + appt + "/procedures", staffToken, "{\"description\":\"late addition\"}")
                .andExpect(status().isConflict());

        // partial payment, then too much, then the rest
        long first = idOf(doPost("/api/appointments/" + appt + "/payments", staffToken,
                "{\"amount\":1000,\"method\":\"GCASH\",\"reference\":\"GC-123\"}")
                .andExpect(status().isCreated()).andExpect(jsonPath("$.receiptNumber").value(org.hamcrest.Matchers.startsWith("RCPT-")))
                .andExpect(jsonPath("$.billing.paymentStatus").value("PARTIAL"))
                .andExpect(jsonPath("$.billing.balance").value(750.5)));
        doPost("/api/appointments/" + appt + "/payments", staffToken, "{\"amount\":800,\"method\":\"CASH\"}")
                .andExpect(status().isBadRequest());
        doPost("/api/appointments/" + appt + "/payments", staffToken, "{\"amount\":750.50,\"method\":\"CASH\"}")
                .andExpect(status().isCreated()).andExpect(jsonPath("$.billing.paymentStatus").value("PAID"));
        doPost("/api/appointments/" + appt + "/payments", staffToken, "{\"amount\":1,\"method\":\"CASH\"}")
                .andExpect(status().isConflict());

        // the first receipt shows the account as it stood at that payment
        doGet("/api/payments/" + first + "/receipt", staffToken).andExpect(status().isOk())
                .andExpect(jsonPath("$.customerName").value("Ana Garcia"))
                .andExpect(jsonPath("$.plateNumber").value("ABC1234"))
                .andExpect(jsonPath("$.lines.length()").value(2))
                .andExpect(jsonPath("$.total").value(1750.5))
                .andExpect(jsonPath("$.amountPaid").value(1000.0))
                .andExpect(jsonPath("$.balance").value(750.5))
                .andExpect(jsonPath("$.paymentStatus").value("PARTIAL"));

        // history and odometer
        doGet("/api/vehicles/" + vehicleId + "/history", staffToken).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].packageTier").value("BASIC"))
                .andExpect(jsonPath("$[0].goodCount").value(10))
                .andExpect(jsonPath("$[0].needsReplacementCount").value(1))
                .andExpect(jsonPath("$[0].findings[0]").value("Brake pad inspection - NEEDS_REPLACEMENT: Pads at 1mm"))
                .andExpect(jsonPath("$[0].proceduresPerformed.length()").value(2))
                .andExpect(jsonPath("$[0].paymentStatus").value("PAID"));
        doGet("/api/vehicles/" + vehicleId, staffToken).andExpect(jsonPath("$.odometerKm").value(41000));
        doGet("/api/vehicles/" + vehicleId + "/pms-schedule", staffToken).andExpect(status().isOk())
                .andExpect(jsonPath("$.tiers.length()").value(3))
                .andExpect(jsonPath("$.tiers[0].nextDueOdometerKm").value(46000))
                .andExpect(jsonPath("$.tiers[0].status").value("OK"));
    }

    @Test void standardAndFullGenerateTheirLargerChecklists() throws Exception {
        long vehicleId = createVehicle(createCustomer(), "XYZ9876", 1000);
        long mechanicId = createMechanic("Pedro", "Santos");
        for (var entry : List.of(java.util.Map.entry(PackageTier.STANDARD, 22), java.util.Map.entry(PackageTier.FULL, 35))) {
            long appt = idOf(doPost("/api/appointments", staffToken,
                    appointmentJson(vehicleId, packageId(entry.getKey()), mechanicId, tomorrowAt(entry.getValue() == 22 ? 8 : 14)))
                    .andExpect(status().isCreated()));
            doPost("/api/appointments/" + appt + "/start", staffToken, "{\"odometerKm\":1000}").andExpect(status().isOk());
            doGet("/api/appointments/" + appt + "/checklist", staffToken)
                    .andExpect(jsonPath("$.length()").value(entry.getValue()));
            doPost("/api/appointments/" + appt + "/cancel", staffToken, "{\"reason\":\"test\"}")
                    .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CANCELLED"));
        }
    }

    // ---------- rules ----------
    @Test void mechanicAndVehicleCannotBeDoubleBooked() throws Exception {
        long v1 = createVehicle(createCustomer(), "AAA1111", 0);
        long v2 = createVehicle(createCustomer(), "BBB2222", 0);
        long m = createMechanic("Juan", "Dela Cruz");
        long basic = packageId(PackageTier.BASIC); // 60 minutes
        doPost("/api/appointments", staffToken, appointmentJson(v1, basic, m, tomorrowAt(9))).andExpect(status().isCreated());
        // same mechanic, overlapping time
        doPost("/api/appointments", staffToken, appointmentJson(v2, basic, m, tomorrowAt(9).plusMinutes(30)))
                .andExpect(status().isConflict());
        // same vehicle, overlapping time, no mechanic
        doPost("/api/appointments", staffToken, appointmentJson(v1, basic, null, tomorrowAt(9).plusMinutes(15)))
                .andExpect(status().isConflict());
        // back-to-back is fine
        doPost("/api/appointments", staffToken, appointmentJson(v2, basic, m, tomorrowAt(10))).andExpect(status().isCreated());
    }

    @Test void appointmentsCannotBeBookedInThePast() throws Exception {
        long v = createVehicle(createCustomer(), "PAST123", 0);
        doPost("/api/appointments", staffToken,
                appointmentJson(v, packageId(PackageTier.BASIC), null, LocalDateTime.now().minusDays(2)))
                .andExpect(status().isBadRequest());
    }

    @Test void startRequiresMechanicAndSaneOdometer() throws Exception {
        long v = createVehicle(createCustomer(), "ODO1234", 50000);
        long basic = packageId(PackageTier.BASIC);
        long appt = idOf(doPost("/api/appointments", staffToken, appointmentJson(v, basic, null, tomorrowAt(9)))
                .andExpect(status().isCreated()));
        doPost("/api/appointments/" + appt + "/start", staffToken, "{\"odometerKm\":50000}").andExpect(status().isConflict());
        long m = createMechanic("Maria", "Reyes");
        doPut("/api/appointments/" + appt + "/mechanic", staffToken, "{\"mechanicId\":" + m + "}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.mechanicName").value("Maria Reyes"));
        doPost("/api/appointments/" + appt + "/start", staffToken, "{\"odometerKm\":49000}").andExpect(status().isBadRequest());
        doPost("/api/appointments/" + appt + "/start", staffToken, "{}").andExpect(status().isBadRequest());
        doPost("/api/appointments/" + appt + "/start", staffToken, "{\"odometerKm\":50010}").andExpect(status().isOk());
    }

    @Test void paymentsNeedACompletedService() throws Exception {
        long v = createVehicle(createCustomer(), "PAY1234", 0);
        long appt = idOf(doPost("/api/appointments", staffToken,
                appointmentJson(v, packageId(PackageTier.BASIC), null, tomorrowAt(9))).andExpect(status().isCreated()));
        doPost("/api/appointments/" + appt + "/payments", staffToken, "{\"amount\":100,\"method\":\"CASH\"}")
                .andExpect(status().isConflict());
        doPost("/api/appointments/" + appt + "/payments", staffToken, "{\"amount\":0,\"method\":\"CASH\"}")
                .andExpect(status().isBadRequest());
    }

    @Test void priceIsLockedInAtBooking() throws Exception {
        long v = createVehicle(createCustomer(), "LOCK123", 0);
        long basic = packageId(PackageTier.BASIC);
        long appt = idOf(doPost("/api/appointments", staffToken, appointmentJson(v, basic, null, tomorrowAt(9)))
                .andExpect(status().isCreated()));
        try {
            doPut("/api/packages/" + basic, adminToken, """
                    {"name":"Basic PMS","price":2000,"intervalKm":5000,"intervalMonths":6,"durationMinutes":60,"active":true}""")
                    .andExpect(status().isOk());
            doGet("/api/appointments/" + appt, staffToken).andExpect(jsonPath("$.quotedPrice").value(1500.0));
        } finally {
            doPut("/api/packages/" + basic, adminToken, """
                    {"name":"Basic PMS","description":"Oil change and essential safety checks.","price":1500.00,
                     "intervalKm":5000,"intervalMonths":6,"durationMinutes":60,"active":true}""");
        }
    }

    @Test void customersAndVehiclesAreProtectedFromBadData() throws Exception {
        long customerId = createCustomer();
        createVehicle(customerId, "DUP1234", 0);
        // duplicate plate, however it is typed
        doPost("/api/vehicles", staffToken, vehicleJson(customerId, "dup-1234", 0)).andExpect(status().isConflict());
        // validation
        doPost("/api/customers", staffToken, "{\"firstName\":\"\",\"lastName\":\"X\",\"phone\":\"abc\"}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors.firstName").exists())
                .andExpect(jsonPath("$.fieldErrors.phone").exists());
        // cannot delete a customer who still has a vehicle
        doDelete("/api/customers/" + customerId, adminToken).andExpect(status().isConflict());
        // search
        doGet("/api/customers?q=garc", staffToken).andExpect(jsonPath("$.length()").value(1));
        doGet("/api/customers?q=nobody", staffToken).andExpect(jsonPath("$.length()").value(0));
        doGet("/api/vehicles?q=dup", staffToken).andExpect(jsonPath("$.length()").value(1));
        doGet("/api/customers/" + customerId + "/vehicles", staffToken).andExpect(jsonPath("$.length()").value(1));
        doGet("/api/customers/999999", staffToken).andExpect(status().isNotFound());
    }

    @Test void vehicleWithHistoryAndMechanicWithHistoryCannotBeDeleted() throws Exception {
        long customerId = createCustomer();
        long v = createVehicle(customerId, "DEL1234", 0);
        long m = createMechanic("Juan", "Dela Cruz");
        doPost("/api/appointments", staffToken, appointmentJson(v, packageId(PackageTier.BASIC), m, tomorrowAt(9)))
                .andExpect(status().isCreated());
        doDelete("/api/vehicles/" + v, adminToken).andExpect(status().isConflict());
        doDelete("/api/mechanics/" + m, adminToken).andExpect(status().isConflict());
        doPut("/api/mechanics/" + m, adminToken, "{\"firstName\":\"Juan\",\"lastName\":\"Dela Cruz\",\"active\":false}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.active").value(false));
    }

    // ---------- upcoming PMS schedule ----------
    @Test void overdueBasicPmsIsRecommended() throws Exception {
        long customerId = createCustomer();
        long vehicleId = createVehicle(customerId, "OLD1234", 31000);
        // a Basic PMS finished 7 months ago at 30,000 km, inserted directly so the date can be in the past
        Appointment past = new Appointment();
        past.setVehicle(vehicles.findById(vehicleId).orElseThrow());
        past.setServicePackage(packages.findByTier(PackageTier.BASIC).orElseThrow());
        past.setScheduledAt(LocalDateTime.now().minusMonths(7));
        past.setStartedAt(LocalDateTime.now().minusMonths(7));
        past.setCompletedAt(LocalDateTime.now().minusMonths(7));
        past.setStatus(AppointmentStatus.COMPLETED);
        past.setQuotedPrice(new java.math.BigDecimal("1500.00"));
        past.setOdometerKm(30000);
        appointments.save(past);

        doGet("/api/vehicles/" + vehicleId + "/pms-schedule", staffToken).andExpect(status().isOk())
                .andExpect(jsonPath("$.recommendedPackage").value("BASIC"))
                .andExpect(jsonPath("$.tiers[0].status").value("OVERDUE"))   // 6 months / 5,000 km
                .andExpect(jsonPath("$.tiers[0].nextDueOdometerKm").value(35000))
                .andExpect(jsonPath("$.tiers[1].status").value("OK"))        // Standard: 12 months / 10,000 km
                .andExpect(jsonPath("$.tiers[2].status").value("OK"));
    }

    @Test void neverServicedVehicleGetsBasicRecommendation() throws Exception {
        long vehicleId = createVehicle(createCustomer(), "NEW1234", 100);
        doGet("/api/vehicles/" + vehicleId + "/pms-schedule", staffToken).andExpect(status().isOk())
                .andExpect(jsonPath("$.recommendedPackage").value("BASIC"))
                .andExpect(jsonPath("$.tiers[0].status").value("NEVER_SERVICED"));
    }

    // ---------- helpers ----------
    long packageId(PackageTier tier) { return packages.findByTier(tier).orElseThrow().getId(); }

    long createCustomer() throws Exception {
        return idOf(doPost("/api/customers", staffToken, """
                {"firstName":"Ana","lastName":"Garcia","email":"Ana@Example.com","phone":"0920 123 4567","address":"Cebu City"}""")
                .andExpect(status().isCreated()));
    }

    String vehicleJson(long customerId, String plate, int odometer) {
        return "{\"customerId\":" + customerId + ",\"plateNumber\":\"" + plate + "\",\"make\":\"Toyota\",\"model\":\"Vios\","
                + "\"year\":2019,\"color\":\"White\",\"fuelType\":\"GASOLINE\",\"transmission\":\"AUTOMATIC\",\"odometerKm\":" + odometer + "}";
    }

    long createVehicle(long customerId, String plate, int odometer) throws Exception {
        return idOf(doPost("/api/vehicles", staffToken, vehicleJson(customerId, plate, odometer)).andExpect(status().isCreated()));
    }

    long createMechanic(String first, String last) throws Exception {
        return idOf(doPost("/api/mechanics", adminToken,
                "{\"firstName\":\"" + first + "\",\"lastName\":\"" + last + "\",\"phone\":\"09171234567\"}")
                .andExpect(status().isCreated()));
    }

    String appointmentJson(long vehicleId, long packageId, Long mechanicId, LocalDateTime when) {
        return "{\"vehicleId\":" + vehicleId + ",\"packageId\":" + packageId
                + (mechanicId == null ? "" : ",\"mechanicId\":" + mechanicId)
                + ",\"scheduledAt\":\"" + when + "\",\"notes\":\"Routine\"}";
    }
}

package com.iacademy.pms.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;
import com.iacademy.pms.entity.Customer;
import com.iacademy.pms.entity.Vehicle;
import com.iacademy.pms.repository.CustomerRepository;
import com.iacademy.pms.repository.VehicleRepository;
import com.iacademy.pms.request.AppointmentRequest;
import com.iacademy.pms.request.CustomerRequest;
import com.iacademy.pms.request.OnlineBookingRequest;
import com.iacademy.pms.request.VehicleRequest;
import com.iacademy.pms.response.AppointmentResponse;
import com.iacademy.pms.response.OnlineBookingResponse;
import com.iacademy.pms.util.Errors;
import com.iacademy.pms.util.Text;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Turns the website's booking form into a real appointment:
 * finds the customer by mobile number (or registers them), finds the vehicle by plate (or registers it),
 * then books it like staff would, marked as created by "website".
 */
@Service
public class OnlineBookingService {
    static final int MAX_DAYS_AHEAD = 90;

    private final CustomerRepository customers;
    private final VehicleRepository vehicles;
    private final CustomerService customerService;
    private final VehicleService vehicleService;
    private final AppointmentService appointments;
    private final Clock clock;

    public OnlineBookingService(CustomerRepository customers, VehicleRepository vehicles, CustomerService customerService,
                                VehicleService vehicleService, AppointmentService appointments, Clock clock) {
        this.customers = customers; this.vehicles = vehicles; this.customerService = customerService;
        this.vehicleService = vehicleService; this.appointments = appointments; this.clock = clock;
    }

    @Transactional
    public OnlineBookingResponse book(OnlineBookingRequest r) {
        if (Text.trimToNull(r.website()) != null) throw Errors.badRequest("Invalid booking");
        if (r.scheduledAt().isAfter(LocalDateTime.now(clock).plusDays(MAX_DAYS_AHEAD)))
            throw Errors.badRequest("Online bookings can be made up to " + MAX_DAYS_AHEAD + " days ahead");

        long customerId = findCustomerByPhone(r.phone())
                .map(Customer::getId)
                .orElseGet(() -> customerService.create(new CustomerRequest(
                        r.firstName(), r.lastName(), r.email(), r.phone(), null)).id());

        String plate = Text.plate(r.plateNumber());
        Optional<Vehicle> existing = vehicles.findByPlateNumber(plate);
        long vehicleId;
        if (existing.isPresent()) {
            // Never attach a booking to someone else's car, and don't say whose it is.
            if (!existing.get().getCustomer().getId().equals(customerId))
                throw Errors.conflict("We couldn't book this car online. Please call the shop and we'll sort it out.");
            vehicleId = existing.get().getId();
        } else {
            vehicleId = vehicleService.create(new VehicleRequest(customerId, plate, r.make(), r.model(), r.year(),
                    null, null, r.fuelType(), r.transmission(), r.odometerKm() == null ? 0 : r.odometerKm())).id();
        }

        String notes = "Booked online" + (Text.trimToNull(r.notes()) == null ? "" : ": " + r.notes().trim());
        if (notes.length() > 500) notes = notes.substring(0, 500);
        AppointmentResponse a = appointments.createOnline(
                new AppointmentRequest(vehicleId, r.packageId(), null, r.scheduledAt(), notes));
        return new OnlineBookingResponse(a.id(), a.packageName(), a.scheduledAt(), a.quotedPrice(), a.plateNumber());
    }

    /** Matches on digits only, so "0917 123 4567" and "09171234567" are the same customer. */
    private Optional<Customer> findCustomerByPhone(String phone) {
        String digits = phone.replaceAll("\\D", "");
        return customers.findAll().stream()
                .filter(c -> c.getPhone() != null && c.getPhone().replaceAll("\\D", "").equals(digits))
                .findFirst();
    }
}

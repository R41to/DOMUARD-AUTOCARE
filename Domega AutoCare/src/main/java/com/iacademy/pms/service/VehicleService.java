package com.iacademy.pms.service;

import java.util.List;
import java.util.Locale;
import com.iacademy.pms.entity.Vehicle;
import com.iacademy.pms.repository.AppointmentRepository;
import com.iacademy.pms.repository.VehicleRepository;
import com.iacademy.pms.request.VehicleRequest;
import com.iacademy.pms.response.VehicleResponse;
import com.iacademy.pms.util.Errors;
import com.iacademy.pms.util.PmsMapper;
import com.iacademy.pms.util.Text;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class VehicleService {
    private final VehicleRepository vehicles;
    private final CustomerService customers;
    private final AppointmentRepository appointments;

    public VehicleService(VehicleRepository vehicles, CustomerService customers, AppointmentRepository appointments) {
        this.vehicles = vehicles; this.customers = customers; this.appointments = appointments;
    }

    @Transactional(readOnly = true)
    public List<VehicleResponse> list(String q, Long customerId) {
        List<Vehicle> found;
        if (Text.trimToNull(q) != null) found = vehicles.search(Text.like(q));
        else if (customerId != null) found = vehicles.findByCustomerIdOrderByPlateNumberAsc(customerId);
        else found = vehicles.findAllByOrderByPlateNumberAsc();
        return found.stream()
                .filter(v -> customerId == null || v.getCustomer().getId().equals(customerId))
                .map(PmsMapper::vehicle).toList();
    }

    @Transactional(readOnly = true)
    public List<VehicleResponse> forCustomer(long customerId) {
        customers.require(customerId);
        return vehicles.findByCustomerIdOrderByPlateNumberAsc(customerId).stream().map(PmsMapper::vehicle).toList();
    }

    @Transactional(readOnly = true)
    public VehicleResponse get(long id) { return PmsMapper.vehicle(require(id)); }

    @Transactional
    public VehicleResponse create(VehicleRequest r) {
        String plate = Text.plate(r.plateNumber());
        String vin = vin(r);
        if (vehicles.existsByPlateNumber(plate)) throw Errors.conflict("A vehicle with plate " + plate + " is already registered");
        if (vin != null && vehicles.existsByVin(vin)) throw Errors.conflict("A vehicle with this VIN is already registered");
        Vehicle v = new Vehicle();
        v.setCustomer(customers.require(r.customerId()));
        apply(v, r, plate, vin);
        return PmsMapper.vehicle(vehicles.save(v));
    }

    @Transactional
    public VehicleResponse update(long id, VehicleRequest r) {
        Vehicle v = require(id);
        String plate = Text.plate(r.plateNumber());
        String vin = vin(r);
        if (vehicles.existsByPlateNumberAndIdNot(plate, id)) throw Errors.conflict("A vehicle with plate " + plate + " is already registered");
        if (vin != null && vehicles.existsByVinAndIdNot(vin, id)) throw Errors.conflict("A vehicle with this VIN is already registered");
        if (r.odometerKm() < v.getOdometerKm())
            throw Errors.badRequest("Odometer cannot go backwards (last reading: " + v.getOdometerKm() + " km)");
        v.setCustomer(customers.require(r.customerId())); // allows transferring ownership
        apply(v, r, plate, vin);
        return PmsMapper.vehicle(vehicles.save(v));
    }

    @Transactional
    public void delete(long id) {
        Vehicle v = require(id);
        if (appointments.existsByVehicleId(id))
            throw Errors.conflict("Vehicle has maintenance records and cannot be deleted");
        vehicles.delete(v);
    }

    public Vehicle require(long id) {
        return vehicles.findById(id).orElseThrow(() -> Errors.notFound("Vehicle"));
    }

    private String vin(VehicleRequest r) {
        String vin = Text.trimToNull(r.vin());
        return vin == null ? null : vin.toUpperCase(Locale.ROOT);
    }

    private void apply(Vehicle v, VehicleRequest r, String plate, String vin) {
        v.setPlateNumber(plate);
        v.setMake(r.make().trim());
        v.setModel(r.model().trim());
        v.setYear(r.year());
        v.setColor(Text.trimToNull(r.color()));
        v.setVin(vin);
        v.setFuelType(r.fuelType());
        v.setTransmission(r.transmission());
        v.setOdometerKm(r.odometerKm());
    }
}

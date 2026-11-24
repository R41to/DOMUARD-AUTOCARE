package com.iacademy.pms.service;

import java.util.List;
import com.iacademy.pms.entity.Customer;
import com.iacademy.pms.repository.CustomerRepository;
import com.iacademy.pms.repository.VehicleRepository;
import com.iacademy.pms.request.CustomerRequest;
import com.iacademy.pms.response.CustomerResponse;
import com.iacademy.pms.util.Errors;
import com.iacademy.pms.util.PmsMapper;
import com.iacademy.pms.util.Text;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CustomerService {
    private final CustomerRepository customers;
    private final VehicleRepository vehicles;

    public CustomerService(CustomerRepository customers, VehicleRepository vehicles) {
        this.customers = customers; this.vehicles = vehicles;
    }

    @Transactional(readOnly = true)
    public List<CustomerResponse> list(String q) {
        List<Customer> found = Text.trimToNull(q) == null
                ? customers.findAllByOrderByLastNameAscFirstNameAsc() : customers.search(Text.like(q));
        return found.stream().map(PmsMapper::customer).toList();
    }

    @Transactional(readOnly = true)
    public CustomerResponse get(long id) { return PmsMapper.customer(require(id)); }

    @Transactional
    public CustomerResponse create(CustomerRequest request) {
        Customer c = new Customer();
        apply(c, request);
        return PmsMapper.customer(customers.save(c));
    }

    @Transactional
    public CustomerResponse update(long id, CustomerRequest request) {
        Customer c = require(id);
        apply(c, request);
        return PmsMapper.customer(customers.save(c));
    }

    @Transactional
    public void delete(long id) {
        Customer c = require(id);
        if (vehicles.existsByCustomerId(id))
            throw Errors.conflict("Customer still has registered vehicles. Remove or transfer them first.");
        customers.delete(c);
    }

    public Customer require(long id) {
        return customers.findById(id).orElseThrow(() -> Errors.notFound("Customer"));
    }

    private void apply(Customer c, CustomerRequest r) {
        c.setFirstName(r.firstName().trim());
        c.setLastName(r.lastName().trim());
        String email = Text.trimToNull(r.email());
        c.setEmail(email == null ? null : email.toLowerCase(java.util.Locale.ROOT));
        c.setPhone(r.phone().trim());
        c.setAddress(Text.trimToNull(r.address()));
    }
}

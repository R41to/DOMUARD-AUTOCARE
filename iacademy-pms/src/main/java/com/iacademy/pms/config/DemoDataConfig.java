package com.iacademy.pms.config;

import java.util.ArrayList;
import com.iacademy.pms.entity.*;
import com.iacademy.pms.repository.CustomerRepository;
import com.iacademy.pms.repository.MechanicRepository;
import com.iacademy.pms.repository.UserRepository;
import com.iacademy.pms.repository.VehicleRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Demo accounts and sample records so the API can be tried immediately.
 * Turn off with app.demo.enabled=false (APP_DEMO_ENABLED=false) before hosting online.
 */
@Configuration
@ConditionalOnProperty(name = "app.demo.enabled", havingValue = "true")
public class DemoDataConfig {
    static final String DEMO_PASSWORD = "Password123!";

    @Bean CommandLineRunner demoData(UserRepository users, MechanicRepository mechanics, CustomerRepository customers,
                                     VehicleRepository vehicles, PasswordEncoder passwords) {
        return args -> {
            addUser(users, passwords, "Shop", "Owner", "admin@pms.test", "ROLE_USER", "ROLE_STAFF", "ROLE_ADMIN");
            addUser(users, passwords, "Front", "Desk", "staff@pms.test", "ROLE_USER", "ROLE_STAFF");
            addUser(users, passwords, "New", "Registrant", "newuser@pms.test", "ROLE_USER"); // no shop access until promoted

            if (mechanics.count() == 0) {
                mechanics.save(mechanic("Juan", "Dela Cruz", "09171234567"));
                mechanics.save(mechanic("Pedro", "Santos", "09181234567"));
                mechanics.save(mechanic("Maria", "Reyes", "09191234567"));
            }
            if (customers.count() == 0) {
                Customer c = new Customer();
                c.setFirstName("Ana"); c.setLastName("Garcia"); c.setPhone("09201234567");
                c.setEmail("ana.garcia@example.com"); c.setAddress("Cebu City");
                c = customers.save(c);
                Vehicle v = new Vehicle();
                v.setCustomer(c); v.setPlateNumber("ABC1234"); v.setMake("Toyota"); v.setModel("Vios"); v.setYear(2019);
                v.setColor("White"); v.setFuelType(FuelType.GASOLINE); v.setTransmission(TransmissionType.AUTOMATIC);
                v.setOdometerKm(42000);
                vehicles.save(v);
            }
        };
    }

    private void addUser(UserRepository users, PasswordEncoder passwords, String first, String last,
                         String email, String... roles) {
        if (users.findByEmail(email).isPresent()) return; // never touch an existing account
        User user = new User();
        user.setFirstName(first); user.setLastName(last); user.setEmail(email);
        user.setPassword(passwords.encode(DEMO_PASSWORD));
        var list = new ArrayList<Authority>();
        for (String role : roles) list.add(new Authority(role));
        user.setAuthorities(list);
        users.save(user);
    }

    private Mechanic mechanic(String first, String last, String phone) {
        Mechanic m = new Mechanic();
        m.setFirstName(first); m.setLastName(last); m.setPhone(phone); m.setActive(true);
        return m;
    }
}

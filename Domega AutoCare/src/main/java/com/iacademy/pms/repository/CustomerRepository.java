package com.iacademy.pms.repository;

import java.util.List;
import com.iacademy.pms.entity.Customer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CustomerRepository extends JpaRepository<Customer, Long> {
    List<Customer> findAllByOrderByLastNameAscFirstNameAsc();

    /** {@code pattern} must already be lower-cased and wrapped in % wildcards. */
    @Query("""
            select c from Customer c
            where lower(c.firstName) like :pattern or lower(c.lastName) like :pattern
               or lower(concat(c.firstName, ' ', c.lastName)) like :pattern
               or lower(c.email) like :pattern or c.phone like :pattern
            order by c.lastName, c.firstName""")
    List<Customer> search(@Param("pattern") String pattern);
}

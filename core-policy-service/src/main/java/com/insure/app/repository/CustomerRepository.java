package com.insure.app.repository;

import com.insure.app.domain.Customer;
import com.insure.app.domain.KycStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CustomerRepository extends JpaRepository<Customer, Long> {
    boolean existsByEmailIgnoreCase(String email);

    @Query("""
        select c from Customer c
        where (:kyc is null or c.kycStatus = :kyc)
          and (:q is null
               or lower(c.firstName) like lower(concat('%', cast(:q as string), '%'))
               or lower(c.lastName) like lower(concat('%', cast(:q as string), '%'))
               or lower(c.email) like lower(concat('%', cast(:q as string), '%')))
        """)
    Page<Customer> search(@Param("q") String q, @Param("kyc") KycStatus kyc, Pageable pageable);
}

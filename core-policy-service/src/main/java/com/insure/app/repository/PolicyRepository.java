package com.insure.app.repository;

import com.insure.app.domain.Policy;
import com.insure.app.domain.PolicyStatus;
import java.time.LocalDate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PolicyRepository extends JpaRepository<Policy, Long> {

    @Query("""
        select p from Policy p
        where (:status is null or p.status = :status)
          and (:customerId is null or p.customer.id = :customerId)
        """)
    Page<Policy> search(@Param("status") PolicyStatus status,
                        @Param("customerId") Long customerId,
                        Pageable pageable);

    @Query(value = "select nextval('policy_number_seq')", nativeQuery = true)
    long nextPolicyNumber();

    /** Marks every ACTIVE policy whose expiry date has passed as EXPIRED. */
    @Modifying
    @Query("update Policy p set p.status = com.insure.app.domain.PolicyStatus.EXPIRED "
         + "where p.status = com.insure.app.domain.PolicyStatus.ACTIVE and p.expiryDate < :today")
    int expireOverdue(@Param("today") LocalDate today);

    boolean existsByRenewedFromId(Long policyId);
}

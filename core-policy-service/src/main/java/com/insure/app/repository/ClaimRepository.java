package com.insure.app.repository;

import com.insure.app.domain.Claim;
import com.insure.app.domain.ClaimStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ClaimRepository extends JpaRepository<Claim, Long> {

    @Query("""
        select c from Claim c
        where (:status is null or c.status = :status)
          and (:policyId is null or c.policy.id = :policyId)
          and (:adjusterId is null or c.adjuster.id = :adjusterId)
        """)
    Page<Claim> search(@Param("status") ClaimStatus status,
                       @Param("policyId") Long policyId,
                       @Param("adjusterId") Long adjusterId,
                       Pageable pageable);

    @Query(value = "select nextval('claim_number_seq')", nativeQuery = true)
    long nextClaimNumber();
}

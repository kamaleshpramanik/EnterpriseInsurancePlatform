package com.insure.app.repository;

import com.insure.app.domain.ClaimEvent;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ClaimEventRepository extends JpaRepository<ClaimEvent, Long> {
    List<ClaimEvent> findByClaimIdOrderByEventTsAscIdAsc(Long claimId);

    boolean existsByClaimPolicyIdAndEventType(Long policyId, String eventType);
}

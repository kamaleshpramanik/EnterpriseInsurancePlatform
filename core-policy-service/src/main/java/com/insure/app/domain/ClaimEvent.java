package com.insure.app.domain;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/** One entry in a claim's audit trail: who did what, when, and why. */
@Entity
@Table(name = "claim_events")
public class ClaimEvent {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "claim_id", nullable = false)
    private Claim claim;

    @Column(name = "event_type", nullable = false)
    private String eventType;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "performed_by", nullable = false)
    private AppUser performedBy;

    @Column(name = "notes")
    private String notes;

    @Column(name = "event_ts", nullable = false, updatable = false)
    @org.hibernate.annotations.CreationTimestamp
    private LocalDateTime eventTs;

    protected ClaimEvent() { }

    public ClaimEvent(Claim claim, String eventType, AppUser performedBy, String notes) {
        this.claim = claim;
        this.eventType = eventType;
        this.performedBy = performedBy;
        this.notes = notes;
    }

    public Long getId() { return id; }
    public Claim getClaim() { return claim; }
    public String getEventType() { return eventType; }
    public AppUser getPerformedBy() { return performedBy; }
    public String getNotes() { return notes; }
    public LocalDateTime getEventTs() { return eventTs; }
}

package com.insure.app.web.dto;

import com.insure.app.domain.ClaimEvent;
import java.time.LocalDateTime;

public record ClaimEventResponse(Long id, String eventType, Long performedById, String performedBy,
                                 String notes, LocalDateTime timestamp) {
    public static ClaimEventResponse from(ClaimEvent e) {
        return new ClaimEventResponse(e.getId(), e.getEventType(), e.getPerformedBy().getId(),
                e.getPerformedBy().getFullName(), e.getNotes(), e.getEventTs());
    }
}

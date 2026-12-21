package com.openrun.event.dto;

import com.openrun.event.domain.Event;
import java.time.LocalDateTime;

public record EventResponse(
        Long id,
        String title,
        int capacity,
        int remaining,
        LocalDateTime openAt,
        LocalDateTime closeAt
) {

    public static EventResponse from(Event event) {
        return new EventResponse(
                event.getId(),
                event.getTitle(),
                event.getCapacity(),
                event.getRemaining(),
                event.getOpenAt(),
                event.getCloseAt()
        );
    }
}

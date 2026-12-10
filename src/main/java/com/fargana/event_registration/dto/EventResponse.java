package com.fargana.event_registration.dto;

import com.fargana.event_registration.entity.Event;

import java.time.LocalDateTime;

public record EventResponse(
        Long id, String name, LocalDateTime date,
        int capacity, int registeredCount, int availableSeats) {

    public static EventResponse from(Event e) {
        return new EventResponse(e.getId(), e.getName(), e.getDate(),
                e.getCapacity(), e.getRegisteredCount(),
                e.getCapacity() - e.getRegisteredCount());
    }
}
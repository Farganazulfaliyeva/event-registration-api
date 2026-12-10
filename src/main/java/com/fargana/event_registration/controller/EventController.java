package com.fargana.event_registration.controller;

import com.fargana.event_registration.dto.CreateEventRequest;
import com.fargana.event_registration.dto.EventResponse;
import com.fargana.event_registration.dto.RegistrationRequest;
import com.fargana.event_registration.dto.RegistrationResponse;
import com.fargana.event_registration.service.EventService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/events")
public class EventController {

    private final EventService service;

    public EventController(EventService service) { this.service = service; }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public EventResponse create(@Valid @RequestBody CreateEventRequest req) {
        return service.createEvent(req);
    }

    @PostMapping("/{id}/registrations")
    @ResponseStatus(HttpStatus.CREATED)
    public RegistrationResponse register(@PathVariable Long id,
                                         @Valid @RequestBody RegistrationRequest req) {
        return service.register(id, req);
    }

    @GetMapping("/{id}")
    public EventResponse get(@PathVariable Long id) {
        return service.getEvent(id);
    }
}

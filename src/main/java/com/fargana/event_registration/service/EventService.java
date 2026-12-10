package com.fargana.event_registration.service;

import com.fargana.event_registration.dto.CreateEventRequest;
import com.fargana.event_registration.dto.EventResponse;
import com.fargana.event_registration.dto.RegistrationRequest;
import com.fargana.event_registration.dto.RegistrationResponse;
import com.fargana.event_registration.entity.Event;
import com.fargana.event_registration.entity.Registration;
import com.fargana.event_registration.exception.ConflictException;
import com.fargana.event_registration.exception.NotFoundException;
import com.fargana.event_registration.repository.EventRepository;
import com.fargana.event_registration.repository.RegistrationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EventService {

    private final EventRepository eventRepository;
    private final RegistrationRepository registrationRepository;

    public EventService(EventRepository eventRepository,
                        RegistrationRepository registrationRepository) {
        this.eventRepository = eventRepository;
        this.registrationRepository = registrationRepository;
    }

    @Transactional
    public EventResponse createEvent(CreateEventRequest req) {
        Event event = eventRepository.save(
                new Event(req.name().trim(), req.date(), req.capacity()));
        return EventResponse.from(event);
    }

    @Transactional(readOnly = true)
    public EventResponse getEvent(Long id) {
        return EventResponse.from(findEvent(id));
    }

    @Transactional
    public RegistrationResponse register(Long eventId, RegistrationRequest req) {
        Event event = findEvent(eventId);                       // 404
        String email = req.email().trim().toLowerCase();

        if (registrationRepository.existsByEventIdAndEmail(eventId, email)) {
            throw new ConflictException("This email is already registered for this event");
        }

        if (eventRepository.reserveSeat(eventId) == 0) {        // atomik yoxlama
            throw new ConflictException("Event is full");
        }

        Registration saved = registrationRepository.saveAndFlush(
                new Registration(event, req.name().trim(), email));
        // Unique constraint pozulsa, exception atılır və bütün transaction
        // (yer artımı daxil) rollback olunur

        return new RegistrationResponse(saved.getId(), eventId,
                saved.getName(), saved.getEmail());
    }

    private Event findEvent(Long id) {
        return eventRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Event not found: " + id));
    }
}
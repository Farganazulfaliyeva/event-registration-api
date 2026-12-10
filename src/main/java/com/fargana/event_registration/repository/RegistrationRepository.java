package com.fargana.event_registration.repository;


import com.fargana.event_registration.entity.Registration;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RegistrationRepository extends JpaRepository<Registration, Long> {
    boolean existsByEventIdAndEmail(Long eventId, String email);
    long countByEventId(Long eventId);
}

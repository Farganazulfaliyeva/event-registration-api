package com.fargana.event_registration.repository;


import com.fargana.event_registration.entity.Event;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EventRepository extends JpaRepository<Event, Long> {

    @Modifying
    @Query("""
        UPDATE Event e
        SET e.registeredCount = e.registeredCount + 1
        WHERE e.id = :id AND e.registeredCount < e.capacity
        """)
    int reserveSeat(@Param("id") Long id);
}

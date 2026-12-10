package com.fargana.event_registration;

import com.fargana.event_registration.dto.CreateEventRequest;
import com.fargana.event_registration.dto.EventResponse;
import com.fargana.event_registration.dto.RegistrationRequest;
import com.fargana.event_registration.exception.ConflictException;
import com.fargana.event_registration.repository.RegistrationRepository;
import com.fargana.event_registration.service.EventService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.dao.DataIntegrityViolationException;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.LocalDateTime;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.IntFunction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@Testcontainers
class EventRegistrationConcurrencyTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16");

    @Autowired
    private EventService eventService;

    @Autowired
    private RegistrationRepository registrationRepository;

    @Test
    void lastSeatIsGivenToOnlyOneParticipant() throws Exception {
        EventResponse event = createEvent(1);
        int threads = 20;

        Result result = runConcurrently(threads, i ->
                new RegistrationRequest("User " + i, "user" + i + "@test.com"), event.id());

        assertEquals(1, result.success());
        assertEquals(threads - 1, result.rejected());
        assertEquals(1, eventService.getEvent(event.id()).registeredCount());
        assertEquals(1, registrationRepository.countByEventId(event.id()));
    }

    @Test
    void sameEmailIsRegisteredOnlyOnceUnderConcurrency() throws Exception {
        EventResponse event = createEvent(50);
        int threads = 20;

        Result result = runConcurrently(threads, i ->
                new RegistrationRequest("User " + i, "same@test.com"), event.id());

        assertEquals(1, result.success());
        assertEquals(threads - 1, result.rejected());
        // Rejected duplicates must not consume a seat (transaction rollback)
        assertEquals(1, eventService.getEvent(event.id()).registeredCount());
        assertEquals(1, registrationRepository.countByEventId(event.id()));
    }

    private EventResponse createEvent(int capacity) {
        return eventService.createEvent(new CreateEventRequest(
                "Concurrency Test", LocalDateTime.now().plusDays(10), capacity));
    }

    private Result runConcurrently(int threads,
                                   IntFunction<RegistrationRequest> requestFactory,
                                   Long eventId) throws InterruptedException {
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger success = new AtomicInteger();
        AtomicInteger rejected = new AtomicInteger();

        for (int i = 0; i < threads; i++) {
            RegistrationRequest request = requestFactory.apply(i);
            executor.submit(() -> {
                ready.countDown();
                try {
                    start.await(); // all threads start at the same moment
                    eventService.register(eventId, request);
                    success.incrementAndGet();
                } catch (ConflictException | DataIntegrityViolationException e) {
                    rejected.incrementAndGet();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            });
        }

        ready.await();
        start.countDown();
        executor.shutdown();
        assertTrue(executor.awaitTermination(30, TimeUnit.SECONDS));

        return new Result(success.get(), rejected.get());
    }

    private record Result(int success, int rejected) {}
}
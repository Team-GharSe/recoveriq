package com.recoveriq.backend.payments;

import com.recoveriq.backend.payments.service.PaymentConfirmationService;
import com.recoveriq.backend.payments.service.PaymentConfirmationService.Result;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.IntFunction;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
class PaymentConfirmationServiceTest {

    @Autowired PaymentConfirmationService service;
    @Autowired JdbcTemplate jdbc;

    private long newPayment(long paise) {
        return jdbc.queryForObject(
                "INSERT INTO payment_attempt (amount_paise) VALUES (?) RETURNING id", Long.class, paise);
    }

    private long count(String sql, Object... args) {
        return jdbc.queryForObject(sql, Long.class, args);
    }

    private long countOf(List<Result> results, Result r) {
        return results.stream().filter(x -> x == r).count();
    }

    private List<Result> fireInParallel(int n, IntFunction<String> eventIdFor, long paymentId, long paise)
            throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(n);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Result>> futures = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            final String eventId = eventIdFor.apply(i);
            futures.add(pool.submit(() -> {
                start.await();
                return service.confirm(eventId, paymentId, paise);
            }));
        }
        start.countDown();
        List<Result> results = new ArrayList<>();
        for (Future<Result> f : futures) {
            results.add(f.get(30, TimeUnit.SECONDS));
        }
        pool.shutdown();
        return results;
    }

    @Test
    void sameEventTwiceInARow_postsOnce() {
        long pid = newPayment(50_000);
        String evt = "evt_" + UUID.randomUUID();
        assertEquals(Result.APPLIED, service.confirm(evt, pid, 50_000));
        assertEquals(Result.DUPLICATE, service.confirm(evt, pid, 50_000));
        assertEquals(1, count("SELECT count(*) FROM posting WHERE payment_attempt_id = ?", pid));
        assertEquals(1, count("SELECT count(*) FROM gateway_event WHERE payment_attempt_id = ?", pid));
    }

    @Test
    void sameEventTenTimesInParallel_postsOnce() throws Exception {
        long pid = newPayment(50_000);
        String evt = "evt_" + UUID.randomUUID();
        List<Result> results = fireInParallel(10, i -> evt, pid, 50_000);
        assertEquals(1, countOf(results, Result.APPLIED));
        assertEquals(9, countOf(results, Result.DUPLICATE));
        assertEquals(1, count("SELECT count(*) FROM posting WHERE payment_attempt_id = ?", pid));
        assertEquals(1, count("SELECT count(*) FROM gateway_event WHERE payment_attempt_id = ?", pid));
    }

    @Test
    void tenDifferentEventIdsForOnePayment_postOnce() throws Exception {
        long pid = newPayment(50_000);
        List<Result> results = fireInParallel(10, i -> "evt_" + UUID.randomUUID(), pid, 50_000);
        assertEquals(1, countOf(results, Result.APPLIED));
        assertEquals(1, count("SELECT count(*) FROM posting WHERE payment_attempt_id = ?", pid));
        assertEquals(10, count("SELECT count(*) FROM gateway_event WHERE payment_attempt_id = ?", pid));
    }

    @Test
    void wrongAmount_isRecordedButNeverPosts() {
        long pid = newPayment(50_000);
        assertEquals(Result.AMOUNT_MISMATCH, service.confirm("evt_" + UUID.randomUUID(), pid, 49_999));
        assertEquals(0, count("SELECT count(*) FROM posting WHERE payment_attempt_id = ?", pid));
        assertEquals(1, count("SELECT count(*) FROM gateway_event WHERE payment_attempt_id = ?", pid));
        assertEquals(1, count("SELECT count(*) FROM payment_attempt WHERE id = ? AND status = 'PENDING'", pid));
    }

    @Test
    void unknownPayment_isReported() {
        assertEquals(Result.UNKNOWN_PAYMENT, service.confirm("evt_" + UUID.randomUUID(), 999_999_999L, 1));
    }
}

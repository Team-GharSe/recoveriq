package com.recoveriq.backend.payments.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

/**
 * Spike-level "mark Paid only on a verified callback, exactly once".
 * 1) Lock the payment row, so concurrent callbacks for it take turns.
 * 2) Insert the gateway event; the UNIQUE key makes a repeat a no-op.
 * 3) Only the first event with the right amount creates the posting.
 */
@Service
public class PaymentConfirmationService {

    public enum Result { APPLIED, DUPLICATE, AMOUNT_MISMATCH, UNKNOWN_PAYMENT }

    private final JdbcTemplate jdbc;

    public PaymentConfirmationService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional
    public Result confirm(String gatewayEventId, long paymentAttemptId, long amountPaise) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT amount_paise, status FROM payment_attempt WHERE id = ? FOR UPDATE", paymentAttemptId);
        if (rows.isEmpty()) {
            return Result.UNKNOWN_PAYMENT;
        }
        long expected = ((Number) rows.get(0).get("amount_paise")).longValue();
        String status = (String) rows.get(0).get("status");

        // Record the event first (audit), even if we end up rejecting it.
        int inserted = jdbc.update(
                "INSERT INTO gateway_event (gateway_event_id, payment_attempt_id, event_type, amount_paise) "
                        + "VALUES (?, ?, 'payment.captured', ?) ON CONFLICT (gateway_event_id) DO NOTHING",
                gatewayEventId, paymentAttemptId, amountPaise);
        if (inserted == 0) {
            return Result.DUPLICATE;
        }
        if (expected != amountPaise) {
            return Result.AMOUNT_MISMATCH;
        }
        if ("PAID".equals(status)) {
            return Result.DUPLICATE;
        }
        jdbc.update("INSERT INTO posting (payment_attempt_id, amount_paise) VALUES (?, ?)",
                paymentAttemptId, amountPaise);
        jdbc.update("UPDATE payment_attempt SET status = 'PAID', paid_at = now() WHERE id = ?",
                paymentAttemptId);
        return Result.APPLIED;
    }
}

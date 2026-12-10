package com.recoveriq.backend.payments.web;

public record WebhookPayload(String eventId, String type, Long paymentAttemptId, Long amountPaise) {
}

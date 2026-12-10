package com.recoveriq.backend.payments.web;

import com.recoveriq.backend.payments.service.HmacSignatureVerifier;
import com.recoveriq.backend.payments.service.PaymentConfirmationService;
import com.recoveriq.backend.platform.common.dto.ApiResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

@RestController
@RequestMapping("/v1/payments")
public class GatewayWebhookController {

    private static final Logger log = LoggerFactory.getLogger(GatewayWebhookController.class);

    private final HmacSignatureVerifier verifier;
    private final JsonMapper jsonMapper;
    private final PaymentConfirmationService service;

    public GatewayWebhookController(HmacSignatureVerifier verifier, JsonMapper jsonMapper,
                                    PaymentConfirmationService service) {
        this.verifier = verifier;
        this.jsonMapper = jsonMapper;
        this.service = service;
    }

    @PostMapping("/webhook")
    public ResponseEntity<ApiResponse<Void>> receive(
            @RequestBody(required = false) byte[] body,
            @RequestHeader(value = "X-Gateway-Signature", required = false) String signature) {

        if (!verifier.isValid(body, signature)) {
            log.warn("Webhook rejected: missing or invalid signature");
            return ResponseEntity.badRequest()
                    .body(ApiResponse.error(HttpStatus.BAD_REQUEST, "Invalid signature"));
        }
        WebhookPayload p;
        try {
            p = jsonMapper.readValue(body, WebhookPayload.class);
        } catch (JacksonException e) {
            // TODO (system design): record this as an event so it is not lost from the trail.
            log.warn("Webhook signed but unparseable");
            return ack("unparseable");
        }
        if (p == null || p.eventId() == null || p.paymentAttemptId() == null
                || p.amountPaise() == null || !"payment.captured".equals(p.type())) {
            return ack("ignored");
        }
        var result = service.confirm(p.eventId(), p.paymentAttemptId(), p.amountPaise());
        return ack(result.name().toLowerCase());
    }

    private ResponseEntity<ApiResponse<Void>> ack(String message) {
        return ResponseEntity.ok(ApiResponse.<Void>ok(message, null));
    }
}

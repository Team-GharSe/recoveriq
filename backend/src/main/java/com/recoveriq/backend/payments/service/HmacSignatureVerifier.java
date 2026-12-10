package com.recoveriq.backend.payments.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Locale;

/**
 * Checks the signature header of a gateway callback: HMAC-SHA256 over the RAW body bytes,
 * as lowercase hex. Fails closed: with no secret configured, nothing is ever valid.
 * Adapted from GharSe's RazorpaySignatureVerifier.
 */
@Component
public class HmacSignatureVerifier {

    private static final String HMAC_SHA256 = "HmacSHA256";

    private final String secret;

    public HmacSignatureVerifier(@Value("${app.gateway.webhook-secret:}") String secret) {
        this.secret = secret;
    }

    public boolean isValid(byte[] rawBody, String signatureHeader) {
        if (secret == null || secret.isBlank()) {
            return false;
        }
        if (rawBody == null || signatureHeader == null || signatureHeader.isBlank()) {
            return false;
        }
        byte[] expected = hexHmac(rawBody).getBytes(StandardCharsets.US_ASCII);
        byte[] provided = signatureHeader.trim().toLowerCase(Locale.ROOT).getBytes(StandardCharsets.US_ASCII);
        return MessageDigest.isEqual(expected, provided); // constant-time compare
    }

    private String hexHmac(byte[] data) {
        try {
            Mac mac = Mac.getInstance(HMAC_SHA256);
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), HMAC_SHA256));
            return HexFormat.of().formatHex(mac.doFinal(data));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC-SHA256 is not available", e);
        }
    }
}

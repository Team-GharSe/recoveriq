package com.recoveriq.backend.payments;

import com.recoveriq.backend.payments.service.HmacSignatureVerifier;
import org.junit.jupiter.api.Test;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HmacSignatureVerifierTest {

    private static final String SECRET = "test-secret-with-at-least-32-characters";
    private static final byte[] BODY = "{\"eventId\":\"evt_1\"}".getBytes(StandardCharsets.UTF_8);

    private static String sign(String secret, byte[] body) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return HexFormat.of().formatHex(mac.doFinal(body));
    }

    @Test
    void validSignatureIsAccepted() throws Exception {
        assertTrue(new HmacSignatureVerifier(SECRET).isValid(BODY, sign(SECRET, BODY)));
    }

    @Test
    void wrongSignatureIsRejected() {
        assertFalse(new HmacSignatureVerifier(SECRET).isValid(BODY, "deadbeef"));
    }

    @Test
    void tamperedBodyIsRejected() throws Exception {
        String sig = sign(SECRET, BODY);
        byte[] tampered = "{\"eventId\":\"evt_2\"}".getBytes(StandardCharsets.UTF_8);
        assertFalse(new HmacSignatureVerifier(SECRET).isValid(tampered, sig));
    }

    @Test
    void missingHeaderIsRejected() {
        assertFalse(new HmacSignatureVerifier(SECRET).isValid(BODY, null));
    }

    @Test
    void noConfiguredSecretFailsClosed() throws Exception {
        assertFalse(new HmacSignatureVerifier("").isValid(BODY, sign("anything", BODY)));
    }
}

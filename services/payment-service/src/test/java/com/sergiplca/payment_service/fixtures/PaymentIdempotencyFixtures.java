package com.sergiplca.payment_service.fixtures;

import com.sergiplca.payment_service.model.dto.PaymentIdempotencyEntry;

import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;

public class PaymentIdempotencyFixtures {

    public static PaymentIdempotencyEntry getProcessingEntry(String requestHash) {

        return new PaymentIdempotencyEntry("processing", requestHash, null, 0, Instant.now());
    }

    public static PaymentIdempotencyEntry getCompleteEntry(
        String requestHash, String response, int responseStatus) {

        return new PaymentIdempotencyEntry("complete", requestHash, response, responseStatus, Instant.now());
    }

    public static PaymentIdempotencyEntry getCompleteEntry(String requestHash) {

        return getCompleteEntry(requestHash, "{\"paymentId\":1,\"status\":\"CREATED\"}", 201);
    }

    public static String sha256Hex(byte[] bytes) {

        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");

            return HexFormat.of().formatHex(digest.digest(bytes));
        } catch (Exception e) {
            throw new RuntimeException("SHA-256 unavailable", e);
        }
    }
}

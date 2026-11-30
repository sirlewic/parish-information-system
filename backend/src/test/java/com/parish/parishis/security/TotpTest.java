package com.parish.parishis.security;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class TotpTest {

    // RFC 6238 appendix B test key (SHA-1): ASCII "12345678901234567890". The RFC lists 8-digit codes; ours are the last 6.
    private static final byte[] KEY = "12345678901234567890".getBytes(StandardCharsets.US_ASCII);

    @Test
    void matchesRfc6238Vectors() {
        assertEquals("287082", Totp.code(KEY, 59L / 30));
        assertEquals("081804", Totp.code(KEY, 1111111109L / 30));
        assertEquals("005924", Totp.code(KEY, 1234567890L / 30));
        assertEquals("279037", Totp.code(KEY, 2000000000L / 30));
    }

    @Test
    void base32RoundTrips() {
        String secret = Totp.newSecret();
        assertEquals(32, secret.length());
        assertEquals(secret, Totp.base32Encode(Totp.base32Decode(secret)));
        assertEquals("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ", Totp.base32Encode(KEY));
    }

    @Test
    void acceptsOneStepOfDriftButNotTwo() {
        String secret = Totp.base32Encode(KEY);
        long t = 1234567890L;
        long step = t / 30;
        assertEquals(step, Totp.verify(secret, "005924", t));
        assertEquals(step, Totp.verify(secret, "005924", t + 30));      // phone clock 30 s behind
        assertEquals(-1, Totp.verify(secret, "005924", t + 90));
        assertEquals(-1, Totp.verify(secret, "12345", t));
        assertEquals(-1, Totp.verify(secret, null, t));
    }
}

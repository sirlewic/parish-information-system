package com.parish.parishis.security;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Encrypts authenticator secrets before they reach the database (AES-256-GCM, random IV per value).
 * A leaked database dump alone then cannot be used to generate codes. The key comes from parish.mfa.encryption-key.
 */
@Component
public class MfaCrypto {

    private static final Logger log = LoggerFactory.getLogger(MfaCrypto.class);
    private static final String DEV_KEY = "parish-is-development-key-do-not-host-with-this";

    private final SecureRandom rng = new SecureRandom();
    private final String configured;
    private SecretKeySpec key;

    public MfaCrypto(@Value("${parish.mfa.encryption-key:}") String configured) {
        this.configured = configured == null ? "" : configured.trim();
    }

    @PostConstruct
    void init() throws GeneralSecurityException {
        String material = configured;
        if (material.isEmpty()) {
            log.warn("PARISH_MFA_KEY is not set: authenticator secrets are encrypted with a built-in DEVELOPMENT key. Set PARISH_MFA_KEY before hosting.");
            material = DEV_KEY;
        } else if (material.length() < 24) {
            log.warn("PARISH_MFA_KEY is short; use at least 32 random characters.");
        }
        key = new SecretKeySpec(MessageDigest.getInstance("SHA-256").digest(material.getBytes(StandardCharsets.UTF_8)), "AES");
    }

    public String encrypt(String plain) {
        try {
            byte[] iv = new byte[12];
            rng.nextBytes(iv);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(128, iv));
            byte[] ct = c.doFinal(plain.getBytes(StandardCharsets.UTF_8));
            byte[] out = new byte[iv.length + ct.length];
            System.arraycopy(iv, 0, out, 0, iv.length);
            System.arraycopy(ct, 0, out, iv.length, ct.length);
            return Base64.getEncoder().encodeToString(out);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Could not encrypt the secret", e);
        }
    }

    public String decrypt(String stored) {
        try {
            byte[] in = Base64.getDecoder().decode(stored);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(128, in, 0, 12));
            return new String(c.doFinal(in, 12, in.length - 12), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            throw new IllegalStateException("Stored two-step secret cannot be read (was PARISH_MFA_KEY changed?)", e);
        }
    }
}

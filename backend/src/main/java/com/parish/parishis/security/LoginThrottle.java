package com.parish.parishis.security;

import java.time.Duration;

/** 5 failed sign-ins within 15 minutes lock the account for the rest of that window. Counts come from audit_log. */
public final class LoginThrottle {
    public static final int MAX_FAILURES = 5;
    public static final Duration WINDOW = Duration.ofMinutes(15);
    /** Audit descriptions that start with this are counted; "Sign-in blocked..." entries are not. */
    public static final String FAILED_PREFIX = "Failed sign-in";

    private LoginThrottle() {}
}

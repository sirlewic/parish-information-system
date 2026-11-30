package com.parish.parishis.service;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * One place that decides what an acceptable password is.
 * problems() returns every rule the password breaks, in plain words, so the sign-up form can list them all at once.
 * static/js/auth.js mirrors these rules for the live checklist; THIS class is the one that is actually enforced.
 */
public final class PasswordPolicy {

    public static final int MIN = 12;
    public static final int MAX = 64;
    public static final String RULE = "Use 12 to 64 characters with a capital letter, a small letter and a number.";

    /** Fragments that make a password guessable. Add more here; compared in lower case. */
    private static final List<String> COMMON = List.of(
            "password", "passw0rd", "qwerty", "asdfgh", "zxcvbn", "letmein", "welcome", "iloveyou",
            "admin", "login", "abc123", "123456", "111111", "000000",
            "church", "parish", "ackparish", "anglican", "jesus", "godisgood", "amen", "hallelujah", "nairobi", "kenya");

    private PasswordPolicy() {}

    /** Every rule broken. Empty list means the password is acceptable. name and email may be null. */
    public static List<String> problems(String password, String fullName, String email) {
        List<String> out = new ArrayList<>();
        if (password == null || password.isEmpty()) {
            out.add(RULE);
            return out;
        }
        if (password.length() < MIN) {
            out.add("Too short: use at least " + MIN + " characters (yours has " + password.length() + ").");
        }
        if (password.length() > MAX) {
            out.add("Too long: use at most " + MAX + " characters.");
        }
        // BCrypt ignores everything after 72 bytes; refuse rather than silently truncate.
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            out.add("That password is too long once special characters are counted. Shorten it.");
        }
        if (password.chars().noneMatch(Character::isUpperCase)) {
            out.add("Add a capital letter (A to Z).");
        }
        if (password.chars().noneMatch(Character::isLowerCase)) {
            out.add("Add a small letter (a to z).");
        }
        if (password.chars().noneMatch(Character::isDigit)) {
            out.add("Add a number (0 to 9).");
        }
        if (hasRepeat(password, 4)) {
            out.add("Avoid repeating the same character four or more times in a row (like aaaa).");
        }
        if (hasSequence(password, 4)) {
            out.add("Avoid obvious runs such as 1234 or abcd.");
        }
        String low = password.toLowerCase(Locale.ROOT);
        for (String bad : COMMON) {
            if (low.contains(bad)) {
                out.add("Too easy to guess: it contains \"" + bad + "\". Choose something less predictable.");
                break;
            }
        }
        if (containsPersonal(low, fullName, email)) {
            out.add("Do not use your name or email in your password.");
        }
        return out;
    }

    /** Throws with the first problem. Used where only a message is needed (reset, staff setup). */
    public static void check(String password) {
        check(password, null, null);
    }

    public static void check(String password, String fullName, String email) {
        List<String> p = problems(password, fullName, email);
        if (!p.isEmpty()) {
            throw new AccountException(p.get(0));
        }
    }

    private static boolean hasRepeat(String s, int n) {
        int run = 1;
        for (int i = 1; i < s.length(); i++) {
            run = s.charAt(i) == s.charAt(i - 1) ? run + 1 : 1;
            if (run >= n) return true;
        }
        return false;
    }

    /** n or more characters in a row going up or down by one (1234, 4321, abcd, dcba). */
    private static boolean hasSequence(String s, int n) {
        String t = s.toLowerCase(Locale.ROOT);
        int up = 1, down = 1;
        for (int i = 1; i < t.length(); i++) {
            int d = t.charAt(i) - t.charAt(i - 1);
            up = d == 1 ? up + 1 : 1;
            down = d == -1 ? down + 1 : 1;
            if (up >= n || down >= n) return true;
        }
        return false;
    }

    private static boolean containsPersonal(String low, String fullName, String email) {
        if (email != null && email.contains("@")) {
            String local = email.substring(0, email.indexOf('@')).toLowerCase(Locale.ROOT);
            if (local.length() >= 4 && low.contains(local)) return true;
        }
        if (fullName != null) {
            for (String part : fullName.toLowerCase(Locale.ROOT).split("\\s+")) {
                if (part.length() >= 4 && low.contains(part)) return true;
            }
        }
        return false;
    }
}

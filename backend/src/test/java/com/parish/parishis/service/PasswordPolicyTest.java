package com.parish.parishis.service;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PasswordPolicyTest {

    @Test
    void acceptsAStrongPassword() {
        assertTrue(PasswordPolicy.problems("Harvest-Moon-4821", "Ian Maringa", "ian@test.parish").isEmpty());
    }

    @Test
    void rejectsMissingOrEmpty() {
        assertFalse(PasswordPolicy.problems(null, null, null).isEmpty());
        assertFalse(PasswordPolicy.problems("", null, null).isEmpty());
    }

    @Test
    void rejectsShortPasswordsAndSaysSo() {
        List<String> problems = PasswordPolicy.problems("Ab1", null, null);
        assertTrue(problems.stream().anyMatch(p -> p.startsWith("Too short")), problems.toString());
    }

    @Test
    void rejectsEasyToGuessPasswords() {
        assertFalse(PasswordPolicy.problems("Passw0rd-Strong-77", null, null).isEmpty());   // contains "passw0rd"
        assertFalse(PasswordPolicy.problems("Harvest-Moon-1234", null, null).isEmpty());    // run of 1234
        assertFalse(PasswordPolicy.problems("Harvest-Mooooon-48", null, null).isEmpty());   // same letter four times
    }

    @Test
    void rejectsAPasswordThatContainsTheUsersName() {
        assertFalse(PasswordPolicy.problems("Maringa-Rocks-2891", "Ian Maringa", null).isEmpty());
    }

    @Test
    void checkThrowsWithTheFirstProblem() {
        AccountException e = assertThrows(AccountException.class, () -> PasswordPolicy.check("short"));
        assertNotNull(e.getMessage());
    }
}

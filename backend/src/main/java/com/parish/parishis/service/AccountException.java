package com.parish.parishis.service;

/** The message is safe to show to the user. */
public class AccountException extends RuntimeException {
    public AccountException(String message) {
        super(message);
    }
}

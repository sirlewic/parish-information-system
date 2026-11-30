package com.parish.parishis.service;

/** The message is safe to show to the user. */
public class ServiceException extends RuntimeException {
    public ServiceException(String message) {
        super(message);
    }
}

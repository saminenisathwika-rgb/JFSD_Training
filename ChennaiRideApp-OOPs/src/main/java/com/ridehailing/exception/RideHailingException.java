package com.ridehailing.exception;

/**
 * Base checked exception for recoverable business-rule failures in the ride-hailing engine.
 */
public class RideHailingException extends Exception {
    public RideHailingException(String message) {
        super(message);
    }

    public RideHailingException(String message, Throwable cause) {
        super(message, cause);
    }
}

package com.bharathinternships.exception;

public class InvalidApplicationUrlException extends RuntimeException {

    public InvalidApplicationUrlException() {
        super("Application URL must be a valid HTTP or HTTPS link.");
    }
}

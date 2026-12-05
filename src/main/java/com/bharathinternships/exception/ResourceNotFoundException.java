package com.bharathinternships.exception;

public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException() {
        super("Internship not found.");
    }
}

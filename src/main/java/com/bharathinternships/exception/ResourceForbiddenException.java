package com.bharathinternships.exception;

public class ResourceForbiddenException extends RuntimeException {

    public ResourceForbiddenException() {
        super("You can only modify internships that you submitted.");
    }
}

package com.bharathinternships.exception;

public class DuplicateApplicationUrlException extends RuntimeException {

    public DuplicateApplicationUrlException() {
        super("An internship with this application URL already exists.");
    }
}

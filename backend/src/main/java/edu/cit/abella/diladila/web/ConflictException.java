package edu.cit.abella.diladila.web;

/** The request conflicts with the current state, for example an archived project (HTTP 409). */
public class ConflictException extends RuntimeException {
    public ConflictException(String message) {
        super(message);
    }
}

package edu.cit.abella.diladila.web;

/** The signed-in user is not allowed to do this (HTTP 403). */
public class ForbiddenOperationException extends RuntimeException {
    public ForbiddenOperationException(String message) {
        super(message);
    }
}

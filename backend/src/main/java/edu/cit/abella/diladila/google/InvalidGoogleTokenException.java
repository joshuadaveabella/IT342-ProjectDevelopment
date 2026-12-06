package edu.cit.abella.diladila.google;

/** Google (or our own checks) rejected the sign-in token. Maps to HTTP 401. */
public class InvalidGoogleTokenException extends RuntimeException {
    public InvalidGoogleTokenException(String message) {
        super(message);
    }
}

package edu.cit.abella.diladila.web;

/** An external system (for example Google) is down, slow or returned an unusable answer; maps to HTTP 503. */
public class ServiceUnavailableException extends RuntimeException {
    public ServiceUnavailableException(String message) {
        super(message);
    }

    public ServiceUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}

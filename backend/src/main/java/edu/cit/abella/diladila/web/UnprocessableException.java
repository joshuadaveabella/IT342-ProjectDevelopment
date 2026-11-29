package edu.cit.abella.diladila.web;

import java.util.Map;

/** A well-formed request that breaks a business rule, such as a task owner who is not a member (HTTP 422). */
public class UnprocessableException extends RuntimeException {

    private final Map<String, String> fields;

    public UnprocessableException(String field, String message) {
        super(message);
        this.fields = Map.of(field, message);
    }

    public Map<String, String> getFields() {
        return fields;
    }
}

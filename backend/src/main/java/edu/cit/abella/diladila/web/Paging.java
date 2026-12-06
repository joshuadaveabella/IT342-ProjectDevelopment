package edu.cit.abella.diladila.web;

import org.springframework.http.ResponseEntity;

import java.util.List;

/**
 * Optional paging for list endpoints: {@code ?page=0&size=50}. The body stays a JSON array (so existing clients
 * keep working) and the headers X-Total-Count, X-Page and X-Page-Size describe the slice. Without parameters the
 * first {@value #DEFAULT_SIZE} items are returned; {@code size} is capped at {@value #MAX_SIZE}.
 */
public final class Paging {

    public static final int DEFAULT_SIZE = 100;
    public static final int MAX_SIZE = 200;

    private Paging() {
    }

    public static int size(Integer size) {
        if (size == null) {
            return DEFAULT_SIZE;
        }
        if (size < 1 || size > MAX_SIZE) {
            throw new FieldValidationException("size", "Page size must be between 1 and " + MAX_SIZE);
        }
        return size;
    }

    public static int page(Integer page) {
        if (page == null) {
            return 0;
        }
        if (page < 0) {
            throw new FieldValidationException("page", "Page number cannot be negative");
        }
        return page;
    }

    public static <T> ResponseEntity<List<T>> of(List<T> all, Integer page, Integer size) {
        int p = page(page);
        int s = size(size);
        long from = (long) p * s;
        List<T> slice = from >= all.size() ? List.of() : all.subList((int) from, (int) Math.min(all.size(), from + s));
        return ResponseEntity.ok()
                .header("X-Total-Count", String.valueOf(all.size()))
                .header("X-Page", String.valueOf(p))
                .header("X-Page-Size", String.valueOf(s))
                .body(slice);
    }
}

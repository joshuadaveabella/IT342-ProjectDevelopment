package edu.cit.abella.diladila.auth;

import edu.cit.abella.diladila.web.TooManyRequestsException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Autowired;
import java.time.Clock;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Limits failed sign-in attempts (ISS-03). A key is blocked after {@code maxFailures} failures inside the
 * sliding window. Keys are the lower-cased email and the client address, so one attacker cannot try many
 * passwords for one account, and one address cannot try many accounts. State is kept in memory, which is
 * enough for a single backend instance.
 */
@Component
public class LoginRateLimiter {

    private final int maxFailures;
    private final long windowMillis;
    private final int maxFailuresPerAddress;
    private final Clock clock;
    private final Map<String, Deque<Long>> failures = new ConcurrentHashMap<>();
    @Autowired
    public LoginRateLimiter(@Value("${app.login.max-failures:5}") int maxFailures,
                            @Value("${app.login.window-minutes:15}") long windowMinutes,
                            @Value("${app.login.max-failures-per-address:30}") int maxFailuresPerAddress) {
        this(maxFailures, windowMinutes * 60_000L, maxFailuresPerAddress, Clock.systemUTC());
    }

    LoginRateLimiter(int maxFailures, long windowMillis, int maxFailuresPerAddress, Clock clock) {
        this.maxFailures = maxFailures;
        this.windowMillis = windowMillis;
        this.maxFailuresPerAddress = maxFailuresPerAddress;
        this.clock = clock;
    }

    /** Throws {@link TooManyRequestsException} when the email or the address is currently blocked. */
    public void check(String email, String address) {
        long wait = Math.max(secondsUntilFree("e:" + normal(email), maxFailures),
                secondsUntilFree("a:" + address, maxFailuresPerAddress));
        if (wait > 0) {
            throw new TooManyRequestsException(
                    "Too many failed sign-in attempts. Try again in " + Math.max(1, (wait + 59) / 60) + " minute(s).", wait);
        }
    }

    public void recordFailure(String email, String address) {
        add("e:" + normal(email));
        add("a:" + address);
    }

    public void recordSuccess(String email) {
        failures.remove("e:" + normal(email));
    }

    private void add(String key) {
        long now = clock.millis();
        Deque<Long> q = failures.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (q) {
            prune(q, now);
            q.addLast(now);
        }
    }

    private long secondsUntilFree(String key, int limit) {
        Deque<Long> q = failures.get(key);
        if (q == null) {
            return 0;
        }
        long now = clock.millis();
        synchronized (q) {
            prune(q, now);
            if (q.size() < limit) {
                return 0;
            }
            long oldest = q.peekFirst();
            return Math.max(1, (oldest + windowMillis - now + 999) / 1000);
        }
    }

    private void prune(Deque<Long> q, long now) {
        while (!q.isEmpty() && now - q.peekFirst() >= windowMillis) {
            q.removeFirst();
        }
    }

    private static String normal(String email) {
        return email == null ? "" : email.trim().toLowerCase();
    }
}

package edu.cit.abella.diladila.google;

import edu.cit.abella.diladila.web.ServiceUnavailableException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.UriComponentsBuilder;

import java.time.Duration;
import java.util.Map;

/**
 * External system 1: Google Identity. The browser obtains an ID token from Google; this backend class asks
 * Google's tokeninfo endpoint whether the token is genuine, then checks audience, issuer, expiry and that the
 * email is verified. The call is made only from the backend, with a connect and a read timeout. If Google is down
 * or slow the caller gets a {@link ServiceUnavailableException} (HTTP 503) and password sign-in keeps working.
 */
@Component
public class GoogleTokenVerifier {

    private static final Logger log = LoggerFactory.getLogger(GoogleTokenVerifier.class);

    private final RestClient client;
    private final String tokenInfoUrl;
    private final String clientId;

    public GoogleTokenVerifier(
            @Value("${app.google.client-id:}") String clientId,
            @Value("${app.google.tokeninfo-url:https://oauth2.googleapis.com/tokeninfo}") String tokenInfoUrl,
            @Value("${app.google.connect-timeout-ms:3000}") int connectTimeoutMs,
            @Value("${app.google.read-timeout-ms:5000}") int readTimeoutMs) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofMillis(connectTimeoutMs));
        factory.setReadTimeout(Duration.ofMillis(readTimeoutMs));
        this.client = RestClient.builder().requestFactory(factory).build();
        this.tokenInfoUrl = tokenInfoUrl;
        this.clientId = clientId == null ? "" : clientId.trim();
    }

    public boolean isConfigured() {
        return !clientId.isEmpty();
    }

    public String clientId() {
        return clientId;
    }

    @SuppressWarnings("unchecked")
    public GoogleIdentity verify(String idToken) {
        if (!isConfigured()) {
            throw new ServiceUnavailableException("Google sign-in is not available right now. Please sign in with your email and password.");
        }
        Map<String, Object> claims;
        try {
            claims = client.get()
                    .uri(UriComponentsBuilder.fromUriString(tokenInfoUrl).queryParam("id_token", idToken).build().toUri())
                    .retrieve()
                    .body(Map.class);
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().is4xxClientError()) {
                // Google says the token is not valid (expired, forged, malformed)
                throw new InvalidGoogleTokenException("Google sign-in could not be verified. Please try again.");
            }
            log.error("Google tokeninfo returned HTTP {}", e.getStatusCode().value());
            throw unavailable(e);
        } catch (RestClientException e) {
            // connection refused, DNS failure, connect or read timeout, unreadable body
            log.error("Google tokeninfo call failed: {}", e.getMessage());
            throw unavailable(e);
        }
        if (claims == null) {
            log.error("Google tokeninfo returned an empty body");
            throw unavailable(null);
        }

        String aud = str(claims.get("aud"));
        String iss = str(claims.get("iss"));
        String email = str(claims.get("email"));
        boolean emailVerified = "true".equalsIgnoreCase(str(claims.get("email_verified")));
        long exp = parseLong(claims.get("exp"));

        if (!clientId.equals(aud)
                || !("accounts.google.com".equals(iss) || "https://accounts.google.com".equals(iss))
                || exp * 1000 <= System.currentTimeMillis()
                || !emailVerified || email.isBlank() || email.length() > 150) {
            throw new InvalidGoogleTokenException("Google sign-in could not be verified. Please try again.");
        }
        String name = str(claims.get("name"));
        String picture = str(claims.get("picture"));
        return new GoogleIdentity(email.toLowerCase(), name.isBlank() ? email : name,
                picture.startsWith("https://") && picture.length() <= 255 ? picture : null);
    }

    private static ServiceUnavailableException unavailable(Throwable cause) {
        return new ServiceUnavailableException(
                "Google sign-in is not responding. Please sign in with your email and password, or try again later.", cause);
    }

    private static String str(Object o) {
        return o == null ? "" : o.toString();
    }

    private static long parseLong(Object o) {
        try {
            return Long.parseLong(str(o));
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}

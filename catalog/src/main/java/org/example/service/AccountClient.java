package org.example.service;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

@Component
public class AccountClient {
    private final RestClient client;
    private final ObjectProvider<HttpServletRequest> requests;

    public AccountClient(@Value("${app.account-url}") String accountUrl,
                         ObjectProvider<HttpServletRequest> requests) {
        this.client = RestClient.create(accountUrl);
        this.requests = requests;
    }

    public Long getAuthenticatedUserId() {
        return getIdentity().id();
    }

    public void requireAdmin() {
        var identity = getIdentity();
        if (identity.roles() == null || !identity.roles().contains("ROLE_ADMIN")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Administrator access required");
        }
    }

    private AccountIdentity getIdentity() {
        HttpServletRequest request = requests.getIfAvailable();
        String authorization = request == null ? null : request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authorization == null || authorization.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }

        try {
            AccountIdentity identity = client.get().uri("/api/auth/me")
                    .header(HttpHeaders.AUTHORIZATION, authorization)
                    .retrieve().body(AccountIdentity.class);
            if (identity == null || identity.id() == null) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Account has no registered user");
            }
            return identity;
        } catch (RestClientResponseException exception) {
            if (exception.getStatusCode().value() == 401 || exception.getStatusCode().value() == 403) {
                throw new ResponseStatusException(exception.getStatusCode(), "Authentication failed");
            }
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Account service request failed", exception);
        } catch (RestClientException exception) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Account service unavailable", exception);
        }
    }

    public record AccountIdentity(Long id, java.util.List<String> roles) {}
}

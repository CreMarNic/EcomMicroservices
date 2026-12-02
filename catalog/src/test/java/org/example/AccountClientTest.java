package org.example;

import com.sun.net.httpserver.HttpServer;
import jakarta.servlet.http.HttpServletRequest;
import org.example.service.AccountClient;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.web.server.ResponseStatusException;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AccountClientTest {
    private HttpServer server;
    private AccountClient client;
    private HttpServletRequest request;
    private int status = 200;
    private String body = "{\"id\":42,\"username\":\"test@example.com\",\"name\":\"Test\"}";
    private final AtomicReference<String> forwardedAuthorization = new AtomicReference<>();

    @BeforeEach
    @SuppressWarnings("unchecked")
    void startAccountStub() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/auth/me", exchange -> {
            forwardedAuthorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            byte[] response = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, response.length);
            try (var output = exchange.getResponseBody()) {
                output.write(response);
            }
        });
        server.start();
        request = mock(HttpServletRequest.class);
        when(request.getHeader("Authorization")).thenReturn("Basic dGVzdDp0ZXN0");
        ObjectProvider<HttpServletRequest> requests = mock(ObjectProvider.class);
        when(requests.getIfAvailable()).thenReturn(request);
        client = new AccountClient("http://127.0.0.1:" + server.getAddress().getPort(), requests);
    }

    @AfterEach
    void stopAccountStub() {
        server.stop(0);
    }

    @Test
    void forwardsCredentialsAndReadsAccountIdentity() {
        assertEquals(42L, client.getAuthenticatedUserId());
        assertEquals("Basic dGVzdDp0ZXN0", forwardedAuthorization.get());
    }

    @Test
    void rejectsMissingCredentials() {
        when(request.getHeader("Authorization")).thenReturn(null);
        assertStatus(401);
        assertNull(forwardedAuthorization.get());
    }

    @Test
    void preservesAuthenticationFailure() {
        status = 401;
        body = "{}";
        assertStatus(401);
    }

    @Test
    void rejectsIdentityWithoutRegisteredUser() {
        body = "{\"username\":\"admin\"}";
        assertStatus(403);
    }

    @Test
    void reportsUpstreamFailureAsBadGateway() {
        status = 500;
        body = "{}";
        assertStatus(502);
    }

    private void assertStatus(int expected) {
        var error = assertThrows(ResponseStatusException.class, client::getAuthenticatedUserId);
        assertEquals(expected, error.getStatusCode().value());
    }

    @Test
    void adminCheckFailsClosedUnlessAccountConfirmsRole() {
        assertEquals(403, assertThrows(ResponseStatusException.class, client::requireAdmin).getStatusCode().value());
        body = "{\"id\":42,\"roles\":[\"ROLE_USER\"]}";
        assertEquals(403, assertThrows(ResponseStatusException.class, client::requireAdmin).getStatusCode().value());
        body = "{\"id\":42,\"roles\":[\"ROLE_ADMIN\"]}";
        assertDoesNotThrow(client::requireAdmin);
    }
}

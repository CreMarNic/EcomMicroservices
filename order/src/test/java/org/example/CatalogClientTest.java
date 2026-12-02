package org.example;

import com.sun.net.httpserver.HttpServer;
import org.example.service.CatalogClient;
import org.example.exceptions.ResourceNotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import static org.junit.jupiter.api.Assertions.*;

class CatalogClientTest {
    @Test
    void readsCatalogProductAndDistinguishesUpstreamErrors() throws Exception {
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        int[] status = {200};
        server.createContext("/api/public/products/42", exchange -> {
            assertNull(exchange.getRequestHeaders().getFirst("Authorization"));
            byte[] body = "{\"id\":42,\"name\":\"Test\",\"price\":12.50,\"stock\":5}"
                    .getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(status[0], body.length);
            try (var output = exchange.getResponseBody()) { output.write(body); }
        });
        server.start();
        try {
            var client = new CatalogClient("http://127.0.0.1:" + server.getAddress().getPort());
            assertEquals(42L, client.getProduct(42L).getId());
            status[0] = 404;
            assertThrows(ResourceNotFoundException.class, () -> client.getProduct(42L));
            status[0] = 500;
            assertEquals(502, assertThrows(ResponseStatusException.class,
                    () -> client.getProduct(42L)).getStatusCode().value());
        } finally { server.stop(0); }
    }
}

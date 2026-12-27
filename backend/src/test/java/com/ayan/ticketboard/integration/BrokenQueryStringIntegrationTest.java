package com.ayan.ticketboard.integration;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

/** MockMvc skips the real web server, and only the server decodes the query string. So this test starts it. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class BrokenQueryStringIntegrationTest {

    @LocalServerPort
    private int port;

    @Test
    void queryStringThatCannotBeDecodedGives400InTheErrorShape() throws Exception {
        // %FF is not valid UTF-8 text.
        URI url = URI.create("http://localhost:" + port + "/api/tickets?search=%FF");

        try (HttpClient client = HttpClient.newHttpClient()) {
            HttpResponse<String> response = client.send(
                    HttpRequest.newBuilder(url).build(), HttpResponse.BodyHandlers.ofString());

            assertThat(response.statusCode()).isEqualTo(400);
            assertThat(response.body()).contains("The query string is not valid", "\"fieldErrors\":[]");
        }
    }
}

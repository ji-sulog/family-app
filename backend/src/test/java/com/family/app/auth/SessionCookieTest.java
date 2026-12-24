package com.family.app.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;

import com.family.app.IntegrationTest;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;

/** 쿠키 설정은 톰캣이 떠야 적용되므로 MockMvc가 아니라 실제 포트로 확인한다. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class SessionCookieTest extends IntegrationTest {

    @LocalServerPort
    private int port;

    @Test
    void 세션_쿠키는_스크립트가_읽을_수_없고_다른_사이트의_POST에_붙지_않는다() throws Exception {
        try (HttpClient client = HttpClient.newHttpClient()) {
            var response = client.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/local/login/1"))
                    .POST(HttpRequest.BodyPublishers.noBody()).build(), BodyHandlers.discarding());

            assertThat(response.statusCode()).isEqualTo(204);
            assertThat(response.headers().firstValue("Set-Cookie").orElseThrow())
                    .startsWith("SESSION=").contains("HttpOnly").contains("SameSite=Lax");
        }
    }
}

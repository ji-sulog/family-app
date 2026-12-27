package com.family.app.helper;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.sun.net.httpserver.HttpServer;

import org.junit.jupiter.api.Test;

class OllamaTest {

    @Test
    void 글을_숫자로_바꾸고_생각_없이_답만_쓰게_한다() throws Exception {
        Map<String, String> sent = new ConcurrentHashMap<>();
        Map<String, String> replies = Map.of("/api/embed", "{\"model\":\"찾기\",\"embeddings\":[[0.6,0.8],[1,0]]}",
                "/api/chat", "{\"message\":{\"role\":\"assistant\",\"content\":\"홈에서 눌러요.\"},\"done\":true}");
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            String path = exchange.getRequestURI().getPath();
            sent.put(path, new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] reply = replies.get(path).getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
            exchange.sendResponseHeaders(200, reply.length);
            exchange.getResponseBody().write(reply);
            exchange.close();
        });
        server.start();
        try {
            Ollama ollama = new Ollama("http://127.0.0.1:" + server.getAddress().getPort(), "찾기", "쓰기");
            assertThat(ollama.embed(List.of("하나", "둘"))).containsExactly(new float[] {0.6f, 0.8f}, new float[] {1, 0});
            assertThat(ollama.write("지침", "질문")).isEqualTo("홈에서 눌러요.");
        } finally {
            server.stop(0);
        }
        assertThat(sent.get("/api/embed")).contains("\"찾기\"", "[\"하나\",\"둘\"]", "\"num_gpu\":0");
        assertThat(sent.get("/api/chat")).contains("\"쓰기\"", "\"stream\":false", "\"think\":false", "\"temperature\":0");
    }
}

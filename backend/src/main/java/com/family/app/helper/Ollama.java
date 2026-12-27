package com.family.app.helper;

import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/** 우리 서버에서 직접 돌리는 모델. 질문이 바깥의 AI 서비스로 나가지 않는다. */
@Component
@ConditionalOnExpression("!'${app.helper.ollama-url}'.isBlank()")
class Ollama implements HelperModel {

    record Embedded(List<float[]> embeddings) {
    }

    record Written(Message message) {
        record Message(String content) {
        }
    }

    private final RestClient http;
    private final String findModel;
    private final String writeModel;

    Ollama(@Value("${app.helper.ollama-url}") String url, @Value("${app.helper.find-model}") String findModel,
            @Value("${app.helper.write-model}") String writeModel) {
        // 인터럽트를 받으면 연결을 끊는 클라이언트다. 연결이 끊기면 Ollama도 쓰던 답을 멈춘다
        this.http = RestClient.builder().baseUrl(url).requestFactory(new JdkClientHttpRequestFactory()).build();
        this.findModel = findModel;
        this.writeModel = writeModel;
    }

    @Override
    public List<float[]> embed(List<String> texts) {
        // 늘 CPU에 올려둔다. 그래픽카드에 두면 실험실의 모델이 올라올 때 밀려나서 기본 기능이 수십 초 멈춘다
        return post("/api/embed", Map.of("model", findModel, "input", texts, "keep_alive", -1, "options", Map.of("num_gpu", 0)),
                Embedded.class).embeddings();
    }

    @Override
    public String write(String guide, String question) {
        return post("/api/chat", Map.of("model", writeModel, "stream", false, "think", false,
                "options", Map.of("temperature", 0, "num_ctx", 8192, "num_predict", 400),
                "messages", List.of(Map.of("role", "system", "content", guide), Map.of("role", "user", "content", question))),
                Written.class).message().content();
    }

    private <T> T post(String path, Object body, Class<T> type) {
        return http.post().uri(path).body(body).retrieve().body(type);
    }
}

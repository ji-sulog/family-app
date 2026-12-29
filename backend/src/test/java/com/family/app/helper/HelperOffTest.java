package com.family.app.helper;

import static org.assertj.core.api.Assertions.assertThat;

import com.family.app.IntegrationTest;

import org.junit.jupiter.api.Test;

class HelperOffTest extends IntegrationTest {

    @Test
    void 모델의_주소가_없으면_꺼져_있고_횟수도_쓰지_않는다() {
        assertThat(get(MINJUN, "/api/helper")).hasStatusOk().bodyJson().isStrictlyEqualTo("{\"on\":false,\"lab\":false}");
        for (String path : new String[] {"/api/helper/search", "/api/helper/answers"}) {
            assertThat(post(MINJUN, path, "{\"question\":\"용돈은 어떻게 부탁해?\"}")).hasStatus(503);
        }
        assertThat(count("helper_usage")).isZero();
        assertThat(count("helper_call")).as("꺼둔 것은 실패로 세지 않는다").isZero();
    }
}

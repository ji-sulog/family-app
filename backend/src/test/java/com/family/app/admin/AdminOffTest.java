package com.family.app.admin;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import com.family.app.IntegrationTest;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

/** 환경 변수를 넣지 않은 서버. */
class AdminOffTest extends IntegrationTest {

    @Test
    void 환경_변수가_없으면_어떤_아이디와_비밀번호로도_관리자가_될_수_없다() {
        for (String body : List.of("{\"loginId\":\"admin\",\"password\":\"admin\"}", "{\"loginId\":\" \",\"password\":\" \"}",
                "{\"loginId\":\"\",\"password\":\"\"}", "{}")) {
            var result = mvc.post().uri("/api/admin/login").contentType(MediaType.APPLICATION_JSON).content(body).exchange();
            assertThat(result.getResponse().getStatus()).isIn(400, 401);
            assertThat(result.getResponse().getCookie("SESSION")).isNull();
        }
        assertThat(mvc.get().uri("/api/admin/families")).hasStatus(401);
    }
}

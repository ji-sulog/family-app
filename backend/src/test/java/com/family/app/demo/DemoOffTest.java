package com.family.app.demo;

import static org.assertj.core.api.Assertions.assertThat;

import com.family.app.IntegrationTest;

import org.junit.jupiter.api.Test;

class DemoOffTest extends IntegrationTest {

    @Test
    void demo_프로필이_아니면_비밀번호_없이_들어가는_길이_없다() {
        assertThat(mvc.post().uri("/api/demo/families")).hasStatus(404);
        assertThat(post(MOM, "/api/demo/login/" + DAD, "")).hasStatus(404);
        assertThat(get(MOM, "/api/demo/members")).hasStatus(404);
    }
}

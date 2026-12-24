package com.family.app.member;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class WebConfigTest {

    @Test
    void 임시_헤더는_local이_아니면_서버가_뜨지_않는다() {
        new ApplicationContextRunner()
                .withUserConfiguration(WebConfig.class, LocalMemberResolver.class)
                .run(context -> assertThat(context).getFailure().hasMessageContaining("LocalMemberResolver"));
    }
}

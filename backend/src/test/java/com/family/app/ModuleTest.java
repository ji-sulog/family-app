package com.family.app;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;

/** 패키지끼리 가져다 쓰는 방향을 소스에서 확인한다. */
class ModuleTest {

    private static final Path ROOT = Path.of("src/main/java/com/family/app");

    /** 그래야 admin을 통째로 빼도 가족용 앱이 그대로 돌아간다. */
    @Test
    void 관리자_모듈은_아무도_가져다_쓰지_않는다() throws IOException {
        try (var files = Files.walk(ROOT)) {
            var others = files.filter(p -> p.toString().endsWith(".java") && !p.startsWith(ROOT.resolve("admin"))).toList();
            assertThat(others).isNotEmpty().allSatisfy(p -> assertThat(Files.readString(p)).doesNotContain("com.family.app.admin"));
        }
    }

    /** 비밀번호 없이 들어가는 길이라, 다른 코드가 기대지 않게 하고 demo 프로필에서만 켠다. */
    @Test
    void 데모는_아무도_가져다_쓰지_않고_demo_프로필에만_있다() throws IOException {
        try (var files = Files.walk(ROOT)) {
            for (Path p : files.filter(f -> f.toString().endsWith(".java")).toList()) {
                String source = Files.readString(p);
                if (p.startsWith(ROOT.resolve("demo"))) {
                    assertThat(source).as(p.toString()).contains("@Profile(\"demo\")");
                } else {
                    assertThat(source).as(p.toString()).doesNotContain("com.family.app.demo");
                }
            }
        }
    }
}

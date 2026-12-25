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
}

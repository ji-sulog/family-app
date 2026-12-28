package com.family.app.letter;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

/** 편지와 사진은 결재 코드를 고치지 않고 더한 모듈이다. 소스에 적힌 패키지 이름으로 서로 모르는지 확인한다. */
class ModuleBoundaryTest {

    static final Path ROOT = Path.of("src/main/java/com/family/app");
    static final Pattern PACKAGE = Pattern.compile("com\\.family\\.app\\.([a-z]+)");

    /** 그 패키지의 소스가 말하는 우리 패키지들 */
    static Set<String> used(String module) throws IOException {
        Set<String> used = new TreeSet<>();
        try (var files = Files.walk(ROOT.resolve(module))) {
            for (Path file : files.filter(f -> f.toString().endsWith(".java")).toList()) {
                PACKAGE.matcher(Files.readString(file)).results().forEach(m -> used.add(m.group(1)));
            }
        }
        assertThat(used).contains(module); // 폴더를 잘못 읽고 통과하지 않게 한다
        return used;
    }

    @Test
    void 편지는_공통만_가져다_쓴다() throws IOException {
        assertThat(used("letter")).isSubsetOf("letter", "common", "member", "auth", "push");
    }

    @Test
    void 사진도_공통만_가져다_쓴다() throws IOException {
        assertThat(used("photo")).isSubsetOf("photo", "common", "member", "auth", "push");
    }

    @Test
    void 공지도_공통만_알고_관리자_말고는_아무도_공지를_모른다() throws IOException {
        assertThat(used("bulletin")).isSubsetOf("bulletin", "common", "member", "push");
        for (String module : new String[] {"request", "allowance", "spending", "common", "member", "auth", "push", "letter", "photo", "memo", "helper"}) {
            assertThat(used(module)).as(module).doesNotContain("bulletin");
        }
    }

    @Test
    void 메모는_공통만_알고_아무도_메모를_모른다() throws IOException {
        assertThat(used("memo")).isSubsetOf("memo", "common", "member");
        for (String module : new String[] {"request", "allowance", "spending", "common", "member", "auth", "push", "letter", "photo", "bulletin", "helper", "admin"}) {
            assertThat(used(module)).as(module).doesNotContain("memo");
        }
    }

    @Test
    void 도우미는_공통만_알고_아무도_도우미를_모른다() throws IOException {
        assertThat(used("helper")).isSubsetOf("helper", "common", "member");
        for (String module : new String[] {"request", "allowance", "spending", "common", "member", "auth", "push", "letter", "photo", "bulletin", "memo", "admin"}) {
            assertThat(used(module)).as(module).doesNotContain("helper");
        }
    }

    @Test
    void 결정과_살림도_공통도_편지와_사진을_모른다() throws IOException {
        for (String module : new String[] {"request", "allowance", "spending", "common", "member", "auth", "push"}) {
            assertThat(used(module)).as(module).doesNotContain("letter", "photo");
        }
    }
}

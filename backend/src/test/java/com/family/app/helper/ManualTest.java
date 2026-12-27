package com.family.app.helper;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

/** 버튼 이름을 바꾸고 설명서를 고치지 않으면 도우미가 없는 버튼을 누르라고 한다. */
class ManualTest {

    /** 굵게 적었지만 화면 코드에 그대로는 없는 것. 버튼 이름이 아니거나, 이름과 숫자를 채워 만드는 버튼이다. */
    private static final Set<String> NOT_IN_CODE = Set.of("(내 이름)으로 시작하기", "(이름)에게 새 링크 만들어주기", "○월처럼 채우기",
            "+1,000원", "+5,000원", "+10,000원", "3일", "5분이 넘으면", "7일이 지나야", "가족을 만든 살림지기에게만", "결정자", "굵게",
            "그 사람에게만", "내가 쓰던 모든 기기에서 로그아웃", "승인한 살림지기가 따로", "한 명만 승인하면", "이번 달 합계 적기", "합계 ○○원 저장",
            "이 앱에서는 돈이 오가지 않아요.", "보낸 편지는 고치거나 거둬들이거나 지울 수 없어요.");

    @Test
    void 설명서에_굵게_적은_이름은_화면에_있다() throws IOException {
        StringBuilder screens = new StringBuilder();
        try (var files = Files.walk(Path.of("../app/src"))) {
            for (Path file : files.filter(f -> f.toString().matches(".*\\.tsx?")).toList()) {
                screens.append(Files.readString(file));
            }
        }
        Set<String> missing = new TreeSet<>();
        Pattern.compile("\\*\\*([^*]+)\\*\\*").matcher(Files.readString(Path.of("src/main/resources/manual.md"))).results()
                .map(m -> m.group(1)).filter(name -> screens.indexOf(name) < 0).forEach(missing::add);
        assertThat(missing).containsExactlyInAnyOrderElementsOf(NOT_IN_CODE);
    }

    /** 제목을 바꾸면 그 항목의 "이렇게도 물어요"가 말없이 빠진다. */
    @Test
    void 이렇게도_물어요의_제목은_설명서에_있다() {
        assertThat(titles("manual.md")).hasSizeGreaterThan(60).doesNotHaveDuplicates().containsAll(titles("manual-asks.md"));
    }

    private static List<String> titles(String file) {
        return ManualSearch.split(ManualSearch.read(file)).stream().map(ManualSearch.Item::title).toList();
    }
}

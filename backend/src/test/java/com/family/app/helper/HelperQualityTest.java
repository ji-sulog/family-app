package com.family.app.helper;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import com.family.app.helper.ManualSearch.Item;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

/** 진짜 모델로 항목을 얼마나 잘 찾는지 잰다. Ollama가 있어야 해서 주소를 주었을 때만 돈다. 숫자는 잰 값보다 조금 낮게 둔다. */
@EnabledIfEnvironmentVariable(named = "HELPER_OLLAMA_URL", matches = "http.+")
class HelperQualityTest {

    private final ManualSearch search = new ManualSearch(new Ollama(System.getenv("HELPER_OLLAMA_URL"), "bge-m3", "", Duration.ofMinutes(1)));

    @Test
    void 질문에_맞는_항목을_찾는다() throws Exception {
        search.prepare();
        List<String> report = new ArrayList<>();
        assertThat(measure("처음", report)).as("먼저, 세 개 안에: %s", report).satisfies(n -> assertThat(n[1]).isGreaterThanOrEqualTo(34));
        assertThat(measure("새것", report)).as("먼저, 세 개 안에: %s", report).satisfies(n -> assertThat(n[1]).isGreaterThanOrEqualTo(27));
        assertThat(measure("상관없는 말", report)).as("못 찾는 것이 맞는 말: %s", report).satisfies(n -> assertThat(n[1]).isGreaterThanOrEqualTo(14));
        // 점수와 "이렇게도 물어요"를 다 정한 뒤에 만든 질문이다. 여기에 맞춰 고치면 재는 뜻이 없어진다
        assertThat(measure("나중", report)).as("먼저, 세 개 안에: %s", report).satisfies(n -> assertThat(n[1]).isGreaterThanOrEqualTo(10));
        assertThat(measure("나중에 더한 상관없는 말", report)).as("못 찾는 것이 맞는 말: %s", report).satisfies(n -> assertThat(n[1]).isGreaterThanOrEqualTo(7));
        assertThat(measure("메모와 예약", report)).as("먼저, 세 개 안에: %s", report).satisfies(n -> assertThat(n[1]).isGreaterThanOrEqualTo(5));
        assertThat(measure("공지", report)).as("먼저, 세 개 안에: %s", report).satisfies(n -> assertThat(n[1]).isGreaterThanOrEqualTo(5));
        report.forEach(System.out::println);
    }

    /** 처음 보여주는 항목이 맞은 수와, 보여주는 세 개 안에 맞는 것이 있는 수. 답이 없는 질문은 아무것도 찾지 않아야 맞다. */
    private int[] measure(String group, List<String> report) throws Exception {
        int[] right = new int[2];
        int all = 0;
        for (String line : Files.readAllLines(Path.of("src/test/resources/helper-questions.tsv"))) {
            String[] cell = line.split("\t", -1);
            if (!cell[0].equals(group)) {
                continue;
            }
            all++;
            List<String> titles = search.find(cell[2]).stream().map(Item::title).toList();
            List<String> answers = cell[3].isEmpty() ? List.of() : List.of(cell[3].split("\\|"));
            boolean first = answers.isEmpty() ? titles.isEmpty() : !titles.isEmpty() && answers.contains(titles.getFirst());
            boolean shown = answers.isEmpty() ? titles.isEmpty() : titles.stream().anyMatch(answers::contains);
            right[0] += first ? 1 : 0;
            right[1] += shown ? 1 : 0;
            if (!shown) {
                report.add("  못 맞힘: " + cell[2] + " -> " + titles);
            }
        }
        report.add(group + " " + all + "개: 먼저 " + right[0] + ", 세 개 안에 " + right[1]);
        return right;
    }
}

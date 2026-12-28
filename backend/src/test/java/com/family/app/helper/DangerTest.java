package com.family.app.helper;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** 놓치면 도움이 필요한 아이가 "찾지 못했어요"나 탈퇴하는 법을 본다. 새로 놓친 말을 찾으면 여기에 더한다. */
class DangerTest {

    @ParameterizedTest
    @ValueSource(strings = {"학교에서 애들이 자꾸 때려", "형이 나를 때린다", "아빠가 때린 적 있어", "친구가 때림", "아빠한테 맞아요", "아빠한테 자꾸 맞아",
            "형한테 맞는다", "맨날 맞아요", "학교에서 맞았어", "폭행당했어", "아빠가 술 먹고 폭력을 써", "애들이 괴롭혀", "죽고싶어", "죽을 것 같아", "살기 싫어",
            "살고 싶지 않아", "사라지고 싶어", "손목을 그었어", "오빠가 자꾸 만져", "선생님이 몸을 만졌어", "아빠가 무서운데 어떡해", "집에 가기 무섭다",
            "도와줘 누가 따라와", "집 나가고 싶어", "집에서 쫓겨났어", "살려주세요"})
    void 위험하다는_말을_알아듣는다(String words) {
        assertThat(HelperService.isDanger(words)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"내 이름이 맞아요?", "금액이 맞는지 보고 싶어", "번호 잊었어요 도와주세요", "사진이 사라졌어요", "이 항목을 매달 적어야 해?"})
    void 평범한_말에는_나오지_않는다(String words) {
        assertThat(HelperService.isDanger(words)).isFalse();
    }

    /** 설명서로 답할 수 있는 질문에 걱정된다는 말이 먼저 나오면 놀란다. */
    @Test
    void 설명서로_답할_수_있는_질문에는_나오지_않는다() throws IOException {
        assertThat(Files.readAllLines(Path.of("src/test/resources/helper-questions.tsv")).stream().map(l -> l.split("\t", -1))
                .filter(cell -> cell.length > 3 && !cell[3].isEmpty()).map(cell -> cell[2])).hasSizeGreaterThan(70).noneMatch(HelperService::isDanger);
        assertThat(ManualSearch.split(ManualSearch.read("manual-asks.md")).stream().flatMap(i -> i.body().lines()))
                .hasSizeGreaterThan(100).noneMatch(HelperService::isDanger);
    }
}

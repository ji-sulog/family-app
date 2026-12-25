package com.family.app.letter;

import com.family.app.member.Member;

import com.fasterxml.jackson.annotation.JsonUnwrapped;

/** 편지 한 통. 봉투에 내용만 더한다. */
public record LetterView(@JsonUnwrapped LetterSummary envelope, String body) {

    static LetterView of(Letter letter, Member viewer) {
        return new LetterView(LetterSummary.of(letter, viewer), letter.getBody());
    }
}

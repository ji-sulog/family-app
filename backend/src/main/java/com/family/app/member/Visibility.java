package com.family.app.member;

import java.time.LocalDate;

/** 구성원에게 보여줄 가족 지출의 범위. */
public enum Visibility {

    /** 공동 지출과 내 용돈만 */
    SHARED_ONLY,
    /** 모든 카테고리와 합계 */
    FULL;

    private static final int EIGHTH_GRADE_AGE = 14;

    /** 중2가 되는 해(만 14세가 되는 해)부터 전체 공개를 권한다. 정하는 건 살림지기다. */
    public static Visibility recommendedFor(LocalDate birthDate, int year) {
        return year - birthDate.getYear() >= EIGHTH_GRADE_AGE ? FULL : SHARED_ONLY;
    }
}

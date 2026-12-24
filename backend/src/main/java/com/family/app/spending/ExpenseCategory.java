package com.family.app.spending;

import java.util.Arrays;
import java.util.List;

/** 지출 카테고리. 공동 지출인지는 카테고리가 스스로 안다. */
public enum ExpenseCategory {

    LIVING("생활비", false),
    EDUCATION("교육비", false),
    HOUSING("주거·통신", false),
    DINING("외식·여가", true),
    TRAVEL("여행", true),
    OCCASION("경조사·선물", true),
    ETC("기타", false);

    private final String label;
    private final boolean shared;

    ExpenseCategory(String label, boolean shared) {
        this.label = label;
        this.shared = shared;
    }

    static List<ExpenseCategory> shared() {
        return Arrays.stream(values()).filter(c -> c.shared).toList();
    }

    public String label() {
        return label;
    }
}

package com.family.app.member;

/** 가족관계가 아니라 집에서 맡은 일. 용돈을 받는 삼촌도 구성원이다. */
public enum Role {

    /** 살림지기. 용돈과 공개 범위를 결정하고 살림을 적는다. */
    KEEPER,
    /** 구성원. 용돈을 부탁하고 의제를 올린다. */
    MEMBER
}

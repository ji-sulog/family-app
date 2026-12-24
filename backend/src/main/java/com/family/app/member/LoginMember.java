package com.family.app.member;

import java.io.Serializable;

/** 세션에 담는 전부. 역할과 공개 범위는 담지 않고 요청마다 DB에서 읽는다. */
public record LoginMember(Long id, int loginVersion, boolean hasPin) implements Serializable {
}

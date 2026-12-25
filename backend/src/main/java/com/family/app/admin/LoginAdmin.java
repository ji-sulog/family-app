package com.family.app.admin;

import java.io.Serializable;
import java.util.UUID;

/**
 * 관리자의 세션에 담는 전부. LoginMember가 아니므로 가족용 API에서는 로그인하지 않은 사람이다.
 *
 * @param credential 로그인할 때 쓴 아이디와 비밀번호의 표시. 환경 변수를 바꾸거나 비우면 옛 로그인도 끊긴다.
 */
record LoginAdmin(UUID credential) implements Serializable {
}

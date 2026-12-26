package com.family.app.push;

import java.util.List;

/**
 * 가족에게 알릴 일. 트랜잭션 안에서 이벤트로 내면 커밋된 뒤에만 나간다.
 *
 * @param text 잠금 화면에 보일 수 있으므로 금액, 이유, 제목, 편지 내용은 넣지 않는다
 * @param path 누르면 열 화면
 */
public record Notice(List<Long> memberIds, String text, String path) {
}

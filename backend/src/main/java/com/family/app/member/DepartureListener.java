package com.family.app.member;

/**
 * 사람이 나가거나 가족이 탈퇴할 때 모듈마다 자기 표를 정리한다. 공통은 누가 구현했는지 모른다.
 * 부르는 쪽의 트랜잭션에서 돌므로 하나라도 실패하면 모두 되돌아간다.
 */
public interface DepartureListener {

    /** 나갈 수 없는 까닭이 있으면 예외를 던진다. */
    default void onLeave(Member member) {
    }

    default void onFamilyDelete(Long familyId) {
    }
}

package com.family.app.request;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.family.app.common.DomainException;
import com.family.app.member.Member;
import com.family.app.member.Role;
import com.family.app.member.Visibility;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class FamilyRequestTest {

    static final Instant NOW = Instant.parse("2026-12-24T06:00:00Z");

    final Member mom = new Member(1L, 1L, Role.KEEPER, "엄마", null, null);
    final Member dad = new Member(2L, 1L, Role.KEEPER, "아빠", null, null);
    final Member child = new Member(3L, 1L, Role.MEMBER, "민준", LocalDate.of(2012, 5, 10), Visibility.FULL);
    final Member neighbor = new Member(5L, 2L, Role.KEEPER, "옆집 엄마", null, null);

    FamilyRequest allowance(Member requester, List<Member> approvers, FamilyRequest previous) {
        return FamilyRequest.allowance(requester, approvers, "준비물", 3_000, null, previous, UUID.randomUUID(), NOW);
    }

    FamilyRequest allowance() {
        return allowance(child, List.of(mom, dad), null);
    }

    @Test
    void 살림지기_한_명이_승인하면_승인되고_이력이_남는다() {
        FamilyRequest request = allowance();

        request.decide(mom, Decision.APPROVED, "준비물 잘 챙겨가", NOW);

        assertThat(request.getStatus()).isEqualTo(RequestStatus.APPROVED);
        assertThat(request.getApprovers().getFirst())
                .extracting(RequestApprover::getDecision, RequestApprover::getComment, RequestApprover::getDecidedAt)
                .containsExactly(Decision.APPROVED, "준비물 잘 챙겨가", NOW);
        assertThat(request.getApprovers().getLast().getDecision()).isNull();
    }

    @Test
    void 한_명이_반려하면_반려된다() {
        FamilyRequest request = allowance();

        request.decide(dad, Decision.REJECTED, "어제 받았잖아", NOW);

        assertThat(request.getStatus()).isEqualTo(RequestStatus.REJECTED);
    }

    @ParameterizedTest
    @EnumSource(Decision.class)
    void 끝난_요청은_다시_결정할_수_없다(Decision first) {
        FamilyRequest request = allowance();
        request.decide(mom, first, "이유", NOW);
        RequestStatus ended = request.getStatus();

        assertThatThrownBy(() -> request.decide(dad, Decision.APPROVED, null, NOW)).isInstanceOf(DomainException.class);
        assertThatThrownBy(() -> request.decide(dad, Decision.REJECTED, "이유", NOW)).isInstanceOf(DomainException.class);

        assertThat(request.getStatus()).isEqualTo(ended);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "  "})
    void 이유_없이_반려하면_대기로_남는다(String comment) {
        FamilyRequest request = allowance();

        assertThatThrownBy(() -> request.decide(mom, Decision.REJECTED, comment, NOW))
                .isInstanceOf(DomainException.class);

        assertThat(request.getStatus()).isEqualTo(RequestStatus.PENDING);
        assertThat(request.getApprovers().getFirst().getDecision()).isNull();
    }

    @Test
    void 결정자가_아니면_결정할_수_없다() {
        FamilyRequest request = allowance();

        assertThatThrownBy(() -> request.decide(child, Decision.APPROVED, null, NOW)).isInstanceOf(DomainException.class);
        assertThatThrownBy(() -> request.decide(neighbor, Decision.APPROVED, null, NOW)).isInstanceOf(DomainException.class);

        assertThat(request.getStatus()).isEqualTo(RequestStatus.PENDING);
    }

    @Test
    void 살림지기는_용돈을_요청할_수_없고_다른_가족은_결정자가_될_수_없다() {
        assertThatThrownBy(() -> allowance(mom, List.of(dad), null)).isInstanceOf(DomainException.class);
        assertThatThrownBy(() -> allowance(child, List.of(neighbor), null)).isInstanceOf(DomainException.class);
        assertThatThrownBy(() -> allowance(child, List.of(), null)).isInstanceOf(DomainException.class);
    }

    @Test
    void 대기_중이거나_승인된_요청은_재요청할_수_없다() {
        FamilyRequest pending = allowance();
        assertThatThrownBy(() -> allowance(child, List.of(mom), pending)).isInstanceOf(DomainException.class);

        pending.decide(mom, Decision.APPROVED, null, NOW);
        assertThatThrownBy(() -> allowance(child, List.of(mom), pending)).isInstanceOf(DomainException.class);
    }
}

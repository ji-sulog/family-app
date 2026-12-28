package com.family.app.bulletin;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import com.family.app.member.Member;

/**
 * @param past 붙여두기로 한 날이 지났는지
 * @param checked 확인한 가족의 이름. 올린 사람은 넣지 않는다
 * @param waiting 아직 확인하지 않은 가족의 이름
 * @param myTurn 내가 확인할 차례인지
 */
record BulletinView(Long id, Long authorId, String authorName, String body, LocalDate showUntil, Instant postedAt,
        boolean past, List<String> checked, List<String> waiting, boolean myTurn, boolean canRemove) {

    /** @param family 지금 앱을 쓰는 가족. 나간 사람은 세지 않는다 */
    static BulletinView of(Bulletin b, Set<Long> checkedIds, List<Member> family, Member viewer, LocalDate today) {
        List<Member> readers = family.stream().filter(m -> !b.isWrittenBy(m)).toList();
        boolean past = b.isPast(today);
        return new BulletinView(b.getId(), b.getAuthor().getId(), b.getAuthor().getName(), b.getBody(), b.getShowUntil(), b.getPostedAt(), past,
                readers.stream().filter(m -> checkedIds.contains(m.getId())).map(Member::getName).toList(),
                readers.stream().filter(m -> !checkedIds.contains(m.getId())).map(Member::getName).toList(),
                !past && !b.isWrittenBy(viewer) && !checkedIds.contains(viewer.getId()), b.isRemovableBy(viewer));
    }
}

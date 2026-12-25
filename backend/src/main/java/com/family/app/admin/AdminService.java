package com.family.app.admin;

import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

import com.family.app.admin.AdminAuditRepository.AuditView;
import com.family.app.auth.InvitationService;
import com.family.app.auth.InvitationService.InvitationView;
import com.family.app.common.DomainException;
import com.family.app.common.DomainException.Kind;
import com.family.app.letter.Letter;
import com.family.app.member.Family;
import com.family.app.member.FamilyRepository;
import com.family.app.member.Member;
import com.family.app.member.MemberRepository;
import com.family.app.member.MemberService;
import com.family.app.member.MemberService.MemberView;
import com.family.app.request.RequestReader;
import com.family.app.request.RequestView;
import com.family.app.spending.SpendingService;
import com.family.app.spending.SpendingView;

import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 보고 바로잡기만 한다. 규칙은 가족이 쓰는 서비스에 있고, 여기서는 누구인지 찾아 기록을 남긴다.
 * 기록과 하는 일은 한 트랜잭션이라, 기록하지 못하면 바꾼 것도 되돌아간다.
 */
@Service
class AdminService {

    record FamilySummary(Long id, String name, List<String> memberNames) {
    }

    record FamilyView(Long id, String name, List<MemberView> members, List<RequestView> requests, SpendingView spending,
            List<Envelope> letters) {
    }

    /** 편지의 겉봉. 내용은 openLetter로 한 통씩 열고, 열 때마다 기록이 남는다. */
    record Envelope(Long id, String senderName, Long replyToId, Instant sentAt, List<Recipient> recipients) {

        record Recipient(Long memberId, String name, Instant readAt) {
        }

        static Envelope of(Letter l) {
            return new Envelope(l.getId(), l.getSender().getName(), l.getReplyToId(), l.getSentAt(), l.getRecipients().stream()
                    .map(r -> new Recipient(r.getMember().getId(), r.getMember().getName(), r.getReadAt()))
                    .sorted(Comparator.comparing(Recipient::memberId)).toList());
        }
    }

    record LetterBody(String body) {
    }

    private final AdminFamilyRepository search;
    private final AdminAuditRepository audits;
    private final AdminLetterRepository letters;
    private final FamilyRepository families;
    private final MemberRepository members;
    private final MemberService memberService;
    private final InvitationService invitationService;
    private final RequestReader requestReader;
    private final SpendingService spendingService;
    private final Clock clock;

    AdminService(AdminFamilyRepository search, AdminAuditRepository audits, AdminLetterRepository letters,
            FamilyRepository families, MemberRepository members, MemberService memberService, InvitationService invitationService,
            RequestReader requestReader, SpendingService spendingService, Clock clock) {
        this.search = search;
        this.audits = audits;
        this.letters = letters;
        this.families = families;
        this.members = members;
        this.memberService = memberService;
        this.invitationService = invitationService;
        this.requestReader = requestReader;
        this.spendingService = spendingService;
        this.clock = clock;
    }

    /** shortcut: 50집까지만 보여준다. 이름으로 좁힐 수 없을 만큼 늘면 페이지를 나눈다. */
    @Transactional(readOnly = true)
    List<FamilySummary> search(String word) {
        List<Family> found = search.search(word.strip(), Limit.of(50));
        var names = members.findByFamilyIdInOrderById(found.stream().map(Family::getId).toList()).stream()
                .collect(Collectors.groupingBy(Member::getFamilyId, Collectors.mapping(Member::getName, Collectors.toList())));
        return found.stream().map(f -> new FamilySummary(f.getId(), f.getName(), names.getOrDefault(f.getId(), List.of()))).toList();
    }

    /** shortcut: 편지는 최근 100통까지만 보여준다. 더 오래된 것을 찾을 일이 생기면 페이지를 나눈다. */
    @Transactional
    FamilyView open(Long familyId, YearMonth month) {
        Family family = families.findById(familyId)
                .orElseThrow(() -> new DomainException(Kind.NOT_FOUND, "가족을 찾을 수 없어요."));
        record(AdminAction.VIEW_FAMILY, familyId, null);
        return new FamilyView(familyId, family.getName(), memberService.everyone(familyId),
                requestReader.everything(familyId), spendingService.everything(familyId, month),
                letters.findByFamily(familyId, Limit.of(100)).stream().map(Envelope::of).toList());
    }

    /** 받은 사람의 읽은 시각은 바꾸지 않는다. */
    @Transactional
    LetterBody openLetter(Long letterId) {
        Letter letter = letters.findById(letterId)
                .orElseThrow(() -> new DomainException(Kind.NOT_FOUND, "편지를 찾을 수 없어요."));
        record(AdminAction.OPEN_LETTER, letter.getSender().getFamilyId(), letterId);
        return new LetterBody(letter.getBody());
    }

    @Transactional
    List<MemberView> rename(Long memberId, String name) {
        Member member = lock(memberId);
        record(AdminAction.RENAME_MEMBER, member.getFamilyId(), memberId);
        memberService.rename(member, name);
        return memberService.everyone(member.getFamilyId());
    }

    @Transactional
    List<MemberView> remove(Long memberId) {
        Member member = lock(memberId);
        record(AdminAction.REMOVE_MEMBER, member.getFamilyId(), memberId);
        memberService.remove(member);
        return memberService.everyone(member.getFamilyId());
    }

    @Transactional
    InvitationView issueLink(Long memberId, boolean replace) {
        Member member = lock(memberId);
        record(AdminAction.ISSUE_LINK, member.getFamilyId(), memberId);
        return invitationService.issue(member, replace);
    }

    @Transactional
    void endLogins(Long memberId) {
        Member member = lock(memberId);
        record(AdminAction.END_LOGINS, member.getFamilyId(), memberId);
        invitationService.endLogins(memberId);
    }

    /** shortcut: 최근 200건만 보여준다. 더 오래된 것을 찾을 일이 생기면 페이지를 나눈다. */
    @Transactional(readOnly = true)
    List<AuditView> audits() {
        return audits.findLatest(Limit.of(200));
    }

    /** 먼저 읽고 나서 잠그면, 기다리는 사이 바뀐 것(방금 들어온 사람)을 옛 값으로 보게 된다. 그래서 처음부터 잠그고 읽는다. */
    private Member lock(Long memberId) {
        return members.findByIdForUpdate(memberId)
                .orElseThrow(() -> new DomainException(Kind.NOT_FOUND, "구성원을 찾을 수 없어요."));
    }

    private void record(AdminAction action, Long familyId, Long targetId) {
        audits.save(new AdminAudit(action, familyId, targetId, clock.instant()));
    }
}

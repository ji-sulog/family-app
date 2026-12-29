package com.family.app.admin;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import com.family.app.admin.AdminAuditRepository.AuditView;
import com.family.app.admin.AdminFamilyRepository.Login;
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
import com.family.app.photo.Photo;
import com.family.app.photo.PhotoStore;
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

    /** 이름과 구성원이 같은 집이 많아서 로그인 아이디로 구분한다. */
    record FamilySummary(Long id, String name, List<String> memberNames, List<String> loginIds) {
    }

    /** @param loginIds 구성원 번호별 로그인 아이디. 없는 사람은 로그아웃하면 새 링크가 있어야 돌아온다. */
    record FamilyView(Long id, String name, List<MemberView> members, Map<Long, String> loginIds, List<RequestView> requests,
            SpendingView spending, List<Envelope> letters, List<PhotoNote> photos, List<BulletinNote> bulletins) {
    }

    /** 편지의 겉봉. 내용은 openLetter로 한 통씩 열고, 열 때마다 기록이 남는다. */
    record Envelope(Long id, String senderName, Long replyToId, Instant sentAt, Instant arrivesAt, List<Recipient> recipients) {

        record Recipient(Long memberId, String name, Instant readAt) {
        }

        static Envelope of(Letter l) {
            return new Envelope(l.getId(), l.getSender().getName(), l.getReplyToId(), l.getSentAt(), l.getArrivesAt(), l.getRecipients().stream()
                    .map(r -> new Recipient(r.getMember().getId(), r.getMember().getName(), r.getReadAt()))
                    .sorted(Comparator.comparing(Recipient::memberId)).toList());
        }
    }

    /** 사진의 기록. 그림은 openPhoto로 한 장씩 열고, 열 때마다 기록이 남는다. */
    record PhotoNote(Long id, String uploaderName, String caption, Instant uploadedAt) {
    }

    /** 가족 모두가 보는 글이라 편지와 달리 목록에서 바로 읽는다. */
    record BulletinNote(Long id, String authorName, String body, LocalDate showUntil, Instant postedAt) {
    }

    record LetterBody(String body) {
    }

    private final AdminFamilyRepository search;
    private final AdminAuditRepository audits;
    private final AdminLetterRepository letters;
    private final AdminPhotoRepository photos;
    private final PhotoStore photoStore;
    private final AdminBulletinRepository bulletins;
    private final FamilyRepository families;
    private final MemberRepository members;
    private final MemberService memberService;
    private final InvitationService invitationService;
    private final RequestReader requestReader;
    private final SpendingService spendingService;
    private final Clock clock;

    AdminService(AdminFamilyRepository search, AdminAuditRepository audits, AdminLetterRepository letters,
            AdminPhotoRepository photos, PhotoStore photoStore, AdminBulletinRepository bulletins, FamilyRepository families, MemberRepository members,
            MemberService memberService, InvitationService invitationService,
            RequestReader requestReader, SpendingService spendingService, Clock clock) {
        this.search = search;
        this.audits = audits;
        this.letters = letters;
        this.photos = photos;
        this.photoStore = photoStore;
        this.bulletins = bulletins;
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
        // PostgreSQL은 NUL 문자를 받지 않는다
        List<Family> found = search.search(word.replace("\0", "").strip(), Limit.of(50));
        List<Long> ids = found.stream().map(Family::getId).toList();
        var names = members.findByFamilyIdInAndLeftAtIsNullOrderById(ids).stream()
                .collect(Collectors.groupingBy(Member::getFamilyId, Collectors.mapping(Member::getName, Collectors.toList())));
        var logins = search.findLogins(ids).stream()
                .collect(Collectors.groupingBy(Login::getFamilyId, Collectors.mapping(Login::getLoginId, Collectors.toList())));
        return found.stream().map(f -> new FamilySummary(f.getId(), f.getName(), names.getOrDefault(f.getId(), List.of()),
                logins.getOrDefault(f.getId(), List.of()))).toList();
    }

    /** shortcut: 편지, 사진, 공지는 최근 100개까지만 보여준다. 더 오래된 것을 찾을 일이 생기면 페이지를 나눈다. */
    @Transactional
    FamilyView open(Long familyId, YearMonth month) {
        Family family = families.findById(familyId)
                .orElseThrow(() -> new DomainException(Kind.NOT_FOUND, "가족을 찾을 수 없어요."));
        record(AdminAction.VIEW_FAMILY, familyId, null);
        return new FamilyView(familyId, family.getName(), memberService.everyone(familyId),
                search.findLogins(List.of(familyId)).stream().collect(Collectors.toMap(Login::getMemberId, Login::getLoginId)),
                requestReader.everything(familyId), spendingService.everything(familyId, month),
                letters.findByFamily(familyId, Limit.of(100)).stream().map(Envelope::of).toList(),
                photos.findByFamilyIdOrderByIdDesc(familyId, Limit.of(100)).stream()
                        .map(p -> new PhotoNote(p.getId(), p.getUploader().getName(), p.getCaption(), p.getUploadedAt())).toList(),
                bulletins.findByFamilyIdOrderByIdDesc(familyId, Limit.of(100)).stream()
                        .map(b -> new BulletinNote(b.getId(), b.getAuthor().getName(), b.getBody(), b.getShowUntil(), b.getPostedAt())).toList());
    }

    @Transactional
    byte[] openPhoto(Long photoId) {
        Photo photo = photos.findById(photoId)
                .orElseThrow(() -> new DomainException(Kind.NOT_FOUND, "사진을 찾을 수 없어요."));
        record(AdminAction.OPEN_PHOTO, photo.getFamilyId(), photoId);
        return photoStore.findFull(photoId).orElseThrow();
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
        return members.findByIdForUpdate(memberId).filter(m -> !m.hasLeft())
                .orElseThrow(() -> new DomainException(Kind.NOT_FOUND, "구성원을 찾을 수 없어요."));
    }

    private void record(AdminAction action, Long familyId, Long targetId) {
        audits.save(new AdminAudit(action, familyId, targetId, clock.instant()));
    }
}

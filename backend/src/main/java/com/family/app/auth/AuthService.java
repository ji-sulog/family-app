package com.family.app.auth;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import com.family.app.common.DomainException;
import com.family.app.common.DomainException.Kind;
import com.family.app.member.Family;
import com.family.app.member.FamilyRepository;
import com.family.app.member.LoginMember;
import com.family.app.member.Member;
import com.family.app.member.MemberRepository;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class AuthService {

    private static final Duration LOCK = Duration.ofMinutes(10);

    private final AccountRepository accounts;
    private final InvitationRepository invitations;
    private final FamilyRepository families;
    private final MemberRepository members;
    private final PinRepository pins;
    private final InvitationService invitationService;
    private final PasswordEncoder encoder;
    private final Clock clock;
    private final String unknownUserHash;

    AuthService(AccountRepository accounts, InvitationRepository invitations, FamilyRepository families,
            MemberRepository members, PinRepository pins, InvitationService invitationService, PasswordEncoder encoder, Clock clock) {
        this.accounts = accounts;
        this.invitations = invitations;
        this.families = families;
        this.members = members;
        this.pins = pins;
        this.invitationService = invitationService;
        this.encoder = encoder;
        this.clock = clock;
        this.unknownUserHash = encoder.encode("no-such-user");
    }

    /** 가족을 만든 사람이 첫 번째 살림지기가 된다. */
    @Transactional
    LoginMember createFamily(AuthRequests.CreateFamily cmd) {
        Family family = families.save(new Family(cmd.familyName().strip()));
        Member keeper = members.save(Member.keeper(family.getId(), cmd.name().strip()));
        keeper.join(clock.instant());
        accounts.saveAndFlush(new Account(keeper.getId(), cmd.loginId(), encoder.encode(cmd.password())));
        return enter(keeper, cmd.pin());
    }

    /** @param lastJoinedAt 지난번 링크로 들어온 때. 다른 사람이 내 링크로 먼저 들어왔는지 본인이 알 수 있게 한다. 처음이면 null */
    record InvitedView(String familyName, String name, Instant lastJoinedAt) {
    }

    /** 링크를 열면 누구의 자리인지 보여준다. 보기만 해서는 링크를 쓴 것이 아니다. */
    @Transactional(readOnly = true)
    InvitedView invited(String token) {
        Invitation invitation = usable(invitations.findByCodeHash(InvitationToken.hash(token)));
        Member member = members.findById(invitation.getMemberId()).orElseThrow();
        return new InvitedView(families.findById(member.getFamilyId()).orElseThrow().getName(), member.getName(),
                member.getJoinedAt());
    }

    /** 링크마다 들어올 사람이 정해져 있다. 누구로 시작할지는 요청이 아니라 링크가 정하고, 한 번만 쓸 수 있다. */
    @Transactional
    LoginMember join(AuthRequests.Join cmd) {
        String hash = InvitationToken.hash(cmd.token());
        // 링크 만들기, 등록 지우기와 같은 순서로 사람을 먼저 잠근다. 기다리는 사이에 링크가 바뀌었을 수 있어 그 뒤에 본다
        Optional<Member> locked = invitations.findMemberId(hash).flatMap(members::findByIdForUpdate);
        invitations.delete(usable(invitations.findByCodeHashForUpdate(hash)));
        Member member = locked.orElseThrow();
        member.join(clock.instant());
        return enter(member, cmd.pin());
    }

    private Invitation usable(Optional<Invitation> invitation) {
        return invitation.filter(i -> !i.isExpired(clock.instant())).orElseThrow(
                () -> new DomainException(Kind.INVALID, "이미 썼거나, 기간이 지났거나, 새 링크로 바뀐 링크예요. 가장 나중에 받은 링크를 눌러보고, 안 되면 가족에게 새 링크를 부탁해주세요."));
    }

    /** 들어올 때마다 숫자 4자리를 새로 정한다. 그래서 잊어버려도 다시 들어오기만 하면 된다. */
    private LoginMember enter(Member member, String pin) {
        pins.set(member.getId(), encoder.encode(pin));
        return new LoginMember(member.getId(), member.getLoginVersion(), true);
    }

    /**
     * 다섯 번 틀리면 모든 기기에서 로그아웃한다. 틀린 횟수를 남겨야 하므로 트랜잭션을 걸지 않는다.
     * 맞히면 이 기기에서 틀린 횟수(ownFailures)만 돌려받는다. 0으로 되돌리면, 주인이 자기 폰을 열 때마다
     * 남의 손에 있는 다른 기기도 다시 다섯 번을 얻는다.
     */
    void unlock(Member me, String number, int ownFailures) {
        if (!pins.existsById(me.getId())) {
            return; // 들어올 때 반드시 정하므로, 번호가 없는 사람은 개발용 예시 가족뿐이다
        }
        if (pins.useTry(me.getId()) == 0) {
            throw loggedOut(me);
        }
        Pin pin = pins.findById(me.getId()).orElseThrow();
        if (encoder.matches(number, pin.getPinHash())) {
            pins.giveBack(me.getId(), ownFailures + 1);
            return;
        }
        if (pin.triesLeft() <= 0) {
            throw loggedOut(me);
        }
        throw new DomainException(Kind.INVALID, "번호가 달라요. " + pin.triesLeft() + "번 더 해볼 수 있어요.");
    }

    private DomainException loggedOut(Member me) {
        invitationService.endLogins(me.getId());
        return new DomainException(Kind.UNAUTHENTICATED, "다섯 번 틀려서 로그아웃했어요. 다시 들어와서 번호를 새로 정해주세요.");
    }

    boolean hasPassword(Member me) {
        return members.hasPassword(me.getId());
    }

    String loginId(Member me) {
        return accounts.findById(me.getId()).map(Account::getLoginId).orElse(null);
    }

    /** 실패 횟수를 남겨야 하므로 트랜잭션을 걸지 않는다. 예외로 롤백되면 횟수도 사라진다. */
    LoginMember login(AuthRequests.Login cmd) {
        Optional<Account> found = accounts.findByLoginId(cmd.loginId().strip().toLowerCase());
        if (found.isEmpty()) {
            // 없는 아이디도 같은 시간이 걸리게 해서 아이디가 있는지 짐작하지 못하게 한다
            encoder.matches(cmd.password(), unknownUserHash);
            throw wrong();
        }
        Account account = found.get();
        if (!matches(account, cmd.password())) {
            throw wrong();
        }
        return enter(members.findById(account.getMemberId()).orElseThrow(), cmd.pin());
    }

    private boolean matches(Account account, String password) {
        Instant now = clock.instant();
        if (accounts.useTry(account.getMemberId(), now, now.plus(LOCK)) == 0) {
            throw new DomainException(Kind.TOO_MANY, "여러 번 틀려서 잠시 잠겼어요. 10분 뒤에 다시 해주세요.");
        }
        if (!encoder.matches(password, account.getPasswordHash())) {
            return false;
        }
        accounts.clearFailures(account.getMemberId());
        return true;
    }

    /**
     * 바꾸면 이 기기만 남기고 모두 로그아웃하고, 내가 만들어 둔 링크도 버린다. 틀린 횟수를 남겨야 하므로 트랜잭션을 걸지 않고, 로그아웃을 먼저 한다.
     * 그 사이에 멈춰도 옛 비밀번호로 들어온 기기가 남지 않는다.
     *
     * @param byLink 방금 새 링크로 들어왔으면 지금 비밀번호를 묻지 않는다. 비밀번호까지 잊은 사람이 되찾는 길이다.
     */
    LoginMember changePassword(Member me, AuthRequests.ChangePassword cmd, boolean byLink) {
        Account account = accounts.findById(me.getId())
                .orElseThrow(() -> new DomainException(Kind.FORBIDDEN, "비밀번호 없이 링크로 들어오는 사람이에요."));
        if (!byLink && (cmd.current() == null || !matches(account, cmd.current()))) {
            throw new DomainException(Kind.INVALID, "지금 비밀번호가 맞지 않아요.");
        }
        invitationService.endLogins(me.getId());
        accounts.changePassword(me.getId(), encoder.encode(cmd.password()));
        return new LoginMember(me.getId(), members.findById(me.getId()).orElseThrow().getLoginVersion(), true);
    }

    private static DomainException wrong() {
        return new DomainException(Kind.UNAUTHENTICATED, "아이디나 비밀번호가 맞지 않아요.");
    }
}

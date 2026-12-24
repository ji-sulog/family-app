package com.family.app.auth;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import com.family.app.common.DomainException;
import com.family.app.common.DomainException.Kind;
import com.family.app.member.Family;
import com.family.app.member.FamilyRepository;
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
    private final PasswordEncoder encoder;
    private final Clock clock;
    private final String unknownUserHash;

    AuthService(AccountRepository accounts, InvitationRepository invitations, FamilyRepository families,
            MemberRepository members, PasswordEncoder encoder, Clock clock) {
        this.accounts = accounts;
        this.invitations = invitations;
        this.families = families;
        this.members = members;
        this.encoder = encoder;
        this.clock = clock;
        this.unknownUserHash = encoder.encode("no-such-user");
    }

    /** 가족을 만든 사람이 첫 번째 부모가 된다. */
    @Transactional
    Long createFamily(AuthRequests.CreateFamily cmd) {
        Family family = families.save(new Family(cmd.familyName().strip()));
        Member parent = members.save(Member.parent(family.getId(), cmd.name().strip()));
        return open(parent, cmd.loginId(), cmd.password());
    }

    /** 부모가 등록해둔 구성원으로 가입한다. 코드는 한 번만 쓸 수 있다. */
    @Transactional
    Long join(AuthRequests.Join cmd) {
        Invitation invitation = invitations.findByCodeHashForUpdate(InvitationCode.hash(cmd.code()))
                .filter(i -> !i.isExpired(clock.instant()))
                .orElseThrow(() -> new DomainException(Kind.INVALID, "초대 코드가 틀렸거나 기간이 지났어요."));
        Member member = members.findById(invitation.getMemberId()).orElseThrow();
        invitations.delete(invitation);
        return open(member, cmd.loginId(), cmd.password());
    }

    private Long open(Member member, String loginId, String password) {
        member.join(clock.instant());
        accounts.saveAndFlush(new Account(member.getId(), loginId, encoder.encode(password)));
        return member.getId();
    }

    /** 실패 횟수를 남겨야 하므로 트랜잭션을 걸지 않는다. 예외로 롤백되면 횟수도 사라진다. */
    Long login(AuthRequests.Login cmd) {
        Optional<Account> found = accounts.findByLoginId(cmd.loginId().strip().toLowerCase());
        if (found.isEmpty()) {
            // 없는 아이디도 같은 시간이 걸리게 해서 아이디가 있는지 짐작하지 못하게 한다
            encoder.matches(cmd.password(), unknownUserHash);
            throw wrong();
        }
        Account account = found.get();
        Instant now = clock.instant();
        if (account.isLocked(now)) {
            throw new DomainException(Kind.TOO_MANY, "여러 번 틀려서 잠시 잠겼어요. 10분 뒤에 다시 해주세요.");
        }
        if (!encoder.matches(cmd.password(), account.getPasswordHash())) {
            accounts.recordFailure(account.getMemberId(), now.plus(LOCK));
            throw wrong();
        }
        if (account.getFailedCount() > 0) {
            accounts.clearFailures(account.getMemberId());
        }
        return account.getMemberId();
    }

    private static DomainException wrong() {
        return new DomainException(Kind.UNAUTHENTICATED, "아이디나 비밀번호가 맞지 않아요.");
    }
}

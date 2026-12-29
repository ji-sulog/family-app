import { useLocalSearchParams } from 'expo-router';
import { useState } from 'react';
import { Image, type TextStyle } from 'react-native';
import { adminApi, type Envelope, type FamilyDetail, useAdminLogins } from '../../admin';
import { ApiError, type FamilyRequest, type Invitation, type Member, type Spending } from '../../api';
import { TYPE } from '../../components/RequestCard';
import { Text } from '../../components/Text';
import { useToast } from '../../components/Toast';
import { Button, Card, ErrorText, Field, IconButton, Label, LoadState, Row, Screen, Section, Sub } from '../../components/ui';
import { addMonth, changeNote, dateName, dateTime, josa, monthName, thisMonth, won } from '../../format';
import { useLoad, useSubmit } from '../../hooks';
import { useShare, WEB_URL } from '../../share';
import { colors } from '../../theme';

const STATUS: Record<FamilyRequest['status'], string> = { PENDING: '대기', APPROVED: '승인', REJECTED: '거절', WITHDRAWN: '거둠' };

export default function AdminFamily() {
  const { id } = useLocalSearchParams<{ id: string }>();
  // 달을 넘겨도 화면을 새로 만들지 않는다. 방금 만든 초대 링크는 다시 볼 수 없어서 사라지면 안 된다
  const [month, setMonth] = useState({ value: thisMonth(), moves: 0 });
  const { data, error, reload } = useLoad(() => adminApi.family(id, month.value),
    { version: useAdminLogins() + month.moves, evenLocked: true });
  const [edited, setEdited] = useState<{ members: Member[]; from: FamilyDetail }>();
  const members = edited && edited.from === data ? edited.members : data?.members;

  return (
    <Screen title={data?.name ?? '가족'} sub={`${id}번 가족`} back="/admin" onRefresh={reload}>
      <LoadState loaded={!!data} error={error} onRetry={reload} />
      {data && members && (
        <>
          <Section title={`구성원 ${members.length}명`}>
            {members.map((m) => <MemberCard key={m.id} member={m} loginId={data.loginIds[m.id]} onChange={(next) => setEdited({ members: next, from: data })} />)}
          </Section>
          <SpendingSection spending={data.spending}
            onMonth={(step) => setMonth((now) => ({ value: addMonth(data.spending.month, step), moves: now.moves + 1 }))} />
          <Section title={data.requests.filter((r) => r.status !== 'PENDING').length === 100 ? '대기 중인 요청과 최근에 끝난 100건' : `요청 ${data.requests.length}건`}>
            {data.requests.map((r) => <RequestHistory key={r.id} request={r} />)}
          </Section>
          <Section title={data.letters.length === 100 ? '최근 편지 100통' : `편지 ${data.letters.length}통`}>
            {data.letters.map((l) => <LetterCard key={l.id} letter={l} />)}
          </Section>
          <Section title={data.photos.length === 100 ? '최근 사진 100장' : `사진 ${data.photos.length}장`}>
            {data.photos.map((p) => <PhotoCard key={p.id} photo={p} />)}
          </Section>
          <Section title={data.bulletins.length === 100 ? '최근 공지 100개' : `공지 ${data.bulletins.length}개`}>
            {data.bulletins.map((b) => (
              <Card key={b.id}>
                <Label>{josa(b.authorName, '이', '가')} 올린 공지</Label>
                <Sub>{b.id}번 · {dateTime(b.postedAt)} · {dateName(b.showUntil)}까지</Sub>
                <Text selectable style={{ color: colors.ink, fontSize: 15, lineHeight: 22 }}>{b.body}</Text>
              </Card>
            ))}
          </Section>
        </>
      )}
    </Screen>
  );
}

function MemberCard({ member: m, loginId, onChange }: { member: Member; loginId?: string; onChange: (members: Member[]) => void }) {
  const toast = useToast();
  const share = useShare();
  const [doing, setDoing] = useState<'rename' | 'remove' | 'link' | 'logout'>();
  const { busy, error, submit } = useSubmit(doing);
  const [name, setName] = useState(m.name);
  const [alive, setAlive] = useState<string>();
  const [invitation, setInvitation] = useState<Invitation>();
  const link = invitation && `${WEB_URL}/join#${invitation.token}`;

  const start = (next: typeof doing) => {
    setDoing(next);
    setName(m.name);
    setAlive(undefined);
  };
  const finish = (message: string) => {
    setDoing(undefined);
    toast(message);
  };
  const makeLink = () => submit(async () => {
    try {
      setInvitation(await adminApi.issueLink(m.id, !!alive));
      setDoing(undefined);
    } catch (e) {
      if (!(e instanceof ApiError && e.status === 409)) throw e;
      setAlive(e.message);
    }
  });

  return (
    <Card>
      <Label>{m.name}</Label>
      <Sub>
        {m.id}번 · {m.role === 'KEEPER' ? '살림지기' : `구성원 · ${m.visibility === 'FULL' ? '전체 공개' : '공동 지출만'}`}
        {m.joinedAt ? ` · ${dateTime(m.joinedAt)}에 들어옴` : ' · 들어온 적 없음'}
        {`\n${loginId ? `아이디 ${loginId}` : '아이디 없음'}`}
      </Sub>

      {!doing && (
        <Row>
          <Button kind="plain" grow={false} label="이름 고치기" onPress={() => start('rename')} />
          <Button kind="plain" grow={false} label="초대 링크 만들기" onPress={() => start('link')} />
          {m.joined ? <Button kind="plain" grow={false} label="모든 기기 로그아웃" onPress={() => start('logout')} />
            : <Button kind="plain" grow={false} label="등록 지우기" onPress={() => start('remove')} />}
        </Row>
      )}
      {doing === 'rename' && (
        <>
          <Field label="새 이름" value={name} onChangeText={setName} maxLength={30} />
          <Confirm label="이름 고치기" busy={busy} disabled={!name.trim()} onCancel={() => start(undefined)}
            onPress={() => submit(async () => { onChange(await adminApi.rename(m.id, name)); finish('이름을 고쳤어요'); })} />
        </>
      )}
      {doing === 'remove' && (
        <>
          <Sub>{m.name}의 등록을 지워요. 되돌릴 수 없어요.</Sub>
          <Confirm label="지우기" busy={busy} onCancel={() => start(undefined)}
            onPress={() => submit(async () => { onChange(await adminApi.remove(m.id)); toast('등록을 지웠어요'); })} />
        </>
      )}
      {doing === 'link' && (
        <>
          <Sub>{alive ?? `새 링크를 만들면 지금 ${m.name}의 기기는 모두 로그아웃되고, 그 사람이 만들어 둔 초대 링크도 못 쓰게 돼요.`}</Sub>
          <Confirm label={alive ? '그래도 새로 만들기' : '링크 만들기'} busy={busy} onCancel={() => start(undefined)} onPress={makeLink} />
        </>
      )}
      {doing === 'logout' && (
        <>
          <Sub>{m.name}의 기기를 모두 로그아웃시켜요. {loginId ? '아이디와 비밀번호로 다시 들어올 수 있어요.' : '아이디가 없어서 새 초대 링크가 있어야 다시 들어올 수 있어요.'}</Sub>
          <Confirm label="로그아웃시키기" busy={busy} onCancel={() => start(undefined)}
            onPress={() => submit(async () => { await adminApi.endLogins(m.id); finish('모든 기기에서 로그아웃시켰어요'); })} />
        </>
      )}
      {link && (
        <>
          <Text selectable style={{ color: colors.ink, fontSize: 14, lineHeight: 21, wordBreak: 'break-all' } as TextStyle}>{link}</Text>
          <Button kind="plain" icon="paper-plane-outline" label="링크 보내기" grow={false}
            onPress={() => share(link, '위의 링크를 길게 눌러 복사해주세요')} />
          <Sub>{m.name}에게만 보내주세요. 한 번만 쓸 수 있고 {dateTime(invitation.expiresAt)}까지 돼요. 이 화면을 나가면 다시 볼 수 없어요.</Sub>
        </>
      )}
      <ErrorText>{error}</ErrorText>
    </Card>
  );
}

function Confirm({ label, busy, disabled, onPress, onCancel }: {
  label: string;
  busy: boolean;
  disabled?: boolean;
  onPress: () => void;
  onCancel: () => void;
}) {
  return (
    <Row>
      <Button kind="plain" label="그만두기" disabled={busy} onPress={onCancel} />
      <Button label={label} busy={busy} disabled={disabled} onPress={onPress} />
    </Row>
  );
}

function SpendingSection({ spending: s, onMonth }: { spending: Spending; onMonth: (step: number) => void }) {
  return (
    <Section title={`${monthName(s.month)} 살림`} action={(
      <Row>
        <IconButton icon="chevron-back" label="이전 달" onPress={() => onMonth(-1)} />
        <IconButton icon="chevron-forward" label="다음 달" onPress={() => onMonth(1)} />
      </Row>
    )}>
      <Card>
        <Label>합계 {won(s.total ?? 0)}</Label>
        {s.allowances.map((a) => (
          <Line key={a.memberId} text={`${a.name} 용돈: 정기 ${won(a.regular)} · 승인된 요청 ${won(a.requested)}`}
            note={changeNote(s.lastChanges.find((c) => c.memberId === a.memberId), a.regular)} />
        ))}
        {s.expenses.map((e) => (
          <Line key={e.category} text={`${e.label}: ${e.amount === null ? '안 적음' : won(e.amount)}`}
            note={changeNote(s.lastChanges.find((c) => c.category === e.category), e.amount)} />
        ))}
      </Card>
    </Section>
  );
}

const Line = ({ text, note }: { text: string; note?: string }) => <Sub>{text}{note && `\n${note}`}</Sub>;

function LetterCard({ letter: l }: { letter: Envelope }) {
  const [body, setBody] = useState<string>();
  const { busy, error, submit } = useSubmit();
  const waiting = new Date(l.arrivesAt) > new Date();
  return (
    <Card>
      <Label>{l.senderName} → {l.recipients.map((r) => r.name).join(', ')}</Label>
      <Sub>{l.id}번 · {dateTime(l.sentAt)}{l.replyToId !== null && ` · ${l.replyToId}번의 답장`}</Sub>
      {l.arrivesAt !== l.sentAt && <Sub>{dateTime(l.arrivesAt)} {waiting ? '도착 예정' : '도착'}</Sub>}
      {!waiting && <Sub>{l.recipients.map((r) => `${r.name}: ${r.readAt ? `${dateTime(r.readAt)}에 읽음` : '아직 안 읽음'}`).join('\n')}</Sub>}
      {body === undefined
        ? <Button kind="plain" grow={false} label="내용 보기" busy={busy} onPress={() => submit(async () => setBody((await adminApi.letter(l.id)).body))} />
        : <Text selectable style={{ color: colors.ink, fontSize: 15, lineHeight: 24 }}>{body}</Text>}
      <ErrorText>{error}</ErrorText>
    </Card>
  );
}

function PhotoCard({ photo: p }: { photo: FamilyDetail['photos'][number] }) {
  const [uri, setUri] = useState<string>();
  const { busy, error, submit } = useSubmit();
  return (
    <Card>
      <Label>{josa(p.uploaderName, '이', '가')} 올린 사진</Label>
      <Sub>{p.id}번 · {dateTime(p.uploadedAt)}{p.caption && `\n${p.caption}`}</Sub>
      {uri === undefined
        ? <Button kind="plain" grow={false} label="사진 보기" busy={busy} onPress={() => submit(async () => setUri(await adminApi.photo(p.id)))} />
        : <Image source={{ uri }} accessibilityLabel={p.caption || '사진'} resizeMode="contain" style={{ width: '100%', aspectRatio: 1 }} />}
      <ErrorText>{error}</ErrorText>
    </Card>
  );
}

function RequestHistory({ request: r }: { request: FamilyRequest }) {
  return (
    <Card>
      <Label>{STATUS[r.status]} · {TYPE[r.type].label} · {r.amount !== null ? won(r.amount) : r.title}</Label>
      <Sub>
        {r.id}번 · {josa(r.requesterName, '이', '가')} 올림 · {dateTime(r.createdAt)}
        {r.previousRequestId !== null && ` · ${r.previousRequestId}번을 다시 올림`}
        {r.neededBy && ` · ${dateTime(r.neededBy)}까지 필요`}
      </Sub>
      <Text style={{ color: colors.ink, fontSize: 15, lineHeight: 22 }}>{r.reason}</Text>
      {r.approvers.map((a) => (
        <Sub key={a.memberId}>
          {a.name}: {a.decision ? `${STATUS[a.decision]} · ${dateTime(a.decidedAt!)}${a.comment ? ` · “${a.comment}”` : ''}` : '결정하지 않음'}
        </Sub>
      ))}
    </Card>
  );
}

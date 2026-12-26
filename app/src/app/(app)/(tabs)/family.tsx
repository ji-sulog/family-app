import { useRouter } from 'expo-router';
import { useState } from 'react';
import { StyleSheet, type TextStyle, View } from 'react-native';
import { api, ApiError, type Invitation, type Member, type Visibility } from '../../../api';
import { Avatar } from '../../../components/Avatar';
import { Dojangi } from '../../../components/Dojangi';
import { useToast } from '../../../components/Toast';
import { Button, Card, Chip, ErrorText, Label, LoadState, Row, Screen, Section, Sub, TextLink } from '../../../components/ui';
import { dateTime, josa, MORE_WHEN_FULL } from '../../../format';
import { useSubmit } from '../../../hooks';
import { PushSetting, stopPush } from '../../../push';
import { useRequests } from '../../../requests';
import { useMe, useSession } from '../../../session';
import { useShare, WEB_URL } from '../../../share';
import { colors } from '../../../theme';
import { Text } from '../../../components/Text';

const OPTIONS: { value: Visibility; label: string }[] = [
  { value: 'SHARED_ONLY', label: '가족 공동 지출만' },
  { value: 'FULL', label: '전체 공개' },
];

export default function FamilyScreen() {
  const router = useRouter();
  const me = useMe();
  const { refresh } = useSession();
  const { family: data, setFamily, error, reload } = useRequests();
  const logout = useSubmit();
  const [leaving, setLeaving] = useState(false);

  return (
    <Screen title={me.familyName} sub={`지금 쓰는 사람: ${me.name}`} onRefresh={reload}>
      <LoadState loaded={!!data} error={error} onRetry={reload} />
      {data && (
        <Section title={`가족 ${data.length}명`}>
          {data.map((m) => <MemberCard key={m.id} member={m} isMe={m.id === me.id} canManage={me.isKeeper} onChange={setFamily} />)}
          {me.isKeeper && <Button kind="plain" icon="person-add-outline" label="가족 등록하기" onPress={() => router.push('/new/member')} />}
        </Section>
      )}
      <PushSetting />
      <View style={{ gap: 10 }}>
        {me.hasPassword && <Button kind="plain" label="비밀번호 바꾸기" onPress={() => router.push('/password')} />}
        <ErrorText>{logout.error}</ErrorText>
        {leaving ? (
          <>
            <Sub>
              {me.hasPassword ? '다시 들어올 때는 아이디와 비밀번호가 필요해요.'
                : '다시 들어오려면 우리 집 살림지기에게 새 초대 링크를 받아야 해요. 잠깐 자리를 비우는 거라면 그냥 닫아도 5분 뒤에 저절로 잠겨요.'}
            </Sub>
            <View style={styles.buttons}>
              <Button kind="plain" label="그만두기" disabled={logout.busy} onPress={() => setLeaving(false)} />
              <Button kind="ink" label="로그아웃하기" busy={logout.busy}
                onPress={() => logout.submit(async () => { await stopPush().catch(() => {}); await api.logout(); await refresh(); })} />
            </View>
          </>
        ) : <Button kind="plain" label="로그아웃" onPress={() => setLeaving(true)} />}
        <TextLink label="탈퇴하기" onPress={() => router.push('/leave')} />
      </View>
    </Screen>
  );
}

function MemberCard({ member: m, isMe, canManage, onChange }: {
  member: Member;
  isMe: boolean;
  canManage: boolean;
  onChange: (members: Member[]) => void;
}) {
  const toast = useToast();
  const share = useShare();
  const { familyName } = useMe();
  const [confirming, setConfirming] = useState<'remove' | 'relink' | 'open'>();
  const { busy, error, submit } = useSubmit(confirming);
  const [invitation, setInvitation] = useState<Invitation & { madeWhen: string | null }>();
  // 아직 쓸 수 있는 링크가 있다는 서버의 답. 그 사이 그 링크로 들어왔으면 버린다
  const [alive, setAlive] = useState<{ message: string; madeWhen: string | null }>();
  const link = invitation && `${WEB_URL}/join#${invitation.token}`;

  const change = (visibility: Visibility) => submit(async () => {
    onChange(await api.changeVisibility(m.id, visibility));
    setConfirming(undefined);
    toast(`${m.name}에게 보이는 범위를 바꿨어요`);
  });

  const makeLink = (replace: boolean) => submit(async () => {
    try {
      setInvitation({ ...await api.invite(m.id, replace), madeWhen: m.joinedAt });
      setAlive(undefined);
    } catch (e) {
      if (!(e instanceof ApiError && e.status === 409)) throw e;
      setAlive({ message: e.message, madeWhen: m.joinedAt });
    }
    setConfirming(undefined);
  });

  const send = () => share(`${m.name}만 쓸 수 있는 ${familyName} 초대 링크예요.\n${link}`, '위의 링크를 길게 눌러 복사해주세요');

  return (
    <Card>
      <View style={styles.head}>
        <Avatar id={m.id} name={m.name} joined={m.joined} />
        <View style={{ flex: 1 }}>
          <Text style={styles.name}>{m.name}{isMe ? ' (나)' : ''}</Text>
          <Sub>{m.role === 'KEEPER' ? '살림지기' : '구성원'}{!m.joined ? ' · 아직 들어오지 않았어요' : m.joinedAt && !isMe ? ` · ${dateTime(m.joinedAt)}에 들어옴` : ''}</Sub>
        </View>
      </View>

      {canManage && m.role === 'MEMBER' && (
        <View style={{ gap: 10 }}>
          <Label>살림을 어디까지 보여줄까요?</Label>
          <Row>
            {OPTIONS.map((o) => (
              <Chip key={o.value} label={o.label} selected={m.visibility === o.value}
                onPress={() => {
                  if (m.visibility === o.value) setConfirming(undefined);
                  else if (o.value === 'FULL') setConfirming('open');
                  else void change(o.value);
                }} />
            ))}
          </Row>
          {confirming === 'open' && m.visibility !== 'FULL' && (
            <>
              <Text style={styles.name}>{m.name}에게 모두 보여줄까요?</Text>
              <Sub>{MORE_WHEN_FULL}도 보여요. 나중에 다시 바꿀 수 있어요.</Sub>
              <View style={styles.buttons}>
                <Button kind="plain" label="그만두기" disabled={busy} onPress={() => setConfirming(undefined)} />
                <Button label="모두 보여주기" busy={busy} onPress={() => change('FULL')} />
              </View>
            </>
          )}
          <Sub>
            나이 기준 추천: {OPTIONS.find((o) => o.value === m.recommendedVisibility)?.label}
            {m.recommendedVisibility === 'FULL' ? '. 중학생이 되면 가족 살림을 함께 보는 동반자가 될 수 있어요.' : ''}
          </Sub>
        </View>
      )}

      {canManage && !isMe && (link && invitation.madeWhen === m.joinedAt ? (
        <View style={styles.invitation}>
          <Dojangi mood="hello" />
          <Text style={styles.name}>{m.name}만 쓸 수 있는 링크예요</Text>
          <Text selectable style={styles.link}>{link}</Text>
          <Button icon="paper-plane-outline" label="링크 보내기" grow={false} onPress={send} />
          <Sub>한 번만 쓸 수 있고 {dateTime(invitation.expiresAt)}까지 돼요. 다른 사람에게 보내지 않게 조심해주세요.</Sub>
        </View>
      ) : alive?.madeWhen === m.joinedAt ? (
        <View style={{ gap: 10 }}>
          <Sub>{alive.message}</Sub>
          <View style={styles.buttons}>
            <Button kind="plain" label="그만두기" disabled={busy} onPress={() => setAlive(undefined)} />
            <Button label="그래도 새로 만들기" busy={busy} onPress={() => makeLink(true)} />
          </View>
        </View>
      ) : !m.joined ? (
        <View style={{ gap: 10 }}>
          <View style={styles.buttons}>
            <Button kind="plain" label={confirming === 'remove' ? '정말 지우기' : '등록 지우기'} disabled={busy}
              onPress={() => (confirming === 'remove' ? void submit(async () => onChange(await api.removeMember(m.id))) : setConfirming('remove'))} />
            <Button label="초대 링크 만들기" busy={busy} onPress={() => makeLink(false)} />
          </View>
        </View>
      ) : confirming === 'relink' ? (
        <View style={{ gap: 10 }}>
          <Sub>기기를 바꿨거나 숫자 4자리를 잊었을 때 써요. 새 링크를 만들면 지금 {josa(m.name, '이', '가')} 쓰는 기기는 모두 로그아웃돼요.</Sub>
          <View style={styles.buttons}>
            <Button kind="plain" label="그만두기" disabled={busy} onPress={() => setConfirming(undefined)} />
            <Button label="새 링크 만들기" busy={busy} onPress={() => makeLink(false)} />
          </View>
        </View>
      ) : (
        <TextLink label={`${m.name}에게 새 링크 만들어주기`} onPress={() => setConfirming('relink')} />
      ))}
      <ErrorText>{error}</ErrorText>
    </Card>
  );
}

const styles = StyleSheet.create({
  head: { flexDirection: 'row', alignItems: 'center', gap: 12 },
  name: { color: colors.ink, fontSize: 17, fontWeight: '800' },
  buttons: { flexDirection: 'row', gap: 10 },
  invitation: { gap: 8, alignItems: 'center', backgroundColor: colors.sand, borderRadius: 20, padding: 16 },
  link: { color: colors.sub, fontSize: 14, lineHeight: 21, textAlign: 'center', wordBreak: 'break-all' } as TextStyle,
});

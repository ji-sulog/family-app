import { useRouter } from 'expo-router';
import { useState } from 'react';
import { StyleSheet, Text, View } from 'react-native';
import { api, type Invitation, type Member, type Visibility } from '../../../api';
import { useToast } from '../../../components/Toast';
import { Button, Card, Chip, ErrorText, Label, LoadState, Row, Screen, Section, Sub } from '../../../components/ui';
import { dateTime } from '../../../format';
import { useLoad, useSubmit } from '../../../hooks';
import { useMe, useSession } from '../../../session';
import { colors } from '../../../theme';

const OPTIONS: { value: Visibility; label: string }[] = [
  { value: 'SHARED_ONLY', label: '가족 공동 지출만' },
  { value: 'FULL', label: '전체 공개' },
];

export default function FamilyScreen() {
  const router = useRouter();
  const me = useMe();
  const { refresh } = useSession();
  const { data, error, reload, setData } = useLoad(api.members);
  const logout = useSubmit();

  return (
    <Screen title={me.familyName} sub={`지금 쓰는 사람: ${me.name}`} onRefresh={reload}>
      <LoadState loaded={!!data} error={error} onRetry={reload} />
      {data && (
        <Section title={`가족 ${data.length}명`}>
          {data.map((m) => <MemberCard key={m.id} member={m} isMe={m.id === me.id} canManage={me.isParent} onChange={setData} />)}
          {me.isParent && <Button kind="plain" icon="person-add-outline" label="가족 등록하기" onPress={() => router.push('/new/member')} />}
        </Section>
      )}
      <View style={{ gap: 10 }}>
        <ErrorText>{logout.error}</ErrorText>
        <Button kind="plain" label="로그아웃" busy={logout.busy}
          onPress={() => logout.submit(async () => { await api.logout(); await refresh(); })} />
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
  const { busy, error, submit } = useSubmit();
  const [invitation, setInvitation] = useState<Invitation>();
  const [removing, setRemoving] = useState(false);

  const change = (visibility: Visibility) => submit(async () => {
    onChange(await api.changeVisibility(m.id, visibility));
    toast(`${m.name}에게 보이는 범위를 바꿨어요`);
  });

  return (
    <Card>
      <View style={styles.head}>
        <View style={[styles.avatar, !m.joined && { backgroundColor: colors.line }]}><Text style={styles.initial}>{m.name.slice(-2)}</Text></View>
        <View style={{ flex: 1 }}>
          <Text style={styles.name}>{m.name}{isMe ? ' (나)' : ''}</Text>
          <Sub>{m.role === 'PARENT' ? '부모' : '자녀'}{m.joined ? '' : ' · 아직 가입하지 않았어요'}</Sub>
        </View>
      </View>

      {canManage && m.role === 'CHILD' && (
        <View style={{ gap: 10 }}>
          <Label>살림을 어디까지 보여줄까요?</Label>
          <Row>
            {OPTIONS.map((o) => (
              <Chip key={o.value} label={o.label} selected={m.visibility === o.value}
                onPress={() => { if (m.visibility !== o.value) void change(o.value); }} />
            ))}
          </Row>
          <Sub>
            나이 기준 추천: {OPTIONS.find((o) => o.value === m.recommendedVisibility)?.label}
            {m.recommendedVisibility === 'FULL' ? '. 중학생이 되면 가족 살림을 함께 보는 동반자가 될 수 있어요.' : ''}
          </Sub>
        </View>
      )}

      {canManage && !m.joined && (invitation ? (
        <View style={styles.invitation}>
          <Sub>{m.name}님에게 이 코드를 알려주세요</Sub>
          <Text selectable accessibilityLabel={`초대 코드 ${invitation.code.split('').join(' ')}`} style={styles.code}>
            {invitation.code.slice(0, 4)}-{invitation.code.slice(4)}
          </Text>
          <Sub>한 번만 쓸 수 있고 {dateTime(invitation.expiresAt)}까지 돼요. 다시 만들면 이 코드는 못 써요.</Sub>
        </View>
      ) : (
        <View style={{ flexDirection: 'row', gap: 10 }}>
          <Button kind="plain" label={removing ? '정말 지우기' : '등록 지우기'} disabled={busy}
            onPress={() => (removing ? void submit(async () => onChange(await api.removeMember(m.id))) : setRemoving(true))} />
          <Button label="초대 코드 만들기" busy={busy}
            onPress={() => submit(async () => setInvitation(await api.invite(m.id)))} />
        </View>
      ))}
      <ErrorText>{error}</ErrorText>
    </Card>
  );
}

const styles = StyleSheet.create({
  head: { flexDirection: 'row', alignItems: 'center', gap: 12 },
  avatar: { width: 46, height: 46, borderRadius: 23, backgroundColor: colors.yellow, alignItems: 'center', justifyContent: 'center' },
  initial: { color: colors.ink, fontSize: 15, fontWeight: '800' },
  name: { color: colors.ink, fontSize: 17, fontWeight: '800' },
  invitation: { gap: 4, alignItems: 'center', backgroundColor: colors.yellowSoft, borderRadius: 14, padding: 16 },
  code: { color: colors.ink, fontSize: 34, lineHeight: 46, fontWeight: '800', letterSpacing: 3 },
});

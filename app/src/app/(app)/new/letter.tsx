import { randomUUID } from 'expo-crypto';
import { useLocalSearchParams, usePreventRemove, useRouter } from 'expo-router';
import { useState } from 'react';
import { Modal, StyleSheet, TextInput, View } from 'react-native';
import { api, type Letter } from '../../../api';
import { Text } from '../../../components/Text';
import { useToast } from '../../../components/Toast';
import { Button, Card, Chip, Label, LoadState, Row, Screen, Sub } from '../../../components/ui';
import { useLoad, useSubmit } from '../../../hooks';
import { useMe, useSession } from '../../../session';
import { colors, PHONE } from '../../../theme';

const MAX = 2000;

/** 답장이면 원래 편지를 먼저 불러온다. 주소로 바로 열거나 새로고침해도 된다. */
export default function NewLetter() {
  const replyId = Number(useLocalSearchParams<{ reply?: string }>().reply) || undefined;
  const { data, error, reload } = useLoad(async () => ({ original: replyId ? await api.openLetter(replyId) : undefined }));
  if (!data) return <Screen title="편지 쓰기" back="/letters"><LoadState loaded={false} error={error} onRetry={reload} /></Screen>;
  return <Form original={data.original} />;
}

function Form({ original }: { original?: Letter }) {
  const router = useRouter();
  const me = useMe();
  const toast = useToast();
  const locked = useSession().status === 'locked';
  const family = useLoad(api.members);
  // 화면을 열 때 한 번만 만든다. 누를 때마다 만들면 두 번 눌렀을 때 편지도 두 통이 된다.
  const [idempotencyKey] = useState(() => randomUUID());
  const [recipientIds, setRecipientIds] = useState<number[]>([]);
  const [body, setBody] = useState('');
  const { busy, error, submit } = useSubmit();
  const others = family.data?.filter((m) => m.id !== me.id) ?? [];
  const joined = others.filter((m) => m.joined);
  const notJoined = others.filter((m) => !m.joined);

  // 적다가 나가려 하면 멈추고 묻는다. 웹에서 새로고침하거나 닫을 때는 브라우저가 묻는다.
  const [done, setDone] = useState(false);
  const [leave, setLeave] = useState<() => void>();
  const allowLeaving = usePreventRemove(!!body.trim() && !done, ({ repeat }) => {
    if (!busy) setLeave(() => repeat);
  });

  const toggle = (id: number) =>
    setRecipientIds((ids) => (ids.includes(id) ? ids.filter((i) => i !== id) : [...ids, id]));

  const missing = (!original && recipientIds.length === 0 && '받는 사람을 골라주세요.') || (!body.trim() && '편지를 적어주세요.');

  const send = () => submit(async () => {
    const sent = await api.sendLetter({ idempotencyKey, body: body.trim(), recipientIds, replyToId: original?.id ?? null });
    toast('편지를 보냈어요', 'hello');
    setDone(true);
    allowLeaving();
    router.replace(`/letter/${sent.id}`);
  });

  return (
    <Screen title={original ? `${original.senderName}에게 답장 쓰기` : '편지 쓰기'} back="/letters"
      footer={<Button label={original ? '답장 보내기' : '편지 보내기'} onPress={send} busy={busy} disabled={!!missing} />}
      note={missing || (body.length >= MAX && `${MAX.toLocaleString('ko-KR')}자를 다 썼어요. 더 적은 글은 들어가지 않아요.`) || '보낸 편지는 고치거나 거둬들일 수 없어요.'} error={error}
    >
      {!original && (
        <View style={{ gap: 10 }}>
          <Label>누구에게 보낼까요?</Label>
          <LoadState loaded={!!family.data} error={family.error} onRetry={family.reload} />
          <Row>
            {joined.map((m) => (
              <Chip key={m.id} role="checkbox" label={m.name} selected={recipientIds.includes(m.id)} onPress={() => toggle(m.id)} />
            ))}
            {joined.length > 1 && recipientIds.length < joined.length && (
              <Chip role="button" label="모두 고르기" onPress={() => setRecipientIds(joined.map((m) => m.id))} />
            )}
          </Row>
          <Sub>고르지 않은 가족의 편지함에는 보이지 않아요.</Sub>
          {recipientIds.length > 1 && <Sub>받은 사람들은 누가 함께 받았는지 알 수 있어요.</Sub>}
          {notJoined.length > 0 && <Sub>들어오면 고를 수 있어요: {notJoined.map((m) => m.name).join(', ')}</Sub>}
        </View>
      )}
      <View style={{ gap: 8 }}>
        <TextInput accessibilityLabel="편지 내용" value={body} onChangeText={setBody} maxLength={MAX} multiline editable={!busy}
          placeholder="하고 싶은 말을 천천히 적어보세요" placeholderTextColor="#766B5A" style={styles.paper} />
        <Sub>{body.length.toLocaleString('ko-KR')} / {MAX.toLocaleString('ko-KR')}자</Sub>
      </View>
      {original && <Card tone="soft"><Label>{original.senderName}의 편지</Label><Text style={styles.original}>{original.body}</Text></Card>}

      <Modal visible={!!leave && !locked} transparent animationType="fade" aria-label="그만 쓸까요?" onRequestClose={() => setLeave(undefined)}>
        <View style={styles.backdrop}>
          <View style={styles.dialog}>
            <Text accessibilityRole="header" style={styles.dialogTitle}>그만 쓸까요?</Text>
            <Sub>지금 나가면 적던 편지가 사라져요.</Sub>
            <View style={styles.buttons}>
              <Button kind="plain" label="나가기" onPress={() => { setDone(true); setLeave(undefined); leave?.(); }} />
              <Button label="계속 쓰기" onPress={() => setLeave(undefined)} />
            </View>
          </View>
        </View>
      </Modal>
    </Screen>
  );
}

const styles = StyleSheet.create({
  // 웹의 입력칸은 저절로 늘어나지 않아서, 지원하는 브라우저에서는 글 길이에 맞춘다
  paper: { minHeight: 240, padding: 22, borderWidth: 1.5, borderColor: colors.field, borderRadius: 12, fontSize: 17, lineHeight: 30, fontFamily: 'Seed', color: colors.ink, backgroundColor: colors.card, textAlignVertical: 'top', outlineStyle: 'none' as never, ...{ fieldSizing: 'content' } },
  original: { color: colors.ink, fontSize: 15, lineHeight: 24 },
  backdrop: { flex: 1, alignItems: 'center', justifyContent: 'center', padding: 24, backgroundColor: 'rgba(43, 38, 32, 0.45)' },
  dialog: { width: '100%', maxWidth: PHONE - 48, padding: 22, gap: 8, backgroundColor: colors.background, borderRadius: 28 },
  dialogTitle: { color: colors.ink, fontSize: 20, fontWeight: '800' },
  buttons: { flexDirection: 'row', gap: 10, marginTop: 10 },
});

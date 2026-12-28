import { randomUUID } from 'expo-crypto';
import { useRouter } from 'expo-router';
import { View } from 'react-native';
import { api } from '../../../api';
import { useToast } from '../../../components/Toast';
import { Button, Chip, Field, Label, Row, Screen, Sub } from '../../../components/ui';
import { DraftForm, RestoredNote, useDiscardDraft, useDraft } from '../../../drafts';
import { dateName, kstDate, toDate } from '../../../format';
import { useMoveIfHere, useSubmit } from '../../../hooks';

const MAX_BODY = 200;
const MAX_DAYS = 30;
const UNTIL = [{ label: '오늘까지', days: 0 }, { label: '일주일', days: 7 }, { label: '한 달', days: MAX_DAYS }];

export default function NewBulletin() {
  return <DraftForm name="bulletin"><Form /></DraftForm>;
}

function Form() {
  const router = useRouter();
  const toast = useToast();
  const discard = useDiscardDraft();
  // 답을 못 받고 나갔다가 와서 다시 올려도 같은 공지이게 쓰던 글과 함께 남긴다
  const [savedKey, saveKey] = useDraft<string | null>('idempotencyKey', null);
  const [body, setBody] = useDraft('body', '');
  // 며칠 뒤까지 붙여둘지. 'date'면 적은 날짜까지다
  const [until, setUntil] = useDraft<number | 'date'>('until', 7);
  const [typed, setTyped] = useDraft('typed', '');
  const { busy, error, submit } = useSubmit();
  const moveIfHere = useMoveIfHere();

  const typedDate = toDate(typed);
  const inRange = !!typedDate && typedDate >= kstDate(0) && typedDate <= kstDate(MAX_DAYS);
  const showUntil = until === 'date' ? (inRange ? typedDate : undefined) : kstDate(until);
  const missing = (!body.trim() && '알릴 내용을 적어주세요.') || (!showUntil && '언제까지 붙여둘지 적어주세요.');

  const post = () => submit(async () => {
    const idempotencyKey = savedKey ?? randomUUID();
    saveKey(idempotencyKey);
    const sent = await api.postBulletin({ idempotencyKey, body: body.trim(), showUntil: showUntil! });
    discard();
    toast(sent.body === body.trim() && sent.showUntil === showUntil ? '공지를 올렸어요' : '앞서 이미 올라갔어요. 내용은 처음 적은 대로예요', 'yay');
    moveIfHere(() => router.dismissTo('/bulletins'));
  });

  return (
    <Screen title="공지 쓰기" sub="우리 가족 모두가 봐요." back="/bulletins"
      footer={<Button label="공지 올리기" onPress={post} busy={busy} disabled={!!missing} />}
      note={missing || '올린 뒤에는 고칠 수 없어요. 내리고 다시 올려주세요.'} error={error}>
      <RestoredNote />
      <Field label="알릴 내용" value={body} onChangeText={setBody} maxLength={MAX_BODY} multiline editable={!busy}
        placeholder="토요일은 할머니 생신이에요. 6시에 출발해요" />
      <View style={{ gap: 10 }}>
        <Label>언제까지 붙여둘까요?</Label>
        <Row>
          {UNTIL.map((u) => <Chip key={u.days} label={u.label} selected={until === u.days} onPress={() => setUntil(u.days)} />)}
          <Chip label="날짜 고르기" selected={until === 'date'} onPress={() => setUntil('date')} />
        </Row>
        {until === 'date' && (
          <Field label="붙여둘 마지막 날 8자리" value={typed} onChangeText={(t) => setTyped(t.replace(/\D/g, '').slice(0, 8))} inputMode="numeric"
            placeholder={kstDate(3).replaceAll('-', '')} hint={typed.length === 8 && !inRange ? `오늘부터 ${MAX_DAYS}일 뒤까지 적을 수 있어요.` : undefined} />
        )}
        {showUntil && <Sub>{dateName(showUntil)}까지 홈에 보이고, 그 뒤에는 저절로 내려가요.</Sub>}
      </View>
    </Screen>
  );
}

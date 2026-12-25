import { Redirect } from 'expo-router';
import { useState } from 'react';
import { View } from 'react-native';
import { api, type FamilyRequest } from '../../../api';
import { RequestForm, WithPrevious } from '../../../components/RequestForm';
import { Chip, Field, Label, Row } from '../../../components/ui';
import { useDraft } from '../../../drafts';
import { comma, dateTime, digits, won } from '../../../format';
import { useMe } from '../../../session';

const TITLE = '용돈 요청';
const MAX = 100_000_000; // 서버가 받는 가장 큰 금액
const ADD = [1_000, 5_000, 10_000];
const DAYS = ['오늘', '내일', '모레'];
const HOURS = [{ label: '오전 8시', hour: 8 }, { label: '낮 12시', hour: 12 }, { label: '오후 3시', hour: 15 }, { label: '오후 6시', hour: 18 }, { label: '밤 9시', hour: 21 }];

function at(day: number, hour: number) {
  const now = new Date();
  return new Date(now.getFullYear(), now.getMonth(), now.getDate() + day, hour);
}

/** 이미 지난 시각은 고를 수 없다. */
const hoursLeft = (day: number) => HOURS.filter((h) => at(day, h.hour) > new Date());

export default function NewAllowance() {
  if (useMe().isParent) return <Redirect href="/" />;
  return <WithPrevious title={TITLE}>{(previous) => <Form previous={previous} />}</WithPrevious>;
}

function Form({ previous }: { previous?: FamilyRequest }) {
  const [amount, setAmount] = useDraft('amount', previous?.amount ? String(previous.amount) : '');
  const [reason, setReason] = useDraft('reason', previous?.reason ?? '');
  // 앞 요청에서 고른 때가 아직 남아 있으면 그대로 고를 수 있다
  const [before] = useState(() => (previous?.neededBy && new Date(previous.neededBy) > new Date() ? previous.neededBy : null));
  const [day, setDay] = useDraft<number | 'before' | null>('day', before ? 'before' : null); // null이면 상관없음
  const [hour, setHour] = useDraft('hour', 15);

  const pickDay = (next: number) => {
    const left = hoursLeft(next);
    setDay(next);
    if (!left.some((h) => h.hour === hour)) setHour(left[0].hour);
  };

  return (
    <RequestForm title={TITLE} sub="부모님 중 한 분이 승인하면 돼요." previous={previous}
      missing={(!(Number(amount) > 0) && '얼마가 필요한지 적어주세요.') || (!reason.trim() && '어디에 쓸지 적어주세요.')
        || (typeof day === 'number' && at(day, hour) <= new Date() && '고른 시각이 지났어요. 언제까지 필요한지 다시 골라주세요.')}
      send={(draft) => api.submitAllowance({
        ...draft,
        amount: Number(amount),
        reason: reason.trim(),
        neededBy: day === null ? null : day === 'before' ? before : at(day, hour).toISOString(),
      })}
    >
      <View style={{ gap: 12 }}>
        <Field big label="얼마가 필요해요? (원)" value={comma(amount)} onChangeText={(t) => setAmount(digits(t))}
          inputMode="numeric" placeholder="0" />
        <Row>
          {ADD.map((n) => <Chip key={n} role="button" label={`+${won(n)}`} onPress={() => setAmount(String(Math.min(Number(amount) + n, MAX)))} />)}
          {!!amount && <Chip role="button" label="지우기" onPress={() => setAmount('')} />}
        </Row>
      </View>
      <Field label="어디에 쓸 거예요?" value={reason} onChangeText={setReason} maxLength={500} multiline placeholder="미술 준비물 (스케치북)" />
      <View style={{ gap: 10 }}>
        <Label>언제까지 필요해요?</Label>
        <Row>
          <Chip label="상관없어요" selected={day === null} onPress={() => setDay(null)} />
          {before && <Chip label={`전에 고른 ${dateTime(before)}`} selected={day === 'before'} onPress={() => setDay('before')} />}
          {DAYS.map((label, i) => hoursLeft(i).length > 0
            && <Chip key={label} label={label} selected={day === i} onPress={() => pickDay(i)} />)}
        </Row>
        {typeof day === 'number' && (
          <Row>{hoursLeft(day).map((h) => <Chip key={h.hour} label={h.label} selected={hour === h.hour} onPress={() => setHour(h.hour)} />)}</Row>
        )}
      </View>
    </RequestForm>
  );
}

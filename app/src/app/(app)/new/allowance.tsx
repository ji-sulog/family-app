import { useState } from 'react';
import { View } from 'react-native';
import { api, type FamilyRequest } from '../../../api';
import { RequestForm, WithPrevious } from '../../../components/RequestForm';
import { Card, Chip, Field, Label, Row, Sub } from '../../../components/ui';
import { comma, digits, won } from '../../../format';

const TITLE = '용돈 요청';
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
  return <WithPrevious title={TITLE}>{(previous) => <Form previous={previous} />}</WithPrevious>;
}

function Form({ previous }: { previous?: FamilyRequest }) {
  const [amount, setAmount] = useState(previous?.amount ? String(previous.amount) : '');
  const [reason, setReason] = useState(previous?.reason ?? '');
  const [day, setDay] = useState<number | null>(null); // null이면 상관없음
  const [hour, setHour] = useState(15);
  const rejection = previous?.approvers.find((a) => a.decision === 'REJECTED');

  const pickDay = (next: number) => {
    const left = hoursLeft(next);
    setDay(next);
    if (!left.some((h) => h.hour === hour)) setHour(left[0].hour);
  };

  return (
    <RequestForm title={TITLE} sub="부모님 중 한 분이 승인하면 돼요." previous={previous}
      ready={Number(amount) > 0 && !!reason.trim()}
      send={(draft) => api.submitAllowance({
        ...draft,
        amount: Number(amount),
        reason: reason.trim(),
        neededBy: day === null ? null : at(day, hour).toISOString(),
      })}
    >
      {rejection && <Card tone="yellow"><Label>{rejection.name}의 반려 이유</Label><Sub>{rejection.comment}</Sub></Card>}
      <View style={{ gap: 12 }}>
        <Field big label="얼마가 필요해요? (원)" value={comma(amount)} onChangeText={(t) => setAmount(digits(t))}
          inputMode="numeric" placeholder="0" />
        <Row>
          {ADD.map((n) => <Chip key={n} role="button" label={`+${won(n)}`} onPress={() => setAmount(digits(String(Number(amount) + n)))} />)}
          {!!amount && <Chip role="button" label="지우기" onPress={() => setAmount('')} />}
        </Row>
      </View>
      <Field label="어디에 쓸 거예요?" value={reason} onChangeText={setReason} maxLength={500} multiline placeholder="미술 준비물 (스케치북)" />
      <View style={{ gap: 10 }}>
        <Label>언제까지 필요해요?</Label>
        <Row>
          <Chip label="상관없어요" selected={day === null} onPress={() => setDay(null)} />
          {DAYS.map((label, i) => hoursLeft(i).length > 0
            && <Chip key={label} label={label} selected={day === i} onPress={() => pickDay(i)} />)}
        </Row>
        {day !== null && (
          <Row>{hoursLeft(day).map((h) => <Chip key={h.hour} label={h.label} selected={hour === h.hour} onPress={() => setHour(h.hour)} />)}</Row>
        )}
      </View>
    </RequestForm>
  );
}

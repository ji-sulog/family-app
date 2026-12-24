import { randomUUID } from 'expo-crypto';
import { useState } from 'react';
import type { FamilyRequest } from '../api';
import { comma, digits } from '../format';
import { useSession, useSubmit } from '../session';
import { Button, Chip, ErrorText, Field, Label, Row, Sub, Title } from '../ui';

const DAYS = ['오늘', '내일', '모레'];
const HOURS = [{ label: '오전 8시', hour: 8 }, { label: '낮 12시', hour: 12 }, { label: '오후 3시', hour: 15 }, { label: '오후 6시', hour: 18 }, { label: '밤 9시', hour: 21 }];

function at(day: number, hour: number) {
  const now = new Date();
  return new Date(now.getFullYear(), now.getMonth(), now.getDate() + day, hour);
}

/** 이미 지난 시각은 고를 수 없다. */
const hoursLeft = (day: number) => HOURS.filter((h) => at(day, h.hour) > new Date());

export function AllowanceForm({ previous, onDone, onCancel }: {
  previous?: FamilyRequest;
  onDone: () => void;
  onCancel: () => void;
}) {
  const { api } = useSession();
  // 화면을 열 때 한 번만 만든다. 누를 때마다 만들면 두 번 눌렀을 때 요청도 두 건이 된다.
  const [idempotencyKey] = useState(() => randomUUID());
  const [amount, setAmount] = useState(previous?.amount ? String(previous.amount) : '');
  const [reason, setReason] = useState(previous?.reason ?? '');
  const [day, setDay] = useState<number | null>(null); // null이면 상관없음
  const [hour, setHour] = useState(15);
  const { busy, error, submit } = useSubmit();

  const pickDay = (next: number) => {
    const left = hoursLeft(next);
    setDay(next);
    if (!left.some((h) => h.hour === hour)) setHour(left[0].hour);
  };

  const send = () => submit(async () => {
    await api.submitAllowance({
      idempotencyKey,
      amount: Number(amount),
      reason: reason.trim(),
      neededBy: day === null ? null : at(day, hour).toISOString(),
      previousRequestId: previous?.id ?? null,
    });
    onDone();
  });

  return (
    <>
      <Title>{previous ? '용돈 다시 요청하기' : '용돈 요청'}</Title>
      {previous && <Sub>지난 요청은 그대로 남고, 새 요청으로 올라가요.</Sub>}
      <Field label="얼마가 필요해요? (원)" value={comma(amount)} onChangeText={(t) => setAmount(digits(t))}
        inputMode="numeric" placeholder="3,000" />
      <Field label="어디에 쓸 거예요?" value={reason} onChangeText={setReason} maxLength={500} multiline
        placeholder="미술 준비물 (스케치북)" />
      <Label>언제까지 필요해요?</Label>
      <Row>
        {DAYS.map((label, i) => hoursLeft(i).length > 0
          && <Chip key={label} label={label} selected={day === i} onPress={() => pickDay(i)} />)}
        <Chip label="상관없어요" selected={day === null} onPress={() => setDay(null)} />
      </Row>
      {day !== null && (
        <Row>{hoursLeft(day).map((h) => <Chip key={h.hour} label={h.label} selected={hour === h.hour} onPress={() => setHour(h.hour)} />)}</Row>
      )}
      <ErrorText>{error}</ErrorText>
      <Row>
        <Button kind="plain" label="취소" onPress={onCancel} disabled={busy} />
        <Button label="요청 보내기" onPress={send} busy={busy} disabled={!Number(amount) || !reason.trim()} />
      </Row>
    </>
  );
}

import { useState } from 'react';
import type { Spending } from '../api';
import { comma, digits, monthName } from '../format';
import { useSession, useSubmit } from '../session';
import { Button, ErrorText, Field, Label, Row, Sub, Title } from '../ui';

const toText = (amount: number | null) => (amount === null ? '' : String(amount));

/** 고친 칸만 보낸다. 엄마가 적는 동안 아빠가 고친 다른 칸을 옛 값으로 덮지 않는다. */
function changed(before: Record<string, string>, after: Record<string, string>) {
  return Object.fromEntries(
    Object.entries(after).filter(([key, value]) => value !== before[key]).map(([key, value]) => [key, Number(value)]),
  );
}

export function SpendingForm({ spending, onDone, onCancel }: {
  spending: Spending;
  onDone: () => void;
  onCancel: () => void;
}) {
  const { api } = useSession();
  const expensesBefore = Object.fromEntries(spending.expenses.map((e) => [e.category, toText(e.amount)]));
  const regularBefore = Object.fromEntries(spending.allowances.map((a) => [a.childId, toText(a.regular)]));
  const [expenses, setExpenses] = useState(expensesBefore);
  const [regular, setRegular] = useState(regularBefore);
  const { busy, error, submit } = useSubmit();

  const save = () => submit(async () => {
    await api.updateSpending(spending.month, {
      expenses: changed(expensesBefore, expenses),
      regularAllowances: changed(regularBefore, regular),
    });
    onDone();
  });

  return (
    <>
      <Title>{monthName(spending.month)} 살림 적기</Title>
      <Sub>한 달에 한 번, 카테고리별 합계만 적으면 돼요.</Sub>
      {spending.expenses.map((e) => (
        <Field key={e.category} label={`${e.label} (원)`} value={comma(expenses[e.category])} inputMode="numeric" placeholder="0"
          onChangeText={(t) => setExpenses((all) => ({ ...all, [e.category]: digits(t) }))} />
      ))}
      <Label>정기 용돈</Label>
      <Sub>승인한 요청은 자동으로 더해지니 정해진 용돈만 적어주세요.</Sub>
      {spending.allowances.map((a) => (
        <Field key={a.childId} label={`${a.name} 정기 용돈 (원)`} value={comma(regular[a.childId])} inputMode="numeric" placeholder="0"
          onChangeText={(t) => setRegular((all) => ({ ...all, [a.childId]: digits(t) }))} />
      ))}
      <ErrorText>{error}</ErrorText>
      <Row>
        <Button kind="plain" label="취소" onPress={onCancel} disabled={busy} />
        <Button label="저장" onPress={save} busy={busy} />
      </Row>
    </>
  );
}

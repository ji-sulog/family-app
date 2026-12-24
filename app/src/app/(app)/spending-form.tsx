import { useLocalSearchParams, useRouter } from 'expo-router';
import { useState } from 'react';
import { api, type Spending } from '../../api';
import { useToast } from '../../components/Toast';
import { Button, ErrorText, Field, LoadState, Screen, Section, Sub } from '../../components/ui';
import { comma, digits, monthName, thisMonth, won } from '../../format';
import { useLoad, useSubmit } from '../../hooks';

const toText = (amount: number | null) => (amount === null ? '' : String(amount));

/** 고친 칸만 보낸다. 엄마가 적는 동안 아빠가 고친 다른 칸을 옛 값으로 덮지 않는다. */
function changed(before: Record<string, string>, after: Record<string, string>) {
  return Object.fromEntries(
    Object.entries(after).filter(([key, value]) => value !== before[key]).map(([key, value]) => [key, Number(value)]),
  );
}

export default function SpendingFormScreen() {
  const month = useLocalSearchParams<{ month?: string }>().month ?? thisMonth();
  const { data, error, reload } = useLoad(() => api.spending(month));
  if (!data) return <Screen title="살림 적기" back="/spending"><LoadState loaded={false} error={error} onRetry={reload} /></Screen>;
  return <Form spending={data} />;
}

function Form({ spending }: { spending: Spending }) {
  const router = useRouter();
  const toast = useToast();
  // 처음 연 값을 기준으로 삼는다. 뒤에서 다시 불러와도 적던 내용이 바뀌지 않는다.
  const [before] = useState(() => ({
    expenses: Object.fromEntries(spending.expenses.map((e) => [e.category, toText(e.amount)])),
    regular: Object.fromEntries(spending.allowances.map((a) => [a.childId, toText(a.regular)])),
  }));
  const [expenses, setExpenses] = useState(before.expenses);
  const [regular, setRegular] = useState(before.regular);
  const { busy, error, submit } = useSubmit();
  const requested = spending.allowances.reduce((sum, a) => sum + a.requested, 0);
  const total = [...Object.values(expenses), ...Object.values(regular)].reduce((sum, v) => sum + Number(v), requested);

  const save = () => submit(async () => {
    await api.updateSpending(spending.month, {
      expenses: changed(before.expenses, expenses),
      regularAllowances: changed(before.regular, regular),
    });
    toast('저장했어요');
    if (router.canGoBack()) router.back();
    else router.replace('/spending');
  });

  return (
    <Screen title={`${monthName(spending.month)} 살림 적기`} sub="카테고리별 한 달 합계만 적으면 돼요." back="/spending"
      footer={<Button label={`합계 ${won(total)} 저장`} onPress={save} busy={busy} />}>
      <Section title="가족 지출 (원)">
        {spending.expenses.map((e) => (
          <Field key={e.category} label={e.label} value={comma(expenses[e.category])} inputMode="numeric" placeholder="아직 안 적었어요"
            onChangeText={(t) => setExpenses((all) => ({ ...all, [e.category]: digits(t) }))} />
        ))}
      </Section>
      <Section title="정기 용돈 (원)">
        <Sub>승인한 요청은 자동으로 더해지니, 정해진 용돈의 한 달 합계만 적어주세요.</Sub>
        {spending.allowances.map((a) => (
          <Field key={a.childId} label={a.name} value={comma(regular[a.childId])} inputMode="numeric" placeholder="0"
            hint={a.requested > 0 ? `승인된 요청 ${won(a.requested)}은 따로 더해져요.` : undefined}
            onChangeText={(t) => setRegular((all) => ({ ...all, [a.childId]: digits(t) }))} />
        ))}
      </Section>
      <ErrorText>{error}</ErrorText>
    </Screen>
  );
}

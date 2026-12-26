import { Redirect, useLocalSearchParams, useRouter } from 'expo-router';
import { api, ApiError, type Spending, type SpendingChange } from '../../api';
import { useToast } from '../../components/Toast';
import { Button, Field, LoadState, Screen, Section, Sub } from '../../components/ui';
import { DraftForm, RestoredNote, useDiscardDraft, useDraft } from '../../drafts';
import { addMonth, changeNote, comma, digits, monthName, thisMonth, won } from '../../format';
import { useLoad, useMoveIfHere, useSubmit } from '../../hooks';
import { useMe } from '../../session';

const toText = (amount: number | null) => (amount === null ? '' : String(amount));

const toAmount = (text: string) => (text === '' ? null : Number(text));

const texts = (spending: Spending) => ({
  expenses: Object.fromEntries(spending.expenses.map((e) => [e.category, toText(e.amount)])),
  regular: Object.fromEntries(spending.allowances.map((a) => [a.memberId, toText(a.regular)])),
});

/** 고친 칸만, 고치기 전에 본 금액과 함께 보낸다. 그 사이 다른 살림지기가 같은 칸을 고쳤으면 서버가 알려준다. */
function changed(before: Record<string, string>, after: Record<string, string>): Record<string, SpendingChange> {
  return Object.fromEntries(
    Object.entries(after).filter(([key, value]) => value !== before[key])
      .map(([key, value]) => [key, { seen: toAmount(before[key]), amount: toAmount(value) }]),
  );
}

type Texts = ReturnType<typeof texts>;

/** 새로 불러온 금액으로 바꾸되, 내가 고친 칸은 keep의 값을 둔다. */
const merge = (before: Texts, mine: Texts, latest: Texts, keep = mine): Texts => {
  const pick = (part: keyof Texts) => Object.fromEntries(
    Object.entries(latest[part]).map(([key, value]) => [key, mine[part][key] === before[part][key] ? value : keep[part][key]]),
  );
  return { expenses: pick('expenses'), regular: pick('regular') };
};

export default function SpendingFormScreen() {
  const month = useLocalSearchParams<{ month?: string }>().month ?? thisMonth();
  const { isKeeper } = useMe();
  const { data, error, reload } = useLoad(() => api.spending(month));
  if (!isKeeper) return <Redirect href="/spending" />;
  if (!data) return <Screen title="살림 적기" back="/spending"><LoadState loaded={false} error={error} onRetry={reload} /></Screen>;
  return <DraftForm name={`살림 적기/${month}`}><Form spending={data} /></DraftForm>;
}

function Form({ spending }: { spending: Spending }) {
  const router = useRouter();
  const toast = useToast();
  const discardDraft = useDiscardDraft();
  // 처음 연 값(before)을 기준으로 삼는다. 뒤에서 다시 불러와도 적던 내용이 바뀌지 않는다.
  // 쓰다 만 것을 이어 쓸 때 내가 고친 칸은 그때 본 금액도 그대로 둔다. 그래야 그 사이 다른 살림지기가 고친 것을 서버가 알려준다.
  const [{ before, mine }, setForm] = useDraft('amounts', { before: texts(spending), mine: texts(spending) }, (saved) => {
    const latest = texts(spending);
    return { before: merge(saved.before, saved.mine, latest, saved.before), mine: merge(saved.before, saved.mine, latest) };
  });
  const { expenses, regular } = mine;
  const write = (part: keyof Texts, key: string | number, text: string) =>
    setForm((form) => ({ ...form, mine: { ...form.mine, [part]: { ...form.mine[part], [key]: digits(text) } } }));
  // 정기 용돈은 달마다 같은 일이 많다. 저절로 적지 않고 살림지기가 눌러서 채운다
  const { data: last } = useLoad(() => api.spending(addMonth(spending.month, -1)));
  const lastRegular = last?.allowances.filter((a) => a.regular > 0 && !Number(regular[a.memberId] || 0)
    && spending.allowances.some((now) => now.memberId === a.memberId)) ?? [];
  const fillRegular = () => lastRegular.forEach((a) => write('regular', a.memberId, String(a.regular)));
  const { busy, error, submit } = useSubmit();
  const moveIfHere = useMoveIfHere();
  const requested = spending.allowances.reduce((sum, a) => sum + a.requested, 0);
  const total = [...Object.values(expenses), ...Object.values(regular)].reduce((sum, v) => sum + Number(v), requested);

  const save = () => submit(async () => {
    try {
      await api.updateSpending(spending.month, {
        expenses: changed(before.expenses, expenses),
        regularAllowances: changed(before.regular, regular),
      });
    } catch (e) {
      if (e instanceof ApiError && e.status === 409) {
        // 바뀐 금액을 읽어두었으므로, 알림을 보고 한 번 더 저장하면 내가 적은 대로 바뀐다
        const latest = texts(await api.spending(spending.month));
        setForm({ before: latest, mine: merge(before, mine, latest) });
      }
      throw e;
    }
    discardDraft();
    toast('저장했어요');
    moveIfHere(() => (router.canGoBack() ? router.back() : router.replace('/spending')));
  });

  return (
    <Screen title={`${monthName(spending.month)} 살림 적기`} sub="카테고리별 한 달 합계만 적으면 돼요." back="/spending"
      error={error} footer={<Button label={`합계 ${won(total)} 저장`} onPress={save} busy={busy} />}>
      <RestoredNote />
      <Section title="가족 지출 (원)">
        {spending.expenses.map((e) => (
          <Field key={e.category} label={e.label} value={comma(expenses[e.category])} inputMode="numeric" placeholder="아직 안 적었어요"
            hint={changeNote(spending.lastChanges.find((c) => c.category === e.category), e.amount)}
            onChangeText={(t) => write('expenses', e.category, t)} />
        ))}
      </Section>
      <Section title="정기 용돈 (원)">
        <Sub>승인한 요청은 자동으로 더해지니, 정해진 용돈의 한 달 합계만 적어주세요.</Sub>
        {lastRegular.length > 0 && (
          <Button kind="plain" label={`${Number(last!.month.slice(5))}월처럼 채우기: ${lastRegular.map((a) => `${a.name} ${won(a.regular)}`).join(', ')}`} onPress={fillRegular} />
        )}
        {spending.allowances.map((a) => (
          <Field key={a.memberId} label={a.name} value={comma(regular[a.memberId])} inputMode="numeric" placeholder="0"
            hint={[
              a.requested > 0 && `승인된 요청 ${won(a.requested)}은 따로 더해져요.`,
              changeNote(spending.lastChanges.find((c) => c.memberId === a.memberId), a.regular),
            ].filter(Boolean).join('\n') || undefined}
            onChangeText={(t) => write('regular', a.memberId, t)} />
        ))}
      </Section>
    </Screen>
  );
}

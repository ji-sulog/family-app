import { randomUUID } from 'expo-crypto';
import { useLocalSearchParams, useRouter } from 'expo-router';
import { type ReactNode, useState } from 'react';
import { api, type FamilyRequest } from '../api';
import { useLoad, useSubmit } from '../hooks';
import { useRequests } from '../requests';
import { useToast } from './Toast';
import { Button, ErrorText, LoadState, Screen } from './ui';

export type RequestDraft = { idempotencyKey: string; previousRequestId: number | null };

/** 다시 올릴 때 앞 요청을 먼저 불러온 뒤에 양식을 연다. 주소로 바로 열거나 새로고침해도 된다. */
export function WithPrevious({ title, children }: { title: string; children: (previous?: FamilyRequest) => ReactNode }) {
  const previousId = Number(useLocalSearchParams<{ previous?: string }>().previous) || undefined;
  const { data, error, reload } = useLoad(async () => ({ previous: previousId ? await api.request(previousId) : undefined }));
  if (!data) return <Screen title={title} back="/"><LoadState loaded={false} error={error} onRetry={reload} /></Screen>;
  return children(data.previous);
}

/** 세 종류의 요청 양식이 함께 쓰는 틀. 보내면 방금 올린 요청의 결재란으로 간다. */
export function RequestForm({ title, sub, previous, ready, send, children }: {
  title: string;
  sub?: string;
  previous?: FamilyRequest;
  ready: boolean;
  send: (draft: RequestDraft) => Promise<FamilyRequest>;
  children: ReactNode;
}) {
  const router = useRouter();
  const toast = useToast();
  const { reload } = useRequests();
  // 화면을 열 때 한 번만 만든다. 누를 때마다 만들면 두 번 눌렀을 때 요청도 두 건이 된다.
  const [idempotencyKey] = useState(() => randomUUID());
  const { busy, error, submit } = useSubmit();

  const onSend = () => submit(async () => {
    const created = await send({ idempotencyKey, previousRequestId: previous?.id ?? null });
    await reload();
    toast('요청을 올렸어요. 도장을 기다려봐요', 'hello');
    router.replace(`/request/${created.id}`);
  });

  return (
    <Screen title={previous ? '고쳐서 다시 올리기' : title} back="/"
      sub={previous ? '지난 요청은 그대로 남고, 새 요청으로 올라가요.' : sub}
      footer={<Button label="요청 보내기" onPress={onSend} busy={busy} disabled={!ready} />}
    >
      {children}
      <ErrorText>{error}</ErrorText>
    </Screen>
  );
}

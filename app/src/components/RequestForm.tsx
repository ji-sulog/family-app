import { randomUUID } from 'expo-crypto';
import { useLocalSearchParams, useRouter } from 'expo-router';
import { type ReactNode, useState } from 'react';
import { api, ApiError, type FamilyRequest } from '../api';
import { DraftForm, RestoredNote, useDiscardDraft, useDraft } from '../drafts';
import { useLoad, useMoveIfHere, useSubmit } from '../hooks';
import { useRequests } from '../requests';
import { useToast } from './Toast';
import { Button, Card, Label, LoadState, Screen, Sub } from './ui';

export type RequestDraft = { idempotencyKey: string; previousRequestId: number | null };

/** 다시 올릴 때 앞 요청을 먼저 불러온 뒤에 양식을 연다. 주소로 바로 열거나 새로고침해도 된다. */
export function WithPrevious({ title, children }: { title: string; children: (previous?: FamilyRequest) => ReactNode }) {
  const previousId = Number(useLocalSearchParams<{ previous?: string }>().previous) || undefined;
  const { data, error, reload } = useLoad(async () => ({ previous: previousId ? await api.request(previousId) : undefined }));
  if (!data) return <Screen title={title} back="/"><LoadState loaded={false} error={error} onRetry={reload} /></Screen>;
  return <DraftForm name={`${title}/${previousId ?? ''}`}>{children(data.previous)}</DraftForm>;
}

/** 세 종류의 요청 양식이 함께 쓰는 틀. 보내면 방금 올린 요청의 결재란으로 간다. */
export function RequestForm({ title, sub, previous, missing, send, children }: {
  title: string;
  sub?: string;
  previous?: FamilyRequest;
  /** 아직 적지 않아 보낼 수 없는 것. 다 적었으면 비운다. */
  missing: string | false;
  send: (draft: RequestDraft) => Promise<FamilyRequest>;
  children: ReactNode;
}) {
  const router = useRouter();
  const toast = useToast();
  const { reload } = useRequests();
  const discardDraft = useDiscardDraft();
  const moveIfHere = useMoveIfHere();
  // 다른 기기에서 먼저 올렸다. 다시 눌러도 같으므로 요청함으로 가게 한다
  const [taken, setTaken] = useState(false);
  // 처음 보낼 때 한 번만 만든다. 누를 때마다 만들면 두 번 눌렀을 때 요청도 두 건이 된다.
  // 답을 못 받고 나갔다가 와서 다시 보내도 같은 요청이게 쓰던 글과 함께 남긴다.
  const [savedKey, saveKey] = useDraft<string | null>('idempotencyKey', null);
  const { busy, error, submit } = useSubmit();
  const rejection = previous?.approvers.find((a) => a.decision === 'REJECTED');

  const onSend = () => submit(async () => {
    const idempotencyKey = savedKey ?? randomUUID();
    saveKey(idempotencyKey);
    const created = await send({ idempotencyKey, previousRequestId: previous?.id ?? null }).catch((e) => {
      if (e instanceof ApiError && e.status === 409) {
        setTaken(true);
        void reload();
      }
      throw e;
    });
    discardDraft();
    await reload();
    toast('요청을 올렸어요. 도장을 기다려봐요', 'hello');
    moveIfHere(() => router.replace(`/request/${created.id}`));
  });

  return (
    <Screen title={previous ? '고쳐서 다시 올리기' : title} back="/"
      sub={previous ? '지난 요청은 그대로 남고, 새 요청으로 올라가요.' : sub}
      footer={taken ? <Button label="요청함으로 가기" onPress={() => { discardDraft(); router.dismissTo('/requests'); }} />
        : <Button label="요청 보내기" onPress={onSend} busy={busy} disabled={!!missing} />}
      note={missing || undefined} error={error}
    >
      <RestoredNote />
      {rejection && <Card tone="soft"><Label>{rejection.name}의 거절 이유</Label><Sub>{rejection.comment}</Sub></Card>}
      {children}
    </Screen>
  );
}

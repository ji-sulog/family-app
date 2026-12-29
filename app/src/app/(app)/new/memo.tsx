import { randomUUID } from 'expo-crypto';
import { useLocalSearchParams, useRouter } from 'expo-router';
import { api, ApiError, type Memo } from '../../../api';
import { PAPER_FULL, PAPER_MAX, PaperInput } from '../../../components/Paper';
import { useToast } from '../../../components/Toast';
import { Button, LoadState, Screen } from '../../../components/ui';
import { DraftForm, RestoredNote, useDiscardDraft, useDraft } from '../../../drafts';
import { useLoad, useMoveIfHere, useSubmit } from '../../../hooks';

/** 고칠 때는 메모를 먼저 불러온다. 주소로 바로 열거나 새로고침해도 된다. */
export default function NewMemo() {
  const id = Number(useLocalSearchParams<{ edit?: string }>().edit) || undefined;
  const { data, error, reload } = useLoad(async () => ({ memo: id ? await api.memo(id) : undefined }));
  if (!data) return <Screen title="메모 고치기" back="/letters"><LoadState loaded={false} error={error} onRetry={reload} /></Screen>;
  return <DraftForm name={`memo/${id ?? ''}`}><Form memo={data.memo} /></DraftForm>;
}

function Form({ memo }: { memo?: Memo }) {
  const router = useRouter();
  const toast = useToast();
  const discard = useDiscardDraft();
  const moveIfHere = useMoveIfHere();
  // 답을 못 받고 나갔다가 와서 다시 저장해도 같은 메모이게 쓰던 글과 함께 남긴다
  const [savedKey, saveKey] = useDraft<string | null>('idempotencyKey', null);
  // 어느 글을 보고 고쳤는지도 함께 남긴다. 그 사이 다른 기기에서 고쳤으면 서버가 알려준다
  const [draft, setDraft] = useDraft('draft', { body: memo?.body ?? '', version: memo?.version ?? 0 });
  const { busy, error, submit } = useSubmit();
  const body = draft.body.trim();

  const write = async () => {
    const idempotencyKey = savedKey ?? randomUUID();
    saveKey(idempotencyKey);
    const written = await api.writeMemo({ idempotencyKey, body });
    // 앞서 저장됐는데 답만 못 받았으면 처음 적은 글이 돌아온다. 그 뒤에 고친 것을 마저 저장한다
    return written.body === body ? written : api.editMemo(written.id, { body, version: written.version });
  };
  const save = () => submit(async () => {
    const saved = memo ? await api.editMemo(memo.id, { body, version: draft.version }).catch((e) => {
      // 다시 열라고 안내하므로 옛 초안은 버린다. 남기면 다시 열어도 옛 글로 또 막힌다. 화면의 글은 복사할 수 있게 그대로 있다
      if (e instanceof ApiError && e.status === 409) discard();
      throw e;
    }) : await write();
    discard();
    toast('메모를 저장했어요');
    moveIfHere(() => router.dismissTo(`/memo/${saved.id}`));
  });

  return (
    <Screen title={memo ? '메모 고치기' : '메모 쓰기'} sub="가족의 화면에는 보이지 않아요." back="/letters"
      footer={<Button label="메모 저장" onPress={save} busy={busy} disabled={!body} />}
      note={(!body && '메모를 적어주세요.') || (draft.body.length >= PAPER_MAX && PAPER_FULL) || undefined} error={error}>
      <RestoredNote />
      <PaperInput label="메모 내용" value={draft.body} onChangeText={(text) => setDraft({ ...draft, body: text })} editable={!busy}
        placeholder="기억해둘 것이나 오늘 있었던 일을 적어보세요" />
    </Screen>
  );
}

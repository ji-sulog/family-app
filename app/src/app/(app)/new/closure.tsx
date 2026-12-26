import { Redirect } from 'expo-router';
import { api, type FamilyRequest } from '../../../api';
import { RequestForm, WithPrevious } from '../../../components/RequestForm';
import { Field } from '../../../components/ui';
import { useDraft } from '../../../drafts';
import { useMe } from '../../../session';

const TITLE = '우리 집 탈퇴 요청';

export default function NewClosure() {
  if (!useMe().isKeeper) return <Redirect href="/" />;
  return <WithPrevious title={TITLE}>{(previous) => <Form previous={previous} />}</WithPrevious>;
}

function Form({ previous }: { previous?: FamilyRequest }) {
  const [reason, setReason] = useDraft('reason', previous?.reason ?? '');
  return (
    <RequestForm title={TITLE} sub="다른 살림지기가 모두 승인하면 7일 뒤에 우리 집 기록이 모두 지워져요. 그 전에는 취소할 수 있어요."
      previous={previous} missing={!reason.trim() && '왜 탈퇴하려는지 적으면 보낼 수 있어요.'}
      send={(draft) => api.submitClosure({ ...draft, reason: reason.trim() })}
    >
      <Field label="왜 탈퇴하려고 해요?" value={reason} onChangeText={setReason} maxLength={500} multiline
        placeholder="이제 다른 방법으로 이야기하기로 했어요" />
    </RequestForm>
  );
}

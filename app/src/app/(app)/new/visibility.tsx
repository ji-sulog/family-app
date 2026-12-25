import { Redirect } from 'expo-router';
import { api, type FamilyRequest } from '../../../api';
import { RequestForm, WithPrevious } from '../../../components/RequestForm';
import { Field } from '../../../components/ui';
import { useDraft } from '../../../drafts';
import { useMe } from '../../../session';

const TITLE = '더 보고 싶다고 요청';

export default function NewVisibility() {
  if (useMe().isParent) return <Redirect href="/" />;
  return <WithPrevious title={TITLE}>{(previous) => <Form previous={previous} />}</WithPrevious>;
}

function Form({ previous }: { previous?: FamilyRequest }) {
  const [reason, setReason] = useDraft('reason', previous?.reason ?? '');
  return (
    <RequestForm title={TITLE} sub="지금은 공동 지출만 보여요. 부모님 중 한 분이 승인하면 모든 지출을 볼 수 있어요."
      previous={previous} missing={!reason.trim() && '왜 더 보고 싶은지 적으면 보낼 수 있어요.'}
      send={(draft) => api.submitVisibility({ ...draft, reason: reason.trim() })}
    >
      <Field label="왜 더 보고 싶어요?" value={reason} onChangeText={setReason} maxLength={500} multiline
        placeholder="생활비도 같이 보고 싶어요" />
    </RequestForm>
  );
}

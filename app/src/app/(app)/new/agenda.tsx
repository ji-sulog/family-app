import { View } from 'react-native';
import { api, type FamilyRequest } from '../../../api';
import { RequestForm, WithPrevious } from '../../../components/RequestForm';
import { Chip, Field, Label, LoadState, Row, Sub } from '../../../components/ui';
import { useDraft } from '../../../drafts';
import { useLoad } from '../../../hooks';
import { useMe } from '../../../session';

const TITLE = '가족에게 물어보기';

export default function NewAgenda() {
  return <WithPrevious title={TITLE}>{(previous) => <Form previous={previous} />}</WithPrevious>;
}

function Form({ previous }: { previous?: FamilyRequest }) {
  const me = useMe();
  const family = useLoad(api.members);
  const [title, setTitle] = useDraft('title', previous?.title ?? '');
  const [reason, setReason] = useDraft('reason', previous?.reason ?? '');
  const [approverIds, setApproverIds] = useDraft<number[]>('approverIds', previous?.approvers.map((a) => a.memberId) ?? []);
  const [openToFamily, setOpenToFamily] = useDraft('openToFamily', previous?.openToFamily ?? false);
  const others = family.data?.filter((m) => m.id !== me.id) ?? [];
  const joined = others.filter((m) => m.joined);
  const notJoined = others.filter((m) => !m.joined);

  const toggle = (id: number) =>
    setApproverIds((ids) => (ids.includes(id) ? ids.filter((i) => i !== id) : [...ids, id]));

  return (
    <RequestForm title={TITLE} sub="집에서 같이 정할 일을 올려요." previous={previous}
      missing={(!title.trim() && '무엇을 정할지 적어주세요.') || (!reason.trim() && '왜 그렇게 하고 싶은지 적어주세요.')
        || (approverIds.length === 0 && '결정할 사람을 골라주세요.')}
      send={(draft) => api.submitAgenda({ ...draft, title: title.trim(), reason: reason.trim(), approverIds, openToFamily })}
    >
      <Field label="무엇을 정할까요?" value={title} onChangeText={setTitle} maxLength={100} placeholder="방학에 할머니 댁 가기" />
      <Field label="왜 그렇게 하고 싶어요?" value={reason} onChangeText={setReason} maxLength={500} multiline
        placeholder="오래 못 뵈어서 일주일 다녀오고 싶어요" />
      <View style={{ gap: 10 }}>
        <Label>누가 결정할까요?</Label>
        <LoadState loaded={!!family.data} error={family.error} onRetry={family.reload} />
        <Row>
          {joined.map((m) => (
            <Chip key={m.id} role="checkbox" label={m.name} selected={approverIds.includes(m.id)} onPress={() => toggle(m.id)} />
          ))}
          {joined.length > 1 && approverIds.length < joined.length && (
            <Chip role="button" label="모두 고르기" onPress={() => setApproverIds(joined.map((m) => m.id))} />
          )}
        </Row>
        <Sub>고른 사람이 모두 승인해야 통과돼요. 한 명이라도 거절하면 끝나요.</Sub>
        {notJoined.length > 0 && <Sub>들어오면 고를 수 있어요: {notJoined.map((m) => m.name).join(', ')}</Sub>}
      </View>
      <View style={{ gap: 10 }}>
        <Label>누구에게 보일까요?</Label>
        <Row>
          <Chip label="관계있는 사람만" selected={!openToFamily} onPress={() => setOpenToFamily(false)} />
          <Chip label="가족 모두" selected={openToFamily} onPress={() => setOpenToFamily(true)} />
        </Row>
        <Sub>{openToFamily ? '결정은 고른 사람만 하고, 다른 가족은 보기만 해요.' : '나와 고른 사람, 살림지기만 봐요.'}</Sub>
      </View>
    </RequestForm>
  );
}

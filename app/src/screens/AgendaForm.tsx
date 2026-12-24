import { randomUUID } from 'expo-crypto';
import { useState } from 'react';
import type { FamilyRequest } from '../api';
import { useSession, useSubmit } from '../session';
import { Button, Chip, ErrorText, Field, Label, Row, Sub, Title } from '../ui';

export function AgendaForm({ previous, onDone, onCancel }: {
  previous?: FamilyRequest;
  onDone: () => void;
  onCancel: () => void;
}) {
  const { api, me, family } = useSession();
  const [idempotencyKey] = useState(() => randomUUID());
  const [title, setTitle] = useState(previous?.title ?? '');
  const [reason, setReason] = useState(previous?.reason ?? '');
  const [approverIds, setApproverIds] = useState<number[]>(previous?.approvers.map((a) => a.memberId) ?? []);
  const { busy, error, submit } = useSubmit();

  const toggle = (id: number) =>
    setApproverIds((ids) => (ids.includes(id) ? ids.filter((i) => i !== id) : [...ids, id]));

  const send = () => submit(async () => {
    await api.submitAgenda({
      idempotencyKey,
      title: title.trim(),
      reason: reason.trim(),
      approverIds,
      previousRequestId: previous?.id ?? null,
    });
    onDone();
  });

  return (
    <>
      <Title>{previous ? '의제 다시 올리기' : '의제 올리기'}</Title>
      {previous && <Sub>지난 의제는 그대로 남고, 새 의제로 올라가요.</Sub>}
      <Field label="무엇을 정할까요?" value={title} onChangeText={setTitle} maxLength={100} placeholder="방학에 할머니 댁 가기" />
      <Field label="왜 그렇게 하고 싶어요?" value={reason} onChangeText={setReason} maxLength={500} multiline
        placeholder="오래 못 뵈어서 일주일 다녀오고 싶어요" />
      <Label>누가 결정할까요?</Label>
      <Row>
        {family.filter((m) => m.id !== me.id).map((m) => (
          <Chip key={m.id} role="checkbox" label={m.name} selected={approverIds.includes(m.id)} onPress={() => toggle(m.id)} />
        ))}
      </Row>
      <Sub>고른 사람이 모두 승인해야 통과돼요. 한 명이라도 반려하면 끝나요.</Sub>
      <ErrorText>{error}</ErrorText>
      <Row>
        <Button kind="plain" label="취소" onPress={onCancel} disabled={busy} />
        <Button label="의제 보내기" onPress={send} busy={busy}
          disabled={!title.trim() || !reason.trim() || approverIds.length === 0} />
      </Row>
    </>
  );
}

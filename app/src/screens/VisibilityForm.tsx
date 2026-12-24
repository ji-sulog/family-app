import { randomUUID } from 'expo-crypto';
import { useState } from 'react';
import type { FamilyRequest } from '../api';
import { useSession, useSubmit } from '../session';
import { Button, ErrorText, Field, Row, Sub, Title } from '../ui';

export function VisibilityForm({ previous, onDone, onCancel }: {
  previous?: FamilyRequest;
  onDone: () => void;
  onCancel: () => void;
}) {
  const { api } = useSession();
  const [idempotencyKey] = useState(() => randomUUID());
  const [reason, setReason] = useState(previous?.reason ?? '');
  const { busy, error, submit } = useSubmit();

  const send = () => submit(async () => {
    await api.submitVisibility({ idempotencyKey, reason: reason.trim(), previousRequestId: previous?.id ?? null });
    onDone();
  });

  return (
    <>
      <Title>범위 넓혀달라고 요청</Title>
      <Sub>지금은 공동 지출만 보여요. 부모님 중 한 분이 승인하면 모든 지출을 볼 수 있어요.</Sub>
      <Field label="왜 더 보고 싶어요?" value={reason} onChangeText={setReason} maxLength={500} multiline
        placeholder="생활비도 같이 보고 싶어요" />
      <ErrorText>{error}</ErrorText>
      <Row>
        <Button kind="plain" label="취소" onPress={onCancel} disabled={busy} />
        <Button label="요청 보내기" onPress={send} busy={busy} disabled={!reason.trim()} />
      </Row>
    </>
  );
}

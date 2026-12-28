import { useLocalSearchParams, useRouter } from 'expo-router';
import { useState } from 'react';
import { View } from 'react-native';
import { api } from '../../../api';
import { Paper } from '../../../components/Paper';
import { useToast } from '../../../components/Toast';
import { Button, ErrorText, LoadState, Row, Screen, Sub } from '../../../components/ui';
import { dateTime } from '../../../format';
import { useLoad, useMoveIfHere, useSubmit } from '../../../hooks';

export default function MemoScreen() {
  const id = Number(useLocalSearchParams<{ id: string }>().id);
  const router = useRouter();
  const toast = useToast();
  const { data: memo, error, reload } = useLoad(() => api.memo(id));
  const [confirming, setConfirming] = useState(false);
  const { busy, error: failed, submit } = useSubmit();
  const moveIfHere = useMoveIfHere();

  const remove = () => submit(async () => {
    await api.removeMemo(id);
    toast('메모를 지웠어요');
    moveIfHere(() => (router.canGoBack() ? router.back() : router.replace('/letters')));
  });

  if (!memo) return <Screen title="메모" back="/letters"><LoadState loaded={false} error={error} onRetry={reload} /></Screen>;
  return (
    <Screen title="메모" sub={`${dateTime(memo.writtenAt)}에 씀`} back="/letters" onRefresh={reload}>
      <LoadState loaded error={error} onRetry={reload} />
      <Paper>{memo.body}</Paper>
      <View style={{ gap: 10 }}>
        {confirming && <Sub>지우면 되돌릴 수 없어요.</Sub>}
        <ErrorText>{failed}</ErrorText>
        <Row>
          {confirming ? <Button kind="plain" label="그만두기" disabled={busy} onPress={() => setConfirming(false)} />
            : <Button kind="plain" icon="create-outline" label="메모 고치기" onPress={() => router.push(`/new/memo?edit=${id}`)} />}
          <Button kind="plain" icon="trash-outline" label={confirming ? '정말 지우기' : '메모 지우기'} busy={busy}
            onPress={() => (confirming ? void remove() : setConfirming(true))} />
        </Row>
      </View>
    </Screen>
  );
}

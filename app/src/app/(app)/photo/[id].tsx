import { useLocalSearchParams, useRouter } from 'expo-router';
import { useState } from 'react';
import { StyleSheet, View } from 'react-native';
import { api, ApiError } from '../../../api';
import { PhotoImage } from '../../../components/PhotoImage';
import { Text } from '../../../components/Text';
import { useToast } from '../../../components/Toast';
import { Button, Empty, ErrorText, LoadState, Row, Screen, Sub, TextLink } from '../../../components/ui';
import { dateTime, josa } from '../../../format';
import { useLoad, useMoveIfHere, useSubmit } from '../../../hooks';
import { colors } from '../../../theme';

export default function PhotoScreen() {
  const id = Number(useLocalSearchParams<{ id: string }>().id);
  const router = useRouter();
  const toast = useToast();
  const { data: p, error, canRetry, reload } = useLoad(() => api.photo(id));
  const [confirming, setConfirming] = useState(false);
  const { busy, error: failed, submit } = useSubmit();
  const moveIfHere = useMoveIfHere();

  const remove = () => submit(async () => {
    // 다른 곳에서 먼저 지웠어도 하려던 일은 끝난 것이다
    await api.removePhoto(id).catch((e) => { if (!(e instanceof ApiError && e.status === 404)) throw e; });
    toast('사진을 지웠어요');
    moveIfHere(() => (router.canGoBack() ? router.back() : router.replace('/photos')));
  });

  if (!p && !canRetry) {
    return (
      <Screen title="사진" back="/photos">
        <Empty title="지워진 사진이에요"><TextLink label="우리 집 사진 보기" onPress={() => router.replace('/photos')} /></Empty>
      </Screen>
    );
  }
  if (!p) return <Screen title="사진" back="/photos"><LoadState loaded={false} error={error} onRetry={reload} /></Screen>;
  return (
    <Screen title={`${josa(p.uploaderName, '이', '가')} 올린 사진`} sub={dateTime(p.uploadedAt)} back="/photos">
      <LoadState loaded error={error} onRetry={reload} />
      <PhotoImage photo={p} size="FULL" style={{ aspectRatio: p.width / p.height }} />
      {!!p.caption && <Text selectable style={styles.caption}>{p.caption}</Text>}
      {p.canDelete && (
        <View style={{ gap: 10 }}>
          {confirming && <Sub>지우면 가족 모두에게서 사라지고 되돌릴 수 없어요.</Sub>}
          <ErrorText>{failed}</ErrorText>
          <Row>
            {confirming && <Button kind="plain" label="그만두기" disabled={busy} onPress={() => setConfirming(false)} />}
            <Button kind="plain" icon="trash-outline" label={confirming ? '정말 지우기' : '사진 지우기'} busy={busy}
              onPress={() => (confirming ? void remove() : setConfirming(true))} />
          </Row>
        </View>
      )}
    </Screen>
  );
}

const styles = StyleSheet.create({
  caption: { color: colors.ink, fontSize: 17, lineHeight: 28 },
});

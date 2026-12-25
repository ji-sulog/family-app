import { useLocalSearchParams, useRouter } from 'expo-router';
import { useState } from 'react';
import { StyleSheet, View } from 'react-native';
import { api } from '../../../api';
import { PhotoImage } from '../../../components/PhotoImage';
import { Text } from '../../../components/Text';
import { useToast } from '../../../components/Toast';
import { Button, ErrorText, LoadState, Row, Screen, Sub } from '../../../components/ui';
import { dateTime, josa } from '../../../format';
import { useLoad, useSubmit } from '../../../hooks';
import { colors } from '../../../theme';

export default function PhotoScreen() {
  const id = Number(useLocalSearchParams<{ id: string }>().id);
  const router = useRouter();
  const toast = useToast();
  const { data: p, error, reload } = useLoad(() => api.photo(id));
  const [confirming, setConfirming] = useState(false);
  const { busy, error: failed, submit } = useSubmit();

  const remove = () => submit(async () => {
    await api.removePhoto(id);
    toast('사진을 지웠어요');
    if (router.canGoBack()) router.back();
    else router.replace('/photos');
  });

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

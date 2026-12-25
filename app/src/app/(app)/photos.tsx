import { useRouter } from 'expo-router';
import { useState } from 'react';
import { StyleSheet, View } from 'react-native';
import { api } from '../../api';
import { PhotoThumb } from '../../components/PhotoImage';
import { Button, Empty, LoadState, Screen } from '../../components/ui';
import { useLoad } from '../../hooks';

/** 앞에서부터 pages쪽까지. 그사이 올라오거나 지워져도 빠지는 사진이 없게 매번 처음부터 읽는다. */
async function load(pages: number) {
  let page = await api.photos();
  const photos = [...page.photos];
  for (let i = 1; i < pages && page.hasMore; i++) {
    page = await api.photos(photos[photos.length - 1].id);
    photos.push(...page.photos);
  }
  return { photos, hasMore: page.hasMore, pages };
}

export default function PhotosScreen() {
  const router = useRouter();
  const [pages, setPages] = useState(1);
  const { data, error, reload } = useLoad(() => load(pages), { version: pages });

  return (
    <Screen title="우리 집 사진" sub="올린 사진은 우리 가족 모두가 봐요." back="/" onRefresh={reload}
      footer={<Button icon="image-outline" label="사진 올리기" onPress={() => router.push('/new/photo')} />}>
      <LoadState loaded={!!data} error={error} onRetry={reload} />
      {!!data?.photos.length && (
        <View style={styles.grid}>{data.photos.map((p) => <PhotoThumb key={p.id} photo={p} style={styles.cell} />)}</View>
      )}
      {data?.hasMore && <Button kind="plain" label="지난 사진 더 보기" busy={data.pages !== pages && !error} onPress={() => setPages((n) => n + 1)} />}
      {data?.photos.length === 0 && <Empty title="아직 사진이 없어요">오늘 있었던 일을 한 장 남겨보세요.</Empty>}
    </Screen>
  );
}

const styles = StyleSheet.create({
  grid: { flexDirection: 'row', flexWrap: 'wrap', justifyContent: 'space-between', rowGap: 10 },
  cell: { width: '48.5%' },
});

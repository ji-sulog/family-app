import { useRouter } from 'expo-router';
import { useState } from 'react';
import { api } from '../../api';
import { BulletinCard } from '../../components/BulletinCard';
import { Button, Empty, LoadState, Screen } from '../../components/ui';
import { useLoad } from '../../hooks';

/** 앞에서부터 pages쪽까지. 그사이 올라오거나 내려가도 빠지는 것이 없게 매번 처음부터 읽는다. */
async function load(pages: number) {
  let page = await api.bulletins();
  const bulletins = [...page.bulletins];
  for (let i = 1; i < pages && page.hasMore; i++) {
    page = await api.bulletins(bulletins[bulletins.length - 1].id);
    bulletins.push(...page.bulletins);
  }
  return { bulletins, hasMore: page.hasMore, pages };
}

export default function BulletinsScreen() {
  const router = useRouter();
  const [pages, setPages] = useState(1);
  const { data, error, reload } = useLoad(() => load(pages), { version: pages });

  return (
    <Screen title="가족 공지" sub="우리 가족 모두가 봐요." back="/" onRefresh={reload}
      footer={<Button icon="megaphone-outline" label="공지 쓰기" onPress={() => router.push('/new/bulletin')} />}>
      <LoadState loaded={!!data} error={error} onRetry={reload} />
      {data?.bulletins.map((b) => <BulletinCard key={b.id} bulletin={b} onChange={reload} />)}
      {data?.hasMore && <Button kind="plain" label="지난 공지 더 보기" busy={data.pages !== pages && !error} onPress={() => setPages((n) => n + 1)} />}
      {data?.bulletins.length === 0 && <Empty title="아직 공지가 없어요">가족 모두가 알아야 할 일을 적어두세요.</Empty>}
    </Screen>
  );
}

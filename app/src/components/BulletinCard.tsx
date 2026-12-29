import { useState } from 'react';
import { StyleSheet } from 'react-native';
import { api, ApiError, type Bulletin } from '../api';
import { ago, dateName } from '../format';
import { useSubmit } from '../hooks';
import { colors } from '../theme';
import { Text } from './Text';
import { useToast } from './Toast';
import { Button, Card, ErrorText, Row, Sub, TextLink } from './ui';

/** 공지 하나. 확인하거나 내리면 onChange로 목록을 다시 부른다. */
export function BulletinCard({ bulletin: b, onChange }: { bulletin: Bulletin; onChange: () => Promise<unknown> }) {
  const toast = useToast();
  const [doing, setDoing] = useState<'check' | 'remove'>('check');
  const { busy, error, submit } = useSubmit(doing);
  const removing = doing === 'remove';
  // 지난 공지는 더 확인할 수 없으니 "아직"을 세지 않는다
  const who = b.checked.length > 0 && b.waiting.length === 0 ? '모두 확인했어요'
    : [b.checked.length > 0 && `확인: ${b.checked.join(', ')}`, !b.past && b.waiting.length > 0 && `아직: ${b.waiting.join(', ')}`].filter(Boolean).join(' · ');

  const check = () => submit(async () => {
    // 보는 사이에 내려갔으면 목록에서도 없앤다. 그대로 두면 계속 누르게 된다
    await api.checkBulletin(b.id).catch((e) => {
      if (!(e instanceof ApiError && e.status === 404)) throw e;
      toast('이미 내려간 공지예요');
    });
    await onChange();
  });
  const remove = () => submit(async () => {
    // 다른 곳에서 먼저 내렸어도 하려던 일은 끝난 것이다
    await api.removeBulletin(b.id).catch((e) => { if (!(e instanceof ApiError && e.status === 404)) throw e; });
    toast('공지를 내렸어요');
    await onChange();
  });

  return (
    <Card>
      <Text selectable style={styles.body}>{b.body}</Text>
      <Sub>{b.authorName} · {ago(b.postedAt)} · {b.past ? '지난 공지' : `${dateName(b.showUntil)}까지`}</Sub>
      {!!who && <Sub>{who}</Sub>}
      {removing && <Sub>내리면 가족 모두에게서 사라지고 되돌릴 수 없어요.</Sub>}
      <ErrorText>{error}</ErrorText>
      {removing ? (
        <Row>
          <Button kind="plain" label="그만두기" disabled={busy} onPress={() => setDoing('check')} />
          <Button kind="plain" icon="trash-outline" label="정말 내리기" busy={busy} onPress={remove} />
        </Row>
      ) : (
        <>
          {b.myTurn && <Button kind="plain" icon="checkmark" label="확인했어요" busy={busy} onPress={check} />}
          {b.canRemove && !busy && <TextLink label="공지 내리기" onPress={() => setDoing('remove')} />}
        </>
      )}
    </Card>
  );
}

const styles = StyleSheet.create({
  body: { color: colors.ink, fontSize: 17, lineHeight: 27 },
});

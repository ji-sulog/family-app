import { useLocalSearchParams, useRouter } from 'expo-router';
import { StyleSheet, View } from 'react-native';
import { api } from '../../../api';
import { Avatar } from '../../../components/Avatar';
import { Text } from '../../../components/Text';
import { Button, Card, LoadState, Screen, Sub, TextLink } from '../../../components/ui';
import { dateTime, josa } from '../../../format';
import { useLoad } from '../../../hooks';
import { useUnreadLetters } from '../../../letters';
import { useMe } from '../../../session';
import { colors } from '../../../theme';

export default function LetterScreen() {
  const id = Number(useLocalSearchParams<{ id: string }>().id);
  const router = useRouter();
  const me = useMe();
  const { reload: reloadUnread } = useUnreadLetters();
  const { data: l, error, reload } = useLoad(async () => {
    const letter = await api.openLetter(id);
    void reloadUnread();
    return letter;
  });

  if (!l) return <Screen title="편지" back="/letters"><LoadState loaded={false} error={error} onRetry={reload} /></Screen>;
  const mine = l.senderId === me.id;
  const what = l.replyToId ? '답장' : '편지';
  const others = l.recipients.filter((r) => r.memberId !== me.id).map((r) => r.name).join(', ');

  return (
    <Screen title={mine ? `${others}에게 보낸 ${what}` : `${l.senderName}의 ${what}`} sub={dateTime(l.sentAt)} back="/letters" onRefresh={reload}
      footer={!mine && <Button icon="create-outline" label="답장 쓰기" onPress={() => router.push(`/new/letter?reply=${l.id}`)} />}>
      <LoadState loaded error={error} onRetry={reload} />
      <View style={styles.paper}>
        <Text selectable style={styles.body}>{l.body}</Text>
      </View>
      {mine ? (
        <Card>
          {l.recipients.map((r) => (
            <View key={r.memberId} style={styles.person}>
              <Avatar id={r.memberId} name={r.name} joined size={36} />
              <View style={{ flex: 1 }}>
                <Sub>{josa(r.name, '은', '는')} {r.readAt ? `${dateTime(r.readAt)}에 읽었어요` : '아직 안 읽었어요'}</Sub>
              </View>
            </View>
          ))}
        </Card>
      ) : !!others && <Sub>{others}도 함께 받았어요.</Sub>}
      {l.replyToId && <TextLink label="어떤 편지의 답장인지 보기" onPress={() => router.push(`/letter/${l.replyToId}`)} />}
    </Screen>
  );
}

const styles = StyleSheet.create({
  paper: { minHeight: 240, padding: 22, backgroundColor: colors.card, borderRadius: 12, borderWidth: 1, borderColor: colors.line },
  body: { color: colors.ink, fontSize: 17, lineHeight: 30 },
  person: { flexDirection: 'row', alignItems: 'center', gap: 10 },
});

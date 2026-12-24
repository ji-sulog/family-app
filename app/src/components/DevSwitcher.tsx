import { useEffect, useState } from 'react';
import { Pressable, StyleSheet, View } from 'react-native';
import { call, type Member } from '../api';
import { useSession } from '../session';
import { colors } from '../theme';
import { Text } from './Text';

type Sample = Pick<Member, 'id' | 'name'>;

/** 개발용. 예시 가족으로 바꿔가며 본다. 배포판에는 들어가지 않고, 서버에도 local 프로필에만 있다. */
export function DevSwitcher() {
  const { me, refresh } = useSession();
  const [members, setMembers] = useState<Sample[]>([]);

  useEffect(() => {
    call<Sample[]>('GET', '/api/local/members').then(setMembers, () => setMembers([]));
  }, []);

  if (members.length === 0) return null;
  return (
    <View style={styles.bar}>
      <Text style={styles.text}>개발용</Text>
      {members.map((m) => (
        <Pressable key={m.id} accessibilityRole="button" accessibilityLabel={`개발용: ${m.name}`} aria-pressed={m.id === me?.id}
          onPress={() => void call('POST', `/api/local/login/${m.id}`).then(refresh, () => {})} style={[styles.item, m.id === me?.id && styles.on]}>
          <Text style={[styles.text, m.id === me?.id && { color: colors.ink, fontWeight: '700' }]}>{m.name}</Text>
        </Pressable>
      ))}
    </View>
  );
}

const styles = StyleSheet.create({
  bar: { flexDirection: 'row', alignItems: 'center', gap: 4, paddingHorizontal: 16, backgroundColor: colors.sand },
  item: { minHeight: 36, paddingHorizontal: 12, justifyContent: 'center' },
  on: { backgroundColor: colors.card },
  text: { color: colors.sub, fontSize: 13 },
});

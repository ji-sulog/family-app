import { useEffect, useState } from 'react';
import { Pressable, StyleSheet, View } from 'react-native';
import { call, type Member } from '../api';
import { useSession } from '../session';
import { colors } from '../theme';
import { Text } from './Text';

type Sample = Pick<Member, 'id' | 'name'>;

/** 예시 가족으로 바꿔가며 보는 줄. 개발할 때(DevSwitcher)와 데모(Demo)에서만 쓴다. path 아래의 members와 login을 부른다. */
export function MemberSwitcher({ label, path }: { label: string; path: string }) {
  const { me, refresh } = useSession();
  const [members, setMembers] = useState<Sample[]>([]);

  useEffect(() => {
    call<Sample[]>('GET', `${path}/members`).then(setMembers, () => setMembers([]));
  }, [path]);

  if (members.length === 0) return null;
  return (
    <View style={styles.bar}>
      <Text style={styles.text}>{label}</Text>
      {members.map((m) => (
        <Pressable key={m.id} accessibilityRole="button" accessibilityLabel={`${label}: ${m.name}`} aria-pressed={m.id === me?.id}
          onPress={() => void call('POST', `${path}/login/${m.id}`).then(refresh, () => {})} style={[styles.item, m.id === me?.id && styles.on]}>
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

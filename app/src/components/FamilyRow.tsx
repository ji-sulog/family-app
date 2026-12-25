import { useRouter } from 'expo-router';
import { Pressable, ScrollView, StyleSheet, View } from 'react-native';
import type { Member } from '../api';
import { colors } from '../theme';
import { Avatar } from './Avatar';
import { Text } from './Text';

/** 홈 맨 위의 가족. 누구의 도장을 기다리는지 여기서 바로 보인다. */
export function FamilyRow({ members, turns }: { members: Member[]; turns: Set<number> }) {
  const router = useRouter();
  return (
    <ScrollView horizontal showsHorizontalScrollIndicator={false} style={styles.scroll} contentContainerStyle={styles.row}>
      {members.map((m) => {
        const turn = turns.has(m.id);
        const state = turn ? '결정할 차례' : m.joined ? '' : '가입 전';
        return (
          <Pressable key={m.id} accessibilityRole="button" accessibilityLabel={[m.name, state].filter(Boolean).join(', ')}
            onPress={() => router.push(turn ? '/requests' : '/family')} style={({ pressed }) => [styles.person, pressed && { opacity: 0.6 }]}>
            <View style={[styles.ring, turn && { borderColor: colors.seal }]}>
              <Avatar id={m.id} name={m.name} joined={m.joined} size={54} />
            </View>
            {turn && <Text maxFontSizeMultiplier={1} style={styles.turn}>차례</Text>}
            <Text style={styles.name} numberOfLines={1}>{m.name}</Text>
          </Pressable>
        );
      })}
    </ScrollView>
  );
}

const styles = StyleSheet.create({
  // 화면 끝까지 밀리게 머리의 여백을 넘긴다
  scroll: { marginHorizontal: -20, flexGrow: 0 },
  row: { paddingHorizontal: 14, paddingBottom: 10, gap: 4 },
  person: { minWidth: 72, maxWidth: 160, alignItems: 'center', gap: 5 },
  ring: { borderWidth: 2.5, borderColor: 'transparent', borderRadius: 33, padding: 2 },
  turn: { position: 'absolute', top: 47, backgroundColor: colors.seal, color: '#FFFFFF', fontSize: 11, lineHeight: 16, fontWeight: '700', paddingHorizontal: 7, borderRadius: 8, overflow: 'hidden' },
  name: { color: colors.ink, fontSize: 13, lineHeight: 18 },
});

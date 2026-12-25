import { StyleSheet, View } from 'react-native';
import { colors } from '../theme';
import { Text } from './Text';

export function Avatar({ id, name, joined, size = 48 }: { id: number; name: string; joined: boolean; size?: number }) {
  return (
    <View style={[styles.circle, { width: size, height: size, borderRadius: size / 2 },
      joined ? { backgroundColor: colors.people[id % colors.people.length] } : styles.empty]}>
      <Text maxFontSizeMultiplier={1.2} style={[styles.initial, { fontSize: size * 0.4 }, !joined && { color: colors.sub }]}>{Array.from(name)[0]}</Text>
    </View>
  );
}

const styles = StyleSheet.create({
  circle: { alignItems: 'center', justifyContent: 'center' },
  empty: { borderWidth: 1.5, borderStyle: 'dashed', borderColor: colors.sub },
  initial: { color: colors.ink, fontWeight: '700' },
});

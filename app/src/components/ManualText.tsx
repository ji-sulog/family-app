import { StyleSheet, View } from 'react-native';
import { colors } from '../theme';
import { Text } from './Text';

/** 설명서 한 항목을 적힌 그대로 보여준다. 설명서에서 쓰는 모양(문단, 목록, 굵은 글씨, 표)만 안다. */
export function ManualText({ children }: { children: string }) {
  const lines = children.split('\n').filter((line) => line.trim() && !/^\|[\s|-]+$/.test(line));
  return (
    <View style={{ gap: 8 }}>
      {lines.map((line, i) => {
        if (line.startsWith('|')) {
          return (
            <View key={i} style={styles.row}>
              {line.split('|').slice(1, -1).map((cell, k) => <Words key={k} cell>{cell.trim()}</Words>)}
            </View>
          );
        }
        const [, mark, rest] = /^(-|\d+\.) (.*)$/.exec(line) ?? [];
        return mark
          ? <View key={i} style={styles.item}><Text style={styles.words}>{mark === '-' ? '•' : mark}</Text><Words>{rest}</Words></View>
          : <Words key={i}>{line}</Words>;
      })}
    </View>
  );
}

const Words = ({ cell, children }: { cell?: boolean; children: string }) => (
  <Text selectable style={[styles.words, { flexShrink: 1 }, cell && styles.cell]}>
    {children.split('**').map((part, i) => (i % 2 ? <Text key={i} style={styles.bold}>{part}</Text> : part))}
  </Text>
);

const styles = StyleSheet.create({
  words: { color: colors.ink, fontSize: 16, lineHeight: 24 },
  bold: { color: colors.ink, fontSize: 16, fontWeight: '700' },
  item: { flexDirection: 'row', gap: 8 },
  row: { flexDirection: 'row', gap: 8, paddingBottom: 8, borderBottomWidth: 1, borderColor: colors.line },
  cell: { flex: 1, fontSize: 14, lineHeight: 20 },
});

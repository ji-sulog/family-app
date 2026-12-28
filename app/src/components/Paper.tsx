import { StyleSheet, TextInput, View } from 'react-native';
import { colors } from '../theme';
import { Text } from './Text';
import { Sub } from './ui';

/** 편지와 메모를 적는 종이. 서버도 2,000자까지만 받는다. */
export const PAPER_MAX = 2000;
export const PAPER_FULL = `${PAPER_MAX.toLocaleString('ko-KR')}자를 다 썼어요. 더 적은 글은 들어가지 않아요.`;

export function PaperInput({ label, value, onChangeText, placeholder, editable }: {
  label: string;
  value: string;
  onChangeText: (text: string) => void;
  placeholder: string;
  editable: boolean;
}) {
  return (
    <View style={{ gap: 8 }}>
      <TextInput accessibilityLabel={label} value={value} onChangeText={onChangeText} maxLength={PAPER_MAX} multiline editable={editable}
        placeholder={placeholder} placeholderTextColor="#766B5A" style={styles.input} />
      <Sub>{value.length.toLocaleString('ko-KR')} / {PAPER_MAX.toLocaleString('ko-KR')}자</Sub>
    </View>
  );
}

export function Paper({ children }: { children: string }) {
  return <View style={styles.paper}><Text selectable style={styles.body}>{children}</Text></View>;
}

const styles = StyleSheet.create({
  // 웹의 입력칸은 저절로 늘어나지 않아서, 지원하는 브라우저에서는 글 길이에 맞춘다
  input: { minHeight: 240, padding: 22, borderWidth: 1.5, borderColor: colors.field, borderRadius: 12, fontSize: 17, lineHeight: 30, fontFamily: 'Seed', color: colors.ink, backgroundColor: colors.card, textAlignVertical: 'top', outlineStyle: 'none' as never, ...{ fieldSizing: 'content' } },
  paper: { minHeight: 240, padding: 22, backgroundColor: colors.card, borderRadius: 12, borderWidth: 1, borderColor: colors.line },
  body: { color: colors.ink, fontSize: 17, lineHeight: 30 },
});

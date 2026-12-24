import type { ReactNode } from 'react';
import { ActivityIndicator, Pressable, StyleSheet, Text, TextInput, type TextInputProps, View } from 'react-native';

export const colors = {
  yellow: '#FFC933',
  yellowSoft: '#FFF3CC',
  background: '#FFFBEF',
  card: '#FFFFFF',
  line: '#EADFBF',
  text: '#2B2410',
  sub: '#6F6446',
  approved: '#1F6B3A',
  rejected: '#A93226',
};

export function Button({ label, onPress, kind = 'primary', disabled, busy }: {
  label: string;
  onPress: () => void;
  kind?: 'primary' | 'plain';
  disabled?: boolean;
  busy?: boolean;
}) {
  const off = disabled || busy;
  return (
    <Pressable
      accessibilityRole="button"
      accessibilityLabel={label}
      aria-disabled={!!off}
      aria-busy={!!busy}
      disabled={off}
      onPress={onPress}
      style={({ pressed }) => [
        styles.button,
        kind === 'primary' ? styles.primary : styles.plain,
        (off || pressed) && { opacity: 0.5 },
      ]}
    >
      {busy ? <ActivityIndicator color={colors.text} /> : <Text style={styles.buttonText}>{label}</Text>}
    </Pressable>
  );
}

export function Chip({ label, selected, onPress, role = 'radio' }: {
  label: string;
  selected: boolean;
  onPress: () => void;
  role?: 'radio' | 'checkbox' | 'tab';
}) {
  return (
    <Pressable
      accessibilityRole={role}
      accessibilityLabel={label}
      aria-selected={role === 'tab' ? selected : undefined}
      aria-checked={role === 'tab' ? undefined : selected}
      onPress={onPress}
      style={[styles.chip, selected && styles.chipOn]}
    >
      <Text style={[styles.chipText, selected && { fontWeight: '700' }]}>{label}</Text>
    </Pressable>
  );
}

export function Field({ label, ...input }: { label: string } & TextInputProps) {
  return (
    <View style={{ gap: 6 }}>
      <Text style={styles.label}>{label}</Text>
      <TextInput
        accessibilityLabel={label}
        placeholderTextColor={colors.sub}
        {...input}
        style={[styles.input, input.multiline && { minHeight: 88, textAlignVertical: 'top' }]}
      />
    </View>
  );
}

export const Card = ({ children }: { children: ReactNode }) => <View style={styles.card}>{children}</View>;

export const Row = ({ children }: { children: ReactNode }) => <View style={styles.row}>{children}</View>;

export const Title = ({ children }: { children: ReactNode }) => (
  <Text accessibilityRole="header" style={styles.title}>{children}</Text>
);

export const Label = ({ children }: { children: ReactNode }) => <Text style={styles.label}>{children}</Text>;

export const Sub = ({ children }: { children: ReactNode }) => <Text style={styles.sub}>{children}</Text>;

export const ErrorText = ({ children }: { children?: string }) =>
  children ? <Text accessibilityRole="alert" style={styles.error}>{children}</Text> : null;

const styles = StyleSheet.create({
  button: { flexGrow: 1, minHeight: 48, borderRadius: 12, paddingHorizontal: 16, alignItems: 'center', justifyContent: 'center' },
  primary: { backgroundColor: colors.yellow },
  plain: { backgroundColor: colors.card, borderWidth: 1, borderColor: colors.line },
  buttonText: { color: colors.text, fontSize: 16, fontWeight: '700' },
  chip: { minHeight: 44, justifyContent: 'center', paddingHorizontal: 14, borderRadius: 22, borderWidth: 1, borderColor: colors.line, backgroundColor: colors.card },
  chipOn: { backgroundColor: colors.yellow, borderColor: colors.yellow },
  chipText: { color: colors.text, fontSize: 15 },
  label: { color: colors.text, fontSize: 15, fontWeight: '600' },
  input: { minHeight: 48, borderWidth: 1, borderColor: colors.line, borderRadius: 12, paddingHorizontal: 14, paddingVertical: 12, fontSize: 16, color: colors.text, backgroundColor: colors.card },
  card: { backgroundColor: colors.card, borderRadius: 16, borderWidth: 1, borderColor: colors.line, padding: 16, gap: 10 },
  row: { flexDirection: 'row', flexWrap: 'wrap', gap: 8, alignItems: 'center' },
  title: { color: colors.text, fontSize: 22, fontWeight: '800' },
  sub: { color: colors.sub, fontSize: 14, lineHeight: 20 },
  error: { color: colors.rejected, fontSize: 14, fontWeight: '600' },
});

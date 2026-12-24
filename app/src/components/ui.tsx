import Ionicons from '@expo/vector-icons/Ionicons';
import { useRouter } from 'expo-router';
import { type ComponentProps, type ReactNode, useState } from 'react';
import {
  ActivityIndicator, KeyboardAvoidingView, Platform, Pressable, RefreshControl, ScrollView, StyleSheet, Text, TextInput,
  type TextInputProps, View,
} from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { colors } from '../theme';

export type IconName = ComponentProps<typeof Ionicons>['name'];

/** 모든 화면의 틀. 노란 머리에 제목이 있고, 아래로 내용이 스크롤된다. */
export function Screen({ title, sub, back, header, footer, onRefresh, children }: {
  title: string;
  sub?: string;
  /** 뒤로 갈 곳이 없을 때(주소로 바로 열었을 때) 갈 화면 */
  back?: string;
  header?: ReactNode;
  /** 스크롤과 상관없이 바닥에 붙는 버튼 */
  footer?: ReactNode;
  onRefresh?: () => Promise<void>;
  children: ReactNode;
}) {
  const router = useRouter();
  const insets = useSafeAreaInsets();
  const [refreshing, setRefreshing] = useState(false);
  const refresh = async () => {
    setRefreshing(true);
    await onRefresh?.();
    setRefreshing(false);
  };

  return (
    <KeyboardAvoidingView style={styles.screen} behavior={Platform.OS === 'ios' ? 'padding' : undefined}>
      <ScrollView
        keyboardShouldPersistTaps="handled"
        contentContainerStyle={{ flexGrow: 1 }}
        refreshControl={onRefresh && <RefreshControl refreshing={refreshing} onRefresh={refresh} />}
      >
        <View style={[styles.header, back !== undefined && { paddingTop: 4 }]}>
          {back !== undefined && (
            <IconButton icon="chevron-back" label="뒤로" style={{ marginLeft: -12 }}
              onPress={() => (router.canGoBack() ? router.back() : router.replace(back as never))} />
          )}
          <View style={styles.headerRow}>
            <Text accessibilityRole="header" aria-level={1} style={styles.title}>{title}</Text>
            {/* 웹에는 당겨서 새로고침이 없다 */}
            {onRefresh && Platform.OS === 'web' && (
              <IconButton icon="refresh" label="새로고침" onPress={refresh} disabled={refreshing} />
            )}
          </View>
          {sub && <Text style={styles.headerSub}>{sub}</Text>}
          {header}
        </View>
        <View style={styles.content}>{children}</View>
      </ScrollView>
      {footer && <View style={[styles.footer, { paddingBottom: insets.bottom + 12 }]}>{footer}</View>}
    </KeyboardAvoidingView>
  );
}

export function IconButton({ icon, label, onPress, disabled, style }: {
  icon: IconName;
  label: string;
  onPress: () => void;
  disabled?: boolean;
  style?: object;
}) {
  return (
    <Pressable accessibilityRole="button" accessibilityLabel={label} disabled={disabled} onPress={onPress}
      style={({ pressed }) => [styles.iconButton, style, (pressed || disabled) && { opacity: 0.4 }]}>
      <Ionicons name={icon} size={24} color={colors.ink} />
    </Pressable>
  );
}

export function Button({ label, onPress, kind = 'primary', icon, disabled, busy, grow = true }: {
  label: string;
  onPress: () => void;
  kind?: 'primary' | 'plain' | 'ink' | 'seal';
  icon?: IconName;
  disabled?: boolean;
  busy?: boolean;
  grow?: boolean;
}) {
  const off = disabled || busy;
  const color = kind === 'ink' || kind === 'seal' ? '#FFFFFF' : colors.ink;
  return (
    <Pressable
      accessibilityRole="button"
      accessibilityLabel={label}
      aria-disabled={!!off}
      aria-busy={!!busy}
      disabled={off}
      onPress={onPress}
      style={({ pressed }) => [
        styles.button, styles[kind], grow && { flexGrow: 1 }, pressed && { transform: [{ scale: 0.98 }] }, off && { opacity: 0.4 },
      ]}
    >
      {busy ? <ActivityIndicator color={color} /> : (
        <>
          {icon && <Ionicons name={icon} size={20} color={color} />}
          <Text style={[styles.buttonText, { color }]}>{label}</Text>
        </>
      )}
    </Pressable>
  );
}

export function Chip({ label, selected, onPress, role = 'radio' }: {
  label: string;
  selected?: boolean;
  onPress: () => void;
  role?: 'radio' | 'checkbox' | 'tab' | 'button';
}) {
  return (
    <Pressable
      accessibilityRole={role}
      accessibilityLabel={label}
      aria-selected={role === 'tab' ? !!selected : undefined}
      aria-checked={role === 'radio' || role === 'checkbox' ? !!selected : undefined}
      onPress={onPress}
      style={({ pressed }) => [styles.chip, selected && styles.chipOn, pressed && { opacity: 0.6 }]}
    >
      {role === 'checkbox' && selected && <Ionicons name="checkmark" size={18} color="#FFFFFF" />}
      <Text style={[styles.chipText, selected && { color: '#FFFFFF', fontWeight: '700' }]}>{label}</Text>
    </Pressable>
  );
}

export function Field({ label, hint, big, ...input }: { label: string; hint?: string; big?: boolean } & TextInputProps) {
  const [focused, setFocused] = useState(false);
  return (
    <View style={{ gap: 8 }}>
      <Label>{label}</Label>
      <TextInput
        accessibilityLabel={label}
        placeholderTextColor="#8A8271"
        {...input}
        onFocus={() => setFocused(true)}
        onBlur={() => setFocused(false)}
        style={[
          styles.input, big && styles.inputBig, focused && { borderColor: colors.ink },
          input.multiline && { minHeight: 96, textAlignVertical: 'top' },
        ]}
      />
      {hint && <Sub>{hint}</Sub>}
    </View>
  );
}

export function Card({ children, tone }: { children: ReactNode; tone?: 'yellow' }) {
  return <View style={[styles.card, tone === 'yellow' && { backgroundColor: colors.yellowSoft }]}>{children}</View>;
}

export function Section({ title, action, children }: { title: string; action?: ReactNode; children: ReactNode }) {
  return (
    <View style={{ gap: 10 }}>
      <View style={styles.sectionHead}>
        <Text accessibilityRole="header" aria-level={2} style={styles.sectionTitle}>{title}</Text>
        {action}
      </View>
      {children}
    </View>
  );
}

export function TextLink({ label, onPress }: { label: string; onPress: () => void }) {
  return (
    <Pressable accessibilityRole="button" accessibilityLabel={label} onPress={onPress} hitSlop={10}
      style={({ pressed }) => [styles.link, pressed && { opacity: 0.5 }]}>
      <Text style={styles.linkText}>{label}</Text>
      <Ionicons name="chevron-forward" size={16} color={colors.sub} />
    </Pressable>
  );
}

export function Empty({ icon, title, children }: { icon: IconName; title: string; children?: ReactNode }) {
  return (
    <View style={styles.empty}>
      <Ionicons name={icon} size={36} color={colors.yellowDeep} />
      <Text style={styles.emptyTitle}>{title}</Text>
      {typeof children === 'string' ? <Text style={[styles.sub, { textAlign: 'center' }]}>{children}</Text> : children}
    </View>
  );
}

/** 처음 불러오는 중이거나 실패했을 때. 이미 보여줄 것이 있으면 오류만 위에 붙인다. */
export function LoadState({ loaded, error, onRetry }: { loaded: boolean; error?: string; onRetry: () => void }) {
  if (error) {
    return (
      <Card>
        <ErrorText>{error}</ErrorText>
        <Button kind="plain" label="다시 시도" onPress={onRetry} />
      </Card>
    );
  }
  return loaded ? null : <ActivityIndicator accessibilityLabel="불러오는 중" color={colors.ink} style={{ paddingVertical: 32 }} />;
}

export const Row = ({ children }: { children: ReactNode }) => <View style={styles.row}>{children}</View>;

export const Label = ({ children }: { children: ReactNode }) => <Text style={styles.label}>{children}</Text>;

export const Sub = ({ children }: { children: ReactNode }) => <Text style={styles.sub}>{children}</Text>;

export const ErrorText = ({ children }: { children?: string }) =>
  children ? <Text accessibilityRole="alert" style={styles.error}>{children}</Text> : null;

const styles = StyleSheet.create({
  screen: { flex: 1, backgroundColor: colors.background },
  header: { backgroundColor: colors.yellow, paddingHorizontal: 20, paddingTop: 20, paddingBottom: 22, borderBottomLeftRadius: 24, borderBottomRightRadius: 24, gap: 4 },
  headerRow: { flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between', gap: 8, minHeight: 44 },
  title: { flexShrink: 1, color: colors.ink, fontSize: 27, lineHeight: 35, fontWeight: '800', letterSpacing: -0.6 },
  headerSub: { color: '#4B3F1B', fontSize: 15, lineHeight: 22 },
  content: { padding: 16, paddingTop: 20, paddingBottom: 32, gap: 24 },
  footer: { flexDirection: 'row', gap: 10, paddingHorizontal: 16, paddingTop: 12, backgroundColor: colors.card, borderTopWidth: 1, borderColor: colors.line },
  iconButton: { width: 44, height: 44, alignItems: 'center', justifyContent: 'center' },
  button: { minHeight: 52, borderRadius: 14, paddingHorizontal: 18, flexDirection: 'row', gap: 8, alignItems: 'center', justifyContent: 'center' },
  primary: { backgroundColor: colors.yellow },
  plain: { backgroundColor: colors.card, borderWidth: 1.5, borderColor: colors.line },
  ink: { backgroundColor: colors.ink },
  seal: { backgroundColor: colors.seal },
  buttonText: { fontSize: 16, fontWeight: '700' },
  chip: { minHeight: 44, flexDirection: 'row', gap: 4, alignItems: 'center', paddingHorizontal: 15, borderRadius: 22, borderWidth: 1.5, borderColor: colors.line, backgroundColor: colors.card },
  chipOn: { backgroundColor: colors.ink, borderColor: colors.ink },
  chipText: { color: colors.ink, fontSize: 15 },
  label: { color: colors.ink, fontSize: 15, fontWeight: '700' },
  input: { minHeight: 52, borderWidth: 1.5, borderColor: colors.line, borderRadius: 14, paddingHorizontal: 14, paddingVertical: 13, fontSize: 16, color: colors.ink, backgroundColor: colors.card, outlineStyle: 'none' as never },
  inputBig: { fontSize: 30, fontWeight: '800', minHeight: 68, letterSpacing: -0.5 },
  card: { backgroundColor: colors.card, borderRadius: 18, padding: 18, gap: 12 },
  sectionHead: { flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between', gap: 8 },
  sectionTitle: { color: colors.ink, fontSize: 18, fontWeight: '800', letterSpacing: -0.3 },
  link: { flexDirection: 'row', alignItems: 'center', gap: 2, minHeight: 28 },
  linkText: { color: colors.sub, fontSize: 14, fontWeight: '600' },
  empty: { alignItems: 'center', gap: 8, paddingVertical: 28, paddingHorizontal: 20, backgroundColor: colors.card, borderRadius: 18 },
  emptyTitle: { color: colors.ink, fontSize: 17, fontWeight: '700', textAlign: 'center' },
  row: { flexDirection: 'row', flexWrap: 'wrap', gap: 8, alignItems: 'center' },
  sub: { color: colors.sub, fontSize: 14, lineHeight: 21 },
  error: { color: colors.error, fontSize: 15, lineHeight: 21, fontWeight: '600' },
});

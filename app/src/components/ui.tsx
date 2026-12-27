import Ionicons from '@expo/vector-icons/Ionicons';
import { useRouter } from 'expo-router';
import { type ComponentProps, createContext, type ReactNode, useContext, useId, useState } from 'react';
import {
  ActivityIndicator, KeyboardAvoidingView, Platform, Pressable, RefreshControl, ScrollView, StyleSheet, TextInput, type TextInputProps, View,
} from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { colors } from '../theme';
import { Dojangi, type Mood } from './Dojangi';
import { Text } from './Text';

export type IconName = ComponentProps<typeof Ionicons>['name'];

/** 화면 바닥에 떠 있는 버튼의 높이. 마지막 내용이 버튼에 가리지 않게 그만큼 비워둔다. */
export const FloatingSpace = createContext(0);

/** 모든 화면의 틀. 큰 제목이 있고, 아래로 내용이 스크롤된다. */
export function Screen({ title, sub, back, top, mood, header, footer, note, error, onRefresh, children }: {
  title: string;
  sub?: string;
  /** 뒤로 갈 곳이 없을 때(주소로 바로 열었을 때) 갈 화면 */
  back?: string;
  /** 제목보다 위에 놓을 것 */
  top?: ReactNode;
  /** 제목 옆의 도장이 */
  mood?: Mood;
  header?: ReactNode;
  /** 스크롤과 상관없이 바닥에 붙는 버튼 */
  footer?: ReactNode;
  /** 바닥 버튼 위에 보여줄 말. 화면이 길어도 늘 보이게 스크롤 밖에 둔다. 오류가 있으면 오류만 보여준다. */
  note?: string;
  error?: string;
  onRefresh?: () => Promise<void>;
  children: ReactNode;
}) {
  const router = useRouter();
  const insets = useSafeAreaInsets();
  const floating = useContext(FloatingSpace);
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
          {top}
          <View style={styles.headerRow}>
            <Text accessibilityRole="header" aria-level={1} style={styles.title}>{title}</Text>
            {/* 웹에는 당겨서 새로고침이 없다 */}
            {onRefresh && Platform.OS === 'web' && (
              <IconButton icon="refresh" label="새로고침" onPress={refresh} disabled={refreshing} />
            )}
            {mood && <Dojangi mood={mood} />}
          </View>
          {sub && <Text style={styles.headerSub}>{sub}</Text>}
          {header}
        </View>
        <View style={[styles.content, { paddingBottom: 32 + floating }]}>{children}</View>
      </ScrollView>
      {footer && (
        <View style={[styles.footer, { paddingBottom: insets.bottom + 12 }]}>
          {error ? <ErrorText>{error}</ErrorText> : note && <Sub>{note}</Sub>}
          <View style={styles.footerButtons}>{footer}</View>
        </View>
      )}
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
  kind?: 'primary' | 'plain' | 'ink';
  icon?: IconName;
  disabled?: boolean;
  busy?: boolean;
  grow?: boolean;
}) {
  const off = disabled || busy;
  const color = kind === 'ink' ? '#FFFFFF' : colors.ink;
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

/** 웹에서 스페이스 키는 버튼 역할에만 듣는다. 라디오와 체크박스도 브라우저의 것처럼 스페이스로 고를 수 있게 한다. */
const spaceKey = (role: string, onPress: () => void) => (Platform.OS !== 'web' || role === 'button' ? {} : {
  onKeyDown: (event: unknown) => {
    const e = event as KeyboardEvent;
    if (e.key !== ' ') return;
    e.preventDefault();
    onPress();
  },
});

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
      {...spaceKey(role, onPress)}
      style={({ pressed }) => [styles.chip, selected && styles.chipOn, pressed && { opacity: 0.6 }]}
    >
      {role === 'checkbox' && selected && <Ionicons name="checkmark" size={18} color="#FFFFFF" />}
      <Text style={[styles.chipText, selected && { color: '#FFFFFF', fontWeight: '700' }]}>{label}</Text>
    </Pressable>
  );
}

export function Field({ label, hint, big, ...input }: { label: string; hint?: string; big?: boolean } & TextInputProps) {
  const [focused, setFocused] = useState(false);
  const hintId = useId();
  return (
    <View style={{ gap: 8 }}>
      <Label>{label}</Label>
      <TextInput
        accessibilityLabel={label}
        {...(!hint ? {} : Platform.OS === 'web' ? { 'aria-describedby': hintId } : { accessibilityHint: hint })}
        placeholderTextColor="#766B5A"
        {...input}
        onFocus={() => setFocused(true)}
        onBlur={() => setFocused(false)}
        style={[
          styles.input, big && styles.inputBig, focused && { borderColor: colors.ink },
          input.multiline && { minHeight: 96, textAlignVertical: 'top' },
        ]}
      />
      {hint && <Sub id={hintId}>{hint}</Sub>}
      {input.multiline && !!input.maxLength && (input.value?.length ?? 0) >= input.maxLength && (
        <ErrorText>{`${input.maxLength.toLocaleString('ko-KR')}자를 다 썼어요. 더 적은 글은 들어가지 않아요.`}</ErrorText>
      )}
    </View>
  );
}

export function Card({ children, tone }: { children: ReactNode; tone?: 'soft' }) {
  return <View style={[styles.card, tone === 'soft' && { backgroundColor: colors.sand, borderColor: colors.sand }]}>{children}</View>;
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
    <Pressable accessibilityRole="button" accessibilityLabel={label} onPress={onPress}
      style={({ pressed }) => [styles.link, pressed && { opacity: 0.5 }]}>
      <Text style={styles.linkText}>{label}</Text>
      <Ionicons name="chevron-forward" size={16} color={colors.sub} />
    </Pressable>
  );
}

export function Empty({ title, children }: { title: string; children?: ReactNode }) {
  return (
    <View style={styles.empty}>
      <Dojangi mood="rest" size={112} />
      <Text style={styles.emptyTitle}>{title}</Text>
      {typeof children === 'string' ? <Text style={[styles.sub, { textAlign: 'center' }]}>{children}</Text> : children}
    </View>
  );
}

/** 도장이가 한마디 하는 카드 */
export function Notice({ mood, title, text, children }: { mood: Mood; title: string; text?: string; children?: ReactNode }) {
  return (
    <Card tone="soft">
      <View style={styles.notice}>
        <Dojangi mood={mood} size={76} />
        <View style={{ flex: 1, gap: 2 }}>
          <Text style={styles.noticeTitle}>{title}</Text>
          {text && <Sub>{text}</Sub>}
        </View>
      </View>
      {children}
    </Card>
  );
}

/** 처음 불러오는 중이거나 실패했을 때. 이미 보여줄 것이 있으면 오류만 위에 붙인다. */
export function LoadState({ loaded, error, onRetry }: { loaded: boolean; error?: string; onRetry: () => void }) {
  if (error) {
    return (
      <Card>
        <View style={styles.notice}>
          <Dojangi mood="oops" size={76} />
          <View style={{ flex: 1 }}><ErrorText>{error}</ErrorText></View>
        </View>
        <Button kind="plain" label="다시 시도" onPress={onRetry} />
      </Card>
    );
  }
  return loaded ? null : <ActivityIndicator accessibilityLabel="불러오는 중" color={colors.ink} style={{ paddingVertical: 32 }} />;
}

export const Row = ({ children }: { children: ReactNode }) => <View style={styles.row}>{children}</View>;

export const Label = ({ children }: { children: ReactNode }) => <Text style={styles.label}>{children}</Text>;

export const Sub = ({ children, id }: { children: ReactNode; id?: string }) => <Text id={id} style={styles.sub}>{children}</Text>;

export const ErrorText = ({ children }: { children?: string }) =>
  children ? <Text accessibilityRole="alert" style={styles.error}>{children}</Text> : null;

const styles = StyleSheet.create({
  screen: { flex: 1, backgroundColor: colors.background },
  header: { paddingHorizontal: 20, paddingTop: 16, gap: 4 },
  headerRow: { flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between', gap: 8, minHeight: 44 },
  title: { flexShrink: 1, minWidth: 0, color: colors.ink, fontSize: 26, lineHeight: 35, fontWeight: '700', letterSpacing: -0.4 },
  headerSub: { color: colors.sub, fontSize: 15, lineHeight: 22 },
  content: { padding: 20, gap: 24 },
  footerButtons: { flexDirection: 'row', gap: 10 },
  footer: { gap: 10, paddingHorizontal: 20, paddingTop: 12, backgroundColor: colors.card, borderTopWidth: 1, borderColor: colors.line },
  iconButton: { width: 44, height: 44, alignItems: 'center', justifyContent: 'center' },
  button: { minHeight: 54, borderRadius: 27, flexShrink: 1, paddingHorizontal: 20, paddingVertical: 8, flexDirection: 'row', gap: 8, alignItems: 'center', justifyContent: 'center' },
  primary: { backgroundColor: colors.yellow },
  plain: { backgroundColor: colors.card, borderWidth: 1.5, borderColor: colors.line },
  ink: { backgroundColor: colors.ink },
  buttonText: { flexShrink: 1, minWidth: 0, textAlign: 'center', top: 1, fontSize: 16, fontWeight: '700' },
  chip: { maxWidth: '100%', minHeight: 44, paddingVertical: 6, flexDirection: 'row', gap: 4, alignItems: 'center', paddingHorizontal: 15, borderRadius: 22, borderWidth: 1.5, borderColor: colors.line, backgroundColor: colors.card },
  chipOn: { backgroundColor: colors.ink, borderColor: colors.ink },
  chipText: { flexShrink: 1, top: 1, color: colors.ink, fontSize: 15 },
  label: { color: colors.ink, fontSize: 15, fontWeight: '700' },
  input: { minHeight: 52, borderWidth: 1.5, borderColor: colors.field, borderRadius: 18, paddingHorizontal: 16, paddingVertical: 13, fontSize: 16, fontFamily: 'Seed', color: colors.ink, backgroundColor: colors.card, outlineStyle: 'none' as never },
  inputBig: { fontSize: 30, fontFamily: 'SeedBold', minHeight: 68, letterSpacing: -0.5 },
  card: { backgroundColor: colors.card, borderRadius: 24, borderWidth: 1, borderColor: colors.line, padding: 18, gap: 12 },
  sectionHead: { flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between', gap: 8 },
  sectionTitle: { color: colors.ink, fontSize: 18, fontWeight: '800', letterSpacing: -0.3 },
  // 누르는 자리는 44로 넓히고, 늘어난 만큼 여백을 줄여 모양은 그대로 둔다. 웹에서는 hitSlop이 듣지 않는다.
  link: { flexDirection: 'row', alignItems: 'center', gap: 2, minHeight: 44, marginVertical: -8 },
  linkText: { flexShrink: 1, color: colors.sub, fontSize: 14, fontWeight: '600' },
  empty: { alignItems: 'center', gap: 8, paddingVertical: 24, paddingHorizontal: 20 },
  emptyTitle: { color: colors.ink, fontSize: 17, fontWeight: '700', textAlign: 'center' },
  notice: { flexDirection: 'row', alignItems: 'center', gap: 12 },
  noticeTitle: { color: colors.ink, fontSize: 17, lineHeight: 25, fontWeight: '700' },
  row: { flexDirection: 'row', flexWrap: 'wrap', gap: 8, alignItems: 'center' },
  sub: { color: colors.sub, fontSize: 14, lineHeight: 21 },
  error: { color: colors.error, fontSize: 15, lineHeight: 21, fontWeight: '600' },
});

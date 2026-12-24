import { createContext, type ReactNode, useCallback, useContext, useRef, useState } from 'react';
import { StyleSheet, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { colors } from '../theme';
import { Dojangi, type Mood } from './Dojangi';
import { Text } from './Text';

const ToastContext = createContext<(message: string, mood?: Mood) => void>(() => {});

export const useToast = () => useContext(ToastContext);

/** 끝난 일을 잠깐 알려준다. 읽어야 하는 오류는 토스트가 아니라 화면에 남긴다. */
export function ToastProvider({ children }: { children: ReactNode }) {
  const [toast, setToast] = useState<{ message: string; mood?: Mood }>();
  const timer = useRef<ReturnType<typeof setTimeout>>(undefined);
  const { bottom } = useSafeAreaInsets();

  const show = useCallback((message: string, mood?: Mood) => {
    clearTimeout(timer.current);
    setToast({ message, mood });
    timer.current = setTimeout(() => setToast(undefined), 3000);
  }, []);

  return (
    <ToastContext.Provider value={show}>
      {children}
      <View style={[styles.area, { bottom: bottom + 84, pointerEvents: 'none' }]} accessibilityLiveRegion="polite">
        {toast && (
          <View style={styles.toast}>
            {toast.mood && <Dojangi mood={toast.mood} size={44} />}
            <Text style={styles.message}>{toast.message}</Text>
          </View>
        )}
      </View>
    </ToastContext.Provider>
  );
}

const styles = StyleSheet.create({
  area: { position: 'absolute', left: 20, right: 20, alignItems: 'center' },
  toast: { flexDirection: 'row', alignItems: 'center', gap: 8, minHeight: 52, paddingHorizontal: 20, paddingVertical: 6, borderRadius: 28, backgroundColor: colors.card, borderWidth: 1, borderColor: colors.line, boxShadow: '0 4px 16px rgba(43, 38, 32, 0.18)' },
  message: { flexShrink: 1, color: colors.ink, fontSize: 15, lineHeight: 21, fontWeight: '600' },
});

import { createContext, type ReactNode, useCallback, useContext, useRef, useState } from 'react';
import { StyleSheet, Text, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { colors } from '../theme';

const ToastContext = createContext<(message: string) => void>(() => {});

export const useToast = () => useContext(ToastContext);

/** 끝난 일을 잠깐 알려준다. 읽어야 하는 오류는 토스트가 아니라 화면에 남긴다. */
export function ToastProvider({ children }: { children: ReactNode }) {
  const [message, setMessage] = useState<string>();
  const timer = useRef<ReturnType<typeof setTimeout>>(undefined);
  const { bottom } = useSafeAreaInsets();

  const show = useCallback((next: string) => {
    clearTimeout(timer.current);
    setMessage(next);
    timer.current = setTimeout(() => setMessage(undefined), 3000);
  }, []);

  return (
    <ToastContext.Provider value={show}>
      {children}
      <View style={[styles.area, { bottom: bottom + 84, pointerEvents: 'none' }]} accessibilityLiveRegion="polite">
        {message && <Text style={styles.toast}>{message}</Text>}
      </View>
    </ToastContext.Provider>
  );
}

const styles = StyleSheet.create({
  area: { position: 'absolute', left: 20, right: 20, alignItems: 'center' },
  toast: { backgroundColor: colors.ink, color: '#FFFFFF', fontSize: 15, fontWeight: '600', paddingHorizontal: 18, paddingVertical: 12, borderRadius: 24, overflow: 'hidden', textAlign: 'center' },
});

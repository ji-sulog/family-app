import { useFonts } from 'expo-font';
import { type ErrorBoundaryProps, Stack, usePathname } from 'expo-router';
import { useEffect, useRef } from 'react';
import { StatusBar } from 'expo-status-bar';
import { ActivityIndicator, StyleSheet, useWindowDimensions, View } from 'react-native';
import { SafeAreaProvider, SafeAreaView } from 'react-native-safe-area-context';
import { Dojangi } from '../components/Dojangi';
import { Lock } from '../components/Lock';
import { ToastProvider, useToast } from '../components/Toast';
import { Button, ErrorText, LoadState } from '../components/ui';
import { demo } from '../demo';
import { fonts } from '../fonts';
import { SessionProvider, useSession } from '../session';
import { colors, PHONE } from '../theme';

// import로 가져오면 배포판에도 들어간다. 이렇게 하면 배포용으로 묶을 때 파일째 빠진다.
const DevSwitcher = __DEV__
  ? (require('../components/DevSwitcher') as typeof import('../components/DevSwitcher')).DevSwitcher
  : null;

export default function RootLayout() {
  // 글꼴을 못 받아도 기본 글꼴로 앱은 열린다
  const [loaded, fontError] = useFonts(fonts);
  const wide = useWindowDimensions().width > PHONE;
  if (!loaded && !fontError) return null;
  return (
    <SafeAreaProvider>
      <StatusBar style="dark" />
      <SafeAreaView edges={['top', 'left', 'right']} style={[styles.page, wide && { backgroundColor: colors.sand }]}>
        <View style={styles.phone}>
          <SessionProvider>
            <ToastProvider>
              {DevSwitcher && <DevSwitcher />}
              {demo && <demo.DemoSwitcher />}
              <Screens />
            </ToastProvider>
          </SessionProvider>
        </View>
      </SafeAreaView>
    </SafeAreaProvider>
  );
}

/** 화면을 그리다 오류가 나면 빈 화면 대신 보여준다. */
export function ErrorBoundary({ retry }: ErrorBoundaryProps) {
  return (
    <View style={styles.broken}>
      <Dojangi mood="oops" size={112} />
      <ErrorText>문제가 생겨서 화면을 보여줄 수 없어요.</ErrorText>
      <Button label="다시 시도" grow={false} onPress={retry} />
    </View>
  );
}

/** 로그인했는지에 따라 갈 수 있는 화면이 나뉜다. 진짜 권한 확인은 서버가 한다. */
function Screens() {
  const { status, me, error, refresh } = useSession();
  const toast = useToast();
  // 초대 링크와 운영 화면은 가족의 로그인과 상관없으므로 다른 가족이 잠가둔 기기에서도 볼 수 있다
  const path = usePathname();
  const locked = status === 'locked' && path !== '/join' && !/^\/admin(\/|$)/.test(path);

  // 다른 탭에서 사람을 바꾸면 이 화면도 말없이 바뀌므로 알려준다
  const last = useRef(me);
  useEffect(() => {
    if (me && last.current && last.current.id !== me.id) toast(`지금부터 ${me.name}의 화면이에요`, 'hello');
    last.current = me;
  }, [me, toast]);

  if (status === 'loading') {
    return <ActivityIndicator accessibilityLabel="불러오는 중" color={colors.ink} style={styles.center} />;
  }
  if (status === 'error') {
    return (
      <View style={[styles.center, { padding: 24 }]}><LoadState loaded={false} error={error} onRetry={refresh} /></View>
    );
  }
  if (locked && !me) return <Lock />;
  return (
    <>
      {locked && <Lock />}
      {/* 잠겨도 화면을 없애지 않고 숨긴다. 쓰던 글이 남아 있어야 한다. */}
      <View style={locked ? { display: 'none' } : { flex: 1 }}>
        <Stack screenOptions={{ headerShown: false, contentStyle: { backgroundColor: colors.background }, title: '우리 집 살림' }}>
          <Stack.Protected guard={status === 'ready' || status === 'locked'} redirectTo="login">
            <Stack.Screen name="(app)" />
          </Stack.Protected>
          <Stack.Protected guard={status === 'guest'} redirectTo="(app)">
            <Stack.Screen name="login" />
            <Stack.Screen name="start" />
          </Stack.Protected>
          {/* 초대 링크는 다른 사람으로 로그인된 기기에서도 열려야 한다 */}
          <Stack.Screen name="join" />
          <Stack.Screen name="admin" />
        </Stack>
      </View>
    </>
  );
}

const styles = StyleSheet.create({
  page: { flex: 1, backgroundColor: colors.background },
  phone: { flex: 1, width: '100%', maxWidth: PHONE, alignSelf: 'center', backgroundColor: colors.background, overflow: 'hidden' },
  broken: { flex: 1, alignItems: 'center', justifyContent: 'center', gap: 16, padding: 20, backgroundColor: colors.background },
  center: { flex: 1, justifyContent: 'center' },
});

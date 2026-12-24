import { useFonts } from 'expo-font';
import { Stack } from 'expo-router';
import { StatusBar } from 'expo-status-bar';
import { ActivityIndicator, Platform, StyleSheet, useWindowDimensions, View } from 'react-native';
import { SafeAreaProvider, SafeAreaView } from 'react-native-safe-area-context';
import { ToastProvider } from '../components/Toast';
import { LoadState } from '../components/ui';
import { fonts } from '../fonts';
import { SessionProvider, useSession } from '../session';
import { colors, PHONE } from '../theme';

// import로 가져오면 배포판에도 들어간다. 이렇게 하면 배포용으로 묶을 때 파일째 빠진다.
const DevSwitcher = __DEV__
  ? (require('../components/DevSwitcher') as typeof import('../components/DevSwitcher')).DevSwitcher
  : null;

// 한글이 단어 중간에서 줄이 바뀌지 않게 한다. iOS와 안드로이드는 시스템 설정을 따른다.
if (Platform.OS === 'web') document.body.style.wordBreak = 'keep-all';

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
              <Screens />
            </ToastProvider>
          </SessionProvider>
        </View>
      </SafeAreaView>
    </SafeAreaProvider>
  );
}

/** 로그인했는지에 따라 갈 수 있는 화면이 나뉜다. 진짜 권한 확인은 서버가 한다. */
function Screens() {
  const { status, error, refresh } = useSession();
  if (status === 'loading') {
    return <ActivityIndicator accessibilityLabel="불러오는 중" color={colors.ink} style={styles.center} />;
  }
  if (status === 'error') {
    return (
      <View style={[styles.center, { padding: 24 }]}><LoadState loaded={false} error={error} onRetry={refresh} /></View>
    );
  }
  return (
    <Stack screenOptions={{ headerShown: false, contentStyle: { backgroundColor: colors.background }, title: '우리 집 살림' }}>
      <Stack.Protected guard={status === 'ready'} redirectTo="login">
        <Stack.Screen name="(app)" />
      </Stack.Protected>
      <Stack.Protected guard={status === 'guest'} redirectTo="(app)">
        <Stack.Screen name="login" />
        <Stack.Screen name="start" />
        <Stack.Screen name="join" />
      </Stack.Protected>
    </Stack>
  );
}

const styles = StyleSheet.create({
  page: { flex: 1, backgroundColor: colors.background },
  phone: { flex: 1, width: '100%', maxWidth: PHONE, alignSelf: 'center', backgroundColor: colors.background, overflow: 'hidden' },
  center: { flex: 1, justifyContent: 'center' },
});

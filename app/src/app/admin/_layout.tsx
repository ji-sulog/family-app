import { Redirect, Stack } from 'expo-router';
import { useEffect, useState } from 'react';
import { Platform, View } from 'react-native';
import { AdminLogins, adminApi, setOnAdminStopped } from '../../admin';
import { Button, ErrorText, Field, Screen, Sub } from '../../components/ui';
import { useSubmit } from '../../hooks';
import { useSession } from '../../session';
import { colors } from '../../theme';

/** 서비스 운영자의 화면. 웹에만 있고, 가족용 화면에는 여기로 오는 단추가 없다. 진짜 권한 확인은 서버가 한다. */
export default function AdminLayout() {
  return Platform.OS === 'web' ? <Admin /> : <Redirect href="/" />;
}

function Admin() {
  const [guest, setGuest] = useState(false);
  const [logins, setLogins] = useState(0);
  useEffect(() => setOnAdminStopped(() => setGuest(true)), []);

  return (
    <AdminLogins.Provider value={logins}>
      {guest && <Login onDone={() => { setGuest(false); setLogins((n) => n + 1); }} />}
      {/* 화면을 없애면 보던 주소를 잃으므로 숨기기만 한다 */}
      <View style={guest ? { display: 'none' } : { flex: 1 }}>
        <Stack screenOptions={{ headerShown: false, contentStyle: { backgroundColor: colors.background }, title: '운영' }} />
      </View>
    </AdminLogins.Provider>
  );
}

function Login({ onDone }: { onDone: () => void }) {
  const { status, refresh } = useSession();
  const [loginId, setLoginId] = useState('');
  const [password, setPassword] = useState('');
  const { busy, error, submit } = useSubmit();
  const missing = !loginId.trim() || !password;

  const login = () => submit(async () => {
    await adminApi.login(loginId.trim(), password);
    // 쿠키가 하나라 가족의 로그인은 끊겼다. 이 탭의 가족 화면도 알게 한다
    await refresh();
    onDone();
  });

  return (
    <Screen title="운영자 로그인">
      <Field label="아이디" value={loginId} onChangeText={setLoginId} autoCapitalize="none" autoCorrect={false}
        autoComplete="username" maxLength={100} />
      <Field label="비밀번호" value={password} onChangeText={setPassword} secureTextEntry autoCapitalize="none"
        autoComplete="current-password" maxLength={72} onSubmitEditing={() => { if (!missing) void login(); }} />
      <ErrorText>{error}</ErrorText>
      <Button label="로그인" onPress={login} busy={busy} disabled={missing} />
      {(status === 'ready' || status === 'locked') && <Sub>이 브라우저에 들어와 있는 가족은 로그아웃돼요. 시크릿 창에서 열면 그대로 남아요.</Sub>}
    </Screen>
  );
}

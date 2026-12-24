import { useRouter } from 'expo-router';
import { useState } from 'react';
import { View } from 'react-native';
import { api } from '../api';
import { Button, ErrorText, Field, Screen, Section } from '../components/ui';
import { useSubmit } from '../hooks';
import { useSession } from '../session';

export default function Login() {
  const router = useRouter();
  const { refresh } = useSession();
  const [loginId, setLoginId] = useState('');
  const [password, setPassword] = useState('');
  const { busy, error, submit } = useSubmit();

  const login = () => submit(async () => {
    await api.login({ loginId, password });
    await refresh();
  });

  return (
    <Screen title={'우리 집 일은\n우리끼리 정해요'} mood="hello" sub="용돈도 집안일도 올리고, 도장 찍고, 같이 봐요.">
      <View style={{ gap: 16 }}>
        <Field label="아이디" value={loginId} onChangeText={setLoginId} autoCapitalize="none" autoCorrect={false}
          autoComplete="username" textContentType="username" maxLength={20} />
        <Field label="비밀번호" value={password} onChangeText={setPassword} secureTextEntry autoCapitalize="none"
          autoComplete="current-password" textContentType="password" maxLength={64} returnKeyType="go"
          onSubmitEditing={() => { if (loginId && password) void login(); }} />
        <ErrorText>{error}</ErrorText>
        <Button label="로그인" onPress={login} busy={busy} disabled={!loginId.trim() || !password} />
      </View>
      <Section title="처음이에요">
        <Button kind="plain" icon="home-outline" label="부모예요, 가족을 만들래요" onPress={() => router.push('/start')} />
        <Button kind="plain" icon="key-outline" label="초대 코드를 받았어요" onPress={() => router.push('/join')} />
      </Section>
    </Screen>
  );
}

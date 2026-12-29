import { useRouter } from 'expo-router';
import { useState } from 'react';
import { View } from 'react-native';
import { api } from '../api';
import { PinField, validPin } from '../components/PinField';
import { Button, ErrorText, Field, Notice, Screen, Section, Sub } from '../components/ui';
import { demo } from '../demo';
import { useSubmit } from '../hooks';
import { useSession } from '../session';

export default function Login() {
  const router = useRouter();
  const { refresh, stopped } = useSession();
  const [loginId, setLoginId] = useState('');
  const [password, setPassword] = useState('');
  const [pin, setPin] = useState('');
  const { busy, error, submit } = useSubmit();

  const missing = !loginId.trim() || !password ? '아이디와 비밀번호를 적어주세요.' : !validPin(pin) ? '숫자 4자리까지 정하면 들어갈 수 있어요.' : undefined;

  const login = () => submit(async () => {
    await api.login({ loginId, password, pin });
    await refresh();
  });

  const onEnter = () => { if (!missing) void login(); };

  return (
    <Screen title={'우리 집 일은\n우리끼리 정해요'} mood="hello" sub="용돈도 집안일도 올리고, 도장 찍고, 같이 봐요.">
      {stopped && (
        <Notice mood="oops" title="로그아웃됐어요"
          text="비밀번호를 바꾸거나, 새 초대 링크를 만들거나, 번호를 다섯 번 틀리면 쓰던 기기에서 로그아웃돼요. 쓰던 글이 있었다면 보내지지 않았어요." />
      )}
      {demo && <demo.DemoStart />}
      <View style={{ gap: 16 }}>
        <Field label="아이디" value={loginId} onChangeText={setLoginId} autoCapitalize="none" autoCorrect={false}
          autoComplete="username" textContentType="username" maxLength={20} />
        <Field label="비밀번호" value={password} onChangeText={setPassword} secureTextEntry autoCapitalize="none"
          autoComplete="current-password" textContentType="password" maxLength={64} onSubmitEditing={onEnter} />
        {!!loginId && !!password && <PinField isNew value={pin} onChange={setPin} onSubmitEditing={onEnter} note="쓰던 다른 기기의 번호도 이 번호로 바뀌어요." />}
        <ErrorText>{error}</ErrorText>
        {!error && missing && <Sub>{missing}</Sub>}
        <Button label="로그인" onPress={login} busy={busy} disabled={!!missing} />
      </View>
      <Section title="처음이에요">
        <Button kind="plain" icon="home-outline" label="우리 가족을 새로 만들래요" onPress={() => router.push('/start')} />
        <Sub>초대받았다면 가족이 보내준 링크를 눌러주세요. 기기를 바꿨거나 번호나 비밀번호를 잊었을 때도 새 링크를 부탁하면 돼요.</Sub>
      </Section>
    </Screen>
  );
}

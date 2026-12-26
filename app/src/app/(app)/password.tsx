import { Redirect, useRouter } from 'expo-router';
import { useState } from 'react';
import { api } from '../../api';
import { NewPasswordField, validPassword } from '../../components/AuthFields';
import { useToast } from '../../components/Toast';
import { Button, Field, LoadState, Screen, Sub } from '../../components/ui';
import { useLoad, useMoveIfHere, useSubmit } from '../../hooks';
import { useMe, useSession } from '../../session';

/** 가족을 만든 살림지기만 비밀번호가 있다. 비밀번호까지 잊어 새 링크로 들어왔으면 지금 비밀번호를 묻지 않고 새로 정한다. */
export default function PasswordScreen() {
  const router = useRouter();
  const toast = useToast();
  const { hasPassword } = useMe();
  const { refresh } = useSession();
  const { data, error: failed, reload } = useLoad(api.password);
  const [current, setCurrent] = useState('');
  const [password, setPassword] = useState('');
  const { busy, error, submit } = useSubmit();
  const moveIfHere = useMoveIfHere();
  if (!hasPassword) return <Redirect href="/family" />;
  if (!data) return <Screen title="비밀번호 바꾸기" back="/family"><LoadState loaded={false} error={failed} onRetry={reload} /></Screen>;

  const missing = data.needsCurrent && !current ? '지금 비밀번호를 적어주세요.'
    : !validPassword(password) ? '새 비밀번호를 영문, 숫자, 기호로 8자 이상 적어주세요.' : undefined;
  const leave = () => (router.canGoBack() ? router.back() : router.replace('/'));
  const save = () => submit(async () => {
    // 화면을 켜둔 사이 10분이 지났으면 지금 비밀번호 칸이 나타나게 다시 읽는다
    await api.changePassword({ current: data.needsCurrent ? current : null, password }).catch((e) => { void reload(); throw e; });
    await refresh();
    toast('비밀번호를 바꿨어요');
    moveIfHere(leave);
  });

  return (
    <Screen title={data.needsCurrent ? '비밀번호 바꾸기' : '비밀번호도\n새로 정할까요?'} back="/family"
      sub={data.needsCurrent ? undefined : '비밀번호를 잊었다면 지금 새로 정해두세요. 링크로 들어온 뒤 10분 동안은 지금 비밀번호를 묻지 않아요.'}
      footer={(
        <>
          {!data.needsCurrent && <Button kind="plain" label="그대로 쓸게요" onPress={leave} disabled={busy} />}
          <Button label="바꾸기" onPress={save} busy={busy} disabled={!!missing} />
        </>
      )}
      note={missing} error={error}>
      <Sub>내 아이디: {data.loginId}</Sub>
      {data.needsCurrent && (
        <Field label="지금 비밀번호" value={current} onChangeText={setCurrent} secureTextEntry autoCapitalize="none"
          autoComplete="current-password" textContentType="password" maxLength={64}
          hint="잊었다면 다른 살림지기에게 내 새 링크를 부탁해주세요. 그 링크로 들어오면 새로 정할 수 있어요." />
      )}
      <NewPasswordField label="새 비밀번호" value={password} onChange={setPassword} onSubmitEditing={() => { if (!missing) void save(); }} />
      <Sub>바꾸면 이 기기만 남고, 들어와 있던 다른 기기는 모두 로그아웃돼요.</Sub>
    </Screen>
  );
}

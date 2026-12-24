import { useState } from 'react';
import { api } from '../api';
import { AuthFields, validId, validPassword } from '../components/AuthFields';
import { Button, ErrorText, Field, Screen } from '../components/ui';
import { useSubmit } from '../hooks';
import { useSession } from '../session';

export default function Join() {
  const { refresh } = useSession();
  const [code, setCode] = useState('');
  const [loginId, setLoginId] = useState('');
  const [password, setPassword] = useState('');
  const { busy, error, submit } = useSubmit();
  const ready = code.replace(/[\s-]/g, '').length === 8 && validId(loginId) && validPassword(password);

  const send = () => submit(async () => {
    await api.join({ code, loginId, password });
    await refresh();
  });

  return (
    <Screen title={'어서 와요,\n기다리고 있었어요'} mood="hello" sub="가족이 알려준 초대 코드를 적어주세요." back="/login"
      footer={<Button label="들어가기" onPress={send} busy={busy} disabled={!ready} />}>
      <Field big label="초대 코드" value={code} onChangeText={(t) => setCode(t.toUpperCase())} maxLength={12} autoCapitalize="characters"
        autoCorrect={false} autoComplete="off" placeholder="ABCD-2345" />
      <AuthFields loginId={loginId} password={password} onLoginId={setLoginId} onPassword={setPassword} />
      <ErrorText>{error}</ErrorText>
    </Screen>
  );
}

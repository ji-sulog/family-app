import { useState } from 'react';
import { api } from '../api';
import { AuthFields, validId, validPassword } from '../components/AuthFields';
import { PinField, validPin } from '../components/PinField';
import { Button, ErrorText, Field, Screen } from '../components/ui';
import { useSubmit } from '../hooks';
import { useSession } from '../session';

export default function Start() {
  const { refresh } = useSession();
  const [familyName, setFamilyName] = useState('');
  const [name, setName] = useState('');
  const [loginId, setLoginId] = useState('');
  const [password, setPassword] = useState('');
  const [pin, setPin] = useState('');
  const { busy, error, submit } = useSubmit();
  const ready = !!familyName.trim() && !!name.trim() && validId(loginId) && validPassword(password) && validPin(pin);

  const send = () => submit(async () => {
    await api.createFamily({ familyName: familyName.trim(), name: name.trim(), loginId, password, pin });
    await refresh();
  });

  return (
    <Screen title={'우리 가족을\n만들어볼까요?'} mood="hello" sub="먼저 부모 한 분이 만들고, 다른 가족은 초대해요." back="/login"
      footer={<Button label="가족 만들기" onPress={send} busy={busy} disabled={!ready} />}>
      <Field label="가족 이름" value={familyName} onChangeText={setFamilyName} maxLength={50} placeholder="햇살이네" />
      <Field label="가족이 부르는 내 이름" value={name} onChangeText={setName} maxLength={30} placeholder="엄마" />
      <AuthFields loginId={loginId} password={password} onLoginId={setLoginId} onPassword={setPassword} />
      <PinField isNew value={pin} onChange={setPin} />
      <ErrorText>{error}</ErrorText>
    </Screen>
  );
}

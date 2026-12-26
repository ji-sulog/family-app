import { useState } from 'react';
import { api } from '../api';
import { AuthFields, validId, validPassword } from '../components/AuthFields';
import { PinField, validPin } from '../components/PinField';
import { Button, Field, Screen } from '../components/ui';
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
  const missing = !familyName.trim() ? '가족 이름을 적어주세요.' : !name.trim() ? '가족이 부르는 내 이름을 적어주세요.'
    : !validId(loginId) ? '아이디를 영문 소문자, 숫자, _로 4~20자 적어주세요.' : !validPassword(password) ? '비밀번호를 영문, 숫자, 기호로 8자 이상 적어주세요.'
      : !validPin(pin) ? '앱을 열 때 쓸 숫자 4자리를 정해주세요.' : undefined;

  const send = () => submit(async () => {
    await api.createFamily({ familyName: familyName.trim(), name: name.trim(), loginId, password, pin });
    await refresh();
  });

  return (
    <Screen title={'우리 가족을\n만들어볼까요?'} mood="hello" sub="만든 사람이 우리 집 살림지기가 돼요. 용돈을 결정하고 살림을 적는 사람이에요. 다른 가족은 초대해요." back="/login"
      footer={<Button label="가족 만들기" onPress={send} busy={busy} disabled={!!missing} />}
      note={missing} error={error}>
      <Field label="가족 이름" value={familyName} onChangeText={setFamilyName} maxLength={50} placeholder="햇살이네" />
      <Field label="가족이 부르는 내 이름" value={name} onChangeText={setName} maxLength={30} placeholder="엄마" />
      <AuthFields loginId={loginId} password={password} onLoginId={setLoginId} onPassword={setPassword} />
      <PinField isNew value={pin} onChange={setPin} onSubmitEditing={() => { if (!missing) void send(); }} />
    </Screen>
  );
}

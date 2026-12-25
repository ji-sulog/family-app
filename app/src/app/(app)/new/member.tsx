import { Redirect, useRouter } from 'expo-router';
import { useState } from 'react';
import { View } from 'react-native';
import { api, type Member } from '../../../api';
import { useToast } from '../../../components/Toast';
import { Button, Chip, Field, Label, Row, Screen, Sub } from '../../../components/ui';
import { useMoveIfHere, useSubmit } from '../../../hooks';
import { useRequests } from '../../../requests';
import { useMe } from '../../../session';

/** 숫자 8자리를 날짜로. 2월 30일처럼 없는 날이면 null */
function toDate(text: string) {
  const iso = `${text.slice(0, 4)}-${text.slice(4, 6)}-${text.slice(6, 8)}`;
  const date = new Date(`${iso}T00:00:00Z`);
  return text.length === 8 && !Number.isNaN(date.getTime()) && date.toISOString().startsWith(iso) ? iso : null;
}

export default function NewMember() {
  const router = useRouter();
  const toast = useToast();
  const { setFamily } = useRequests();
  const [role, setRole] = useState<Member['role']>('CHILD');
  const [name, setName] = useState('');
  const [birth, setBirth] = useState('');
  const { busy, error, submit } = useSubmit();
  const moveIfHere = useMoveIfHere();
  const birthDate = toDate(birth);
  const { isParent } = useMe();
  const missing = !name.trim() ? '이름을 적어주세요.' : role === 'CHILD' && !birthDate ? '생년월일 8자리를 적어주세요.' : undefined;

  const save = () => submit(async () => {
    setFamily(await api.registerMember({ name: name.trim(), role, birthDate: role === 'CHILD' ? birthDate : null }));
    toast('등록했어요. 이제 초대 링크를 보내주세요');
    moveIfHere(() => router.dismissTo('/family'));
  });

  if (!isParent) return <Redirect href="/family" />;
  return (
    <Screen title="가족 등록하기" sub="등록한 뒤 그 사람만 쓸 수 있는 초대 링크를 보내요." back="/family"
      footer={<Button label="등록하기" onPress={save} busy={busy} disabled={!!missing} />}
      note={missing} error={error}>
      <View style={{ gap: 10 }}>
        <Label>누구예요?</Label>
        <Row>
          <Chip label="자녀" selected={role === 'CHILD'} onPress={() => setRole('CHILD')} />
          <Chip label="부모" selected={role === 'PARENT'} onPress={() => setRole('PARENT')} />
        </Row>
        {role === 'PARENT' && <Sub>용돈을 승인하고, 살림과 가족의 초대 링크를 관리할 수 있어요. 할머니, 할아버지도 부모로 등록하면 똑같이 할 수 있어요.</Sub>}
      </View>
      <Field label="이름" value={name} onChangeText={setName} maxLength={30} placeholder={role === 'CHILD' ? '민준' : '아빠'} />
      {role === 'CHILD' && (
        <Field label="생년월일 8자리" value={birth} onChangeText={(t) => setBirth(t.replace(/\D/g, '').slice(0, 8))} inputMode="numeric"
          placeholder="20120315" hint={birth.length === 8 && !birthDate ? '없는 날짜예요. 다시 확인해주세요.' : '살림을 어디까지 보여줄지 추천할 때만 써요.'} />
      )}
    </Screen>
  );
}

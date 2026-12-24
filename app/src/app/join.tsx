import { useLocalSearchParams, useRouter } from 'expo-router';
import { useState } from 'react';
import { ActivityIndicator } from 'react-native';
import { api } from '../api';
import { PinField, validPin } from '../components/PinField';
import { Button, ErrorText, Screen, Sub } from '../components/ui';
import { asPerson } from '../format';
import { useLoad, useSubmit } from '../hooks';
import { useSession } from '../session';
import { colors } from '../theme';

/** 링크 값은 # 뒤에 있다. 브라우저가 # 뒤는 서버로 보내지 않아서 접속 기록에 남지 않는다. */
export default function Join() {
  const token = useLocalSearchParams<{ '#'?: string }>()['#'] ?? '';
  return <Invited key={token} token={token} />;
}

function Invited({ token }: { token: string }) {
  const router = useRouter();
  const { me, refresh } = useSession();
  // 열어보기만 해서는 링크를 쓴 것이 아니다. 시작하기를 눌러야 쓴다.
  const { data: invited, error: failed, reload } = useLoad(() => api.openInvitation(token));
  const [pin, setPin] = useState('');
  const { busy, error, submit } = useSubmit();

  const start = () => submit(async () => {
    await api.join({ token, pin });
    await refresh();
    router.replace('/');
  });

  if (!invited) {
    return (
      <Screen title={failed ? '초대 링크를\n열지 못했어요' : '초대 링크를\n확인하고 있어요'} mood={failed ? 'oops' : 'hello'}>
        {failed ? <ErrorText>{failed}</ErrorText> : <ActivityIndicator accessibilityLabel="불러오는 중" color={colors.ink} />}
        {failed && (
          <>
            <Button label="다시 시도" onPress={reload} />
            <Button kind="plain" label="처음 화면으로" onPress={() => router.replace('/')} />
          </>
        )}
      </Screen>
    );
  }
  return (
    <Screen title={`${invited.name},\n기다리고 있었어요`} mood="hello" sub={`${invited.familyName}에서 보낸 초대예요.`}
      footer={<Button label={`${asPerson(invited.name)} 시작하기`} onPress={start} busy={busy} disabled={!validPin(pin)} />}>
      <PinField isNew value={pin} onChange={setPin} onSubmitEditing={() => { if (validPin(pin)) void start(); }} />
      {me && <Sub>지금 이 기기는 {me.name}의 것으로 열려 있어요. 시작하면 {asPerson(invited.name)} 바뀌어요.</Sub>}
      <ErrorText>{error}</ErrorText>
    </Screen>
  );
}

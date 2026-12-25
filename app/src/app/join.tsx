import { useLocalSearchParams, useRouter } from 'expo-router';
import { useState } from 'react';
import { ActivityIndicator } from 'react-native';
import { api } from '../api';
import { PinField, validPin } from '../components/PinField';
import { Button, ErrorText, Screen, Sub } from '../components/ui';
import { asPerson, dateTime } from '../format';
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
  const { me, status, refresh } = useSession();
  const signedIn = status === 'ready' || status === 'locked';
  // 열어보기만 해서는 링크를 쓴 것이 아니다. 시작하기를 눌러야 쓴다.
  const { data: invited, error: failed, canRetry, reload } = useLoad(() => api.openInvitation(token), { evenLocked: true });
  const [pin, setPin] = useState('');
  const { busy, error, submit } = useSubmit();

  const start = () => submit(async () => {
    await api.join({ token, pin });
    const { hasPassword } = await api.me();
    await refresh();
    router.replace('/');
    // 비밀번호까지 잊어서 링크를 받았을 수 있다
    if (hasPassword) router.push('/password');
  });

  // 카카오톡에 남은 링크를 앱을 여는 버튼처럼 다시 누르는 일이 많다. 이미 들어온 사람에게는 실패가 아니다
  if (failed && !canRetry && signedIn) {
    return (
      <Screen title="이미 들어와 있어요" mood="hello"
        sub={`이 링크는 이미 썼거나, 기간이 지났거나, 새 링크로 바뀌었어요. ${me ? `지금 ${asPerson(me.name)} 들어와 있으니` : '들어와 있던 기기라면'} 그대로 쓰면 돼요.`}>
        <Button label="우리 집 열기" onPress={() => router.replace('/')} />
        <Sub>다른 사람의 자리로 바꾸려던 거라면 가족에게 새 링크를 부탁해주세요.</Sub>
      </Screen>
    );
  }
  if (!invited) {
    return (
      <Screen title={failed ? '초대 링크를\n열지 못했어요' : '초대 링크를\n확인하고 있어요'} mood={failed ? 'oops' : 'hello'}>
        {failed ? <ErrorText>{failed}</ErrorText> : <ActivityIndicator accessibilityLabel="불러오는 중" color={colors.ink} />}
        {failed && (
          <>
            {canRetry && <Button label="다시 시도" onPress={reload} />}
            <Button kind="plain" label="처음 화면으로" onPress={() => router.replace('/')} />
          </>
        )}
      </Screen>
    );
  }
  return (
    <Screen title={`${invited.name},\n기다리고 있었어요`} mood="hello" sub={`${invited.familyName}의 초대 링크예요.`}
      footer={<Button label={`${asPerson(invited.name)} 시작하기`} onPress={start} busy={busy} disabled={!validPin(pin)} />}
      note={validPin(pin) ? undefined : '숫자 4자리를 정하면 시작할 수 있어요.'} error={error}>
      <PinField isNew value={pin} onChange={setPin} onSubmitEditing={() => { if (validPin(pin)) void start(); }} />
      {invited.lastJoinedAt && (
        <Sub>마지막으로 들어온 때는 {dateTime(invited.lastJoinedAt)}이에요. 내가 들어온 게 아니라면 가족에게 물어봐주세요.</Sub>
      )}
      {signedIn && (
        <Sub>지금 이 기기는 {me ? `${me.name}의 것으로 열려 있어요` : '다른 가족이 쓰고 있어요'}. 시작하면 {asPerson(invited.name)} 바뀌어요.</Sub>
      )}
    </Screen>
  );
}

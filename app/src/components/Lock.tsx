import { useState } from 'react';
import { api, ApiError } from '../api';
import { useSubmit } from '../hooks';
import { useSession } from '../session';
import { PinField } from './PinField';
import { Button, ErrorText, Screen, Sub, TextLink } from './ui';

/** 자리를 비웠다가 돌아왔을 때. 잠그는 것은 서버이고, 여기서는 번호만 받는다. */
export function Lock() {
  const { me, refresh } = useSession();
  const [pin, setPin] = useState('');
  const [forgot, setForgot] = useState(false);
  const [loggedOut, setLoggedOut] = useState(false);
  const { busy, error, submit } = useSubmit();

  const unlock = () => submit(async () => {
    try {
      await api.unlock(pin);
    } catch (e) {
      setPin('');
      setLoggedOut(e instanceof ApiError && e.status === 401);
      throw e;
    }
    await refresh();
  });

  return (
    <Screen title={me ? `${me.name},\n다시 만나서 반가워요` : '다시 만나서\n반가워요'} mood="hello" sub="나만 볼 수 있게 잠가뒀어요.">
      {!loggedOut && <PinField value={pin} onChange={setPin} autoFocus onSubmitEditing={() => { if (pin.length === 4) void unlock(); }} />}
      <ErrorText>{error}</ErrorText>
      {loggedOut ? <Button label="처음 화면으로" onPress={refresh} /> : (
        <>
          <Button label="열기" onPress={unlock} busy={busy} disabled={pin.length !== 4} />
          {forgot ? (
            <>
              <Sub>
                초대 링크로 들어온 사람은 가족의 부모에게 새 링크를 부탁해주세요. 가족 탭에서 내 이름 아래의 “새 링크 만들어주기”를 누르면 돼요.
                링크를 열면 번호를 새로 정해요.
              </Sub>
              <Sub>아이디와 비밀번호가 있는 사람은 로그아웃하고 다시 들어오면 번호를 새로 정할 수 있어요.</Sub>
              <Button kind="plain" label="아이디로 다시 들어가기" disabled={busy}
                onPress={() => submit(async () => { await api.logout(); await refresh(); })} />
            </>
          ) : <TextLink label="번호를 잊었어요" onPress={() => setForgot(true)} />}
        </>
      )}
    </Screen>
  );
}

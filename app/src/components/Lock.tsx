import { useState } from 'react';
import { api, ApiError } from '../api';
import { useSubmit } from '../hooks';
import { useSession } from '../session';
import { PinField } from './PinField';
import { Button, ErrorText, Screen } from './ui';

/** 자리를 비웠다가 돌아왔을 때. 잠그는 것은 서버이고, 여기서는 번호만 받는다. */
export function Lock() {
  const { me, refresh } = useSession();
  const [pin, setPin] = useState('');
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
          <Button kind="plain" label="로그아웃" disabled={busy}
            onPress={() => submit(async () => { await api.logout(); await refresh(); })} />
        </>
      )}
    </Screen>
  );
}

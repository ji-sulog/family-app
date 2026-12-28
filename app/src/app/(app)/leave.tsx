import { useRouter } from 'expo-router';
import { useState } from 'react';
import { View } from 'react-native';
import { api } from '../../api';
import { ClosingNotice } from '../../components/ClosingNotice';
import { PinField } from '../../components/PinField';
import { useToast } from '../../components/Toast';
import { Button, ErrorText, LoadState, Screen, Section, Sub } from '../../components/ui';
import { useSubmit } from '../../hooks';
import { useRequests } from '../../requests';
import { useMe, useSession } from '../../session';

/** 나만 나가기와 우리 집 탈퇴. 무엇이 남고 무엇이 지워지는지 먼저 알려준다. */
export default function LeaveScreen() {
  const router = useRouter();
  const me = useMe();
  const toast = useToast();
  const { refresh } = useSession();
  const { family, error, reload } = useRequests();
  const [doing, setDoing] = useState<'leave' | 'close'>();
  const otherKeepers = family?.filter((m) => m.role === 'KEEPER' && m.joined && m.id !== me.id) ?? [];
  const lastKeeper = me.isKeeper && otherKeepers.length === 0;

  const leave = async (pin: string) => {
    await api.leave(pin);
    await refresh();
    toast('가족에서 나왔어요');
  };
  const close = async (pin: string) => {
    await api.closeAlone(pin);
    await reload();
    toast('7일 뒤에 지워요. 그 전에는 취소할 수 있어요');
    router.dismissTo('/');
  };

  return (
    <Screen title="탈퇴하기" back="/family">
      <ClosingNotice />
      <LoadState loaded={!!family} error={error} onRetry={reload} />
      {family && (
        <>
          <Section title="나만 나가기">
            <Sub>
              내 이름과 생년월일, 로그인 정보가 지워지고 바로 로그아웃돼요. 내가 올린 요청과 사진, 보낸 편지는 가족에게 “나간 가족”의 것으로 남아요.
              내 메모와 나에게 쓴 편지, 아직 도착하지 않은 편지는 지워져요.
              지우고 싶은 사진은 나가기 전에 지워주세요. 다시 들어와도 예전의 나로 돌아올 수는 없어요.
            </Sub>
            {lastKeeper ? <Sub>지금은 내가 하나뿐인 살림지기라 혼자 나갈 수 없어요. 다른 살림지기를 먼저 초대해주세요.</Sub>
              : doing === 'leave' ? <Confirm label="나가기" send={leave} onCancel={() => setDoing(undefined)} />
                : <Button kind="plain" label="나만 나가기" onPress={() => setDoing('leave')} />}
          </Section>
          {me.isKeeper && (
            <Section title="우리 집 탈퇴">
              <Sub>
                온 가족의 요청, 살림, 편지, 메모, 사진과 로그인 정보가 모두 지워져요. 정해지고 7일이 지나면 지우고, 그 전에는 취소할 수 있어요.
                {lastKeeper ? '' : ` ${otherKeepers.map((m) => m.name).join(', ')}의 승인이 필요해요. 초대 링크로 들어온 지 7일이 안 된 사람은 올리거나 승인할 수 없어요.`}
              </Sub>
              {!lastKeeper ? <Button kind="plain" label="탈퇴 요청 올리기" onPress={() => router.push('/new/closure')} />
                : doing === 'close' ? <Confirm label="7일 뒤 지우기" send={close} onCancel={() => setDoing(undefined)} />
                  : <Button kind="plain" label="우리 집 탈퇴하기" onPress={() => setDoing('close')} />}
            </Section>
          )}
        </>
      )}
    </Screen>
  );
}

function Confirm({ label, send, onCancel }: { label: string; send: (pin: string) => Promise<void>; onCancel: () => void }) {
  const [pin, setPin] = useState('');
  const { busy, error, submit } = useSubmit();
  const confirm = () => submit(async () => {
    try {
      await send(pin);
    } catch (e) {
      setPin('');
      throw e;
    }
  });
  return (
    <View style={{ gap: 10 }}>
      <PinField value={pin} onChange={setPin} autoFocus onSubmitEditing={() => { if (pin.length === 4) void confirm(); }} />
      <ErrorText>{error}</ErrorText>
      <View style={{ flexDirection: 'row', gap: 10 }}>
        <Button kind="plain" label="그만두기" disabled={busy} onPress={onCancel} />
        <Button kind="ink" label={label} busy={busy} disabled={pin.length !== 4} onPress={confirm} />
      </View>
    </View>
  );
}

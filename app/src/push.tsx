import { useRouter } from 'expo-router';
import { useCallback, useEffect, useState } from 'react';
import { Platform } from 'react-native';
import { api } from './api';
import { Button, ErrorText, Notice, Section, Sub } from './components/ui';
import { refreshScreen, useSubmit } from './hooks';
import { useMe } from './session';

// shortcut: 웹(홈 화면에 담은 앱 포함)만 된다. 스토어에 올리는 앱은 Expo, 구글, 애플 계정이 있어야 해서 배포할 때 붙인다
const supported = Platform.OS === 'web' && 'serviceWorker' in navigator && 'PushManager' in window && 'Notification' in window;
/** 아이폰은 홈 화면에 담아야 알림을 받을 수 있다. */
const needsHomeScreen = Platform.OS === 'web' && !supported && /iPhone|iPad/.test(navigator.userAgent);

type State = 'unsupported' | 'loading' | 'off' | 'on' | 'denied';

const LATER = 'push.later';
const remembered = () => { try { return localStorage.getItem(LATER) === '1'; } catch { return true; } };
const remember = () => { try { localStorage.setItem(LATER, '1'); } catch { /* 저장을 막은 브라우저 */ } };

const base64 = (buffer: ArrayBuffer | null) =>
  btoa(String.fromCharCode(...new Uint8Array(buffer!))).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');

async function current() {
  const registration = await navigator.serviceWorker.getRegistration('/');
  return (await registration?.pushManager.getSubscription()) ?? null;
}

/** 서버의 열쇠가 바뀌었으면 옛 구독으로는 받을 수 없어 새로 만든다. */
async function subscribe() {
  await navigator.serviceWorker.register('/sw.js');
  const { pushManager } = await navigator.serviceWorker.ready;
  const { publicKey } = await api.pushKey();
  let subscription = await pushManager.getSubscription();
  if (subscription && base64(subscription.options.applicationServerKey) !== publicKey) {
    await subscription.unsubscribe();
    subscription = null;
  }
  subscription ??= await pushManager.subscribe({ userVisibleOnly: true, applicationServerKey: publicKey });
  await api.pushOn({ endpoint: subscription.endpoint, publicKey: base64(subscription.getKey('p256dh')), authSecret: base64(subscription.getKey('auth')) });
}

/** 로그아웃하기 전에 부른다. 이 기기를 이어 쓰는 사람에게 앞사람의 알림이 가지 않게 한다. */
export async function stopPush() {
  if (!supported) return;
  const subscription = await current();
  if (!subscription) return;
  await api.pushOff(subscription.endpoint);
  await subscription.unsubscribe();
}

/** 로그인한 화면에 한 번만 둔다. */
export function usePushSync() {
  const router = useRouter();
  const { id } = useMe();
  useEffect(() => {
    if (!supported) return;
    // 새 링크로 다시 들어왔거나 브라우저가 구독을 바꿨을 수 있어, 켜둔 기기는 열 때마다 서버에 다시 알린다
    void current().then((on) => (on && Notification.permission === 'granted' ? subscribe() : undefined)).catch(() => {});
    const onMessage = (e: MessageEvent) => { if (e.data?.path) { refreshScreen(); router.navigate(e.data.path); } };
    navigator.serviceWorker.addEventListener('message', onMessage);
    return () => navigator.serviceWorker.removeEventListener('message', onMessage);
  }, [id, router]);
}

function usePush() {
  const [state, setState] = useState<State>(supported ? 'loading' : 'unsupported');
  const refresh = useCallback(async () => {
    if (!supported) return;
    if (Notification.permission === 'denied') return setState('denied');
    setState(await current() ? 'on' : 'off');
  }, []);
  useEffect(() => { void refresh().catch(() => setState('unsupported')); }, [refresh]);

  const { busy, error, submit } = useSubmit();
  const turnOn = () => submit(async () => {
    try {
      if (await Notification.requestPermission() === 'granted') await subscribe();
    } catch (e) {
      // 푸시 서비스에 닿지 못하면 브라우저가 영어로 알려준다
      throw (e as Error).name === 'Error' ? e : new Error('이 브라우저에서 알림을 켜지 못했어요. 잠시 뒤 다시 해주세요.');
    } finally {
      await refresh();
    }
  });
  const turnOff = () => submit(async () => { await stopPush(); await refresh(); });
  return { state, busy, error, turnOn, turnOff };
}

/** 홈에서 한 번만 권한다. 바로 묻지 않고 까닭을 먼저 알려준다. 한 번 거절하면 브라우저가 다시 물어보지 못하게 한다. */
export function PushOffer() {
  const { state, busy, error, turnOn } = usePush();
  const [later, setLater] = useState(remembered);
  if (state !== 'off' || later) return null;
  return (
    <Notice mood="hello" title="새 소식을 바로 알려드릴까요?" text="요청이 올라오거나 도장이 찍히면 알려드려요. 금액이나 편지 내용은 알림에 나오지 않아요.">
      <ErrorText>{error}</ErrorText>
      <Button label="알림 받기" icon="notifications-outline" busy={busy} onPress={turnOn} />
      <Button kind="plain" label="나중에" disabled={busy} onPress={() => { remember(); setLater(true); }} />
    </Notice>
  );
}

/** 가족 탭에서 언제든 켜고 끈다. */
export function PushSetting() {
  const { state, busy, error, turnOn, turnOff } = usePush();
  if (state === 'loading' || (state === 'unsupported' && !needsHomeScreen)) return null;
  return (
    <Section title="알림">
      <Sub>
        {needsHomeScreen ? '아이폰은 공유 버튼에서 “홈 화면에 추가”를 한 뒤, 홈 화면의 아이콘으로 열면 알림을 켤 수 있어요.'
          : state === 'denied' ? '브라우저에서 알림이 막혀 있어요. 브라우저의 사이트 설정에서 알림을 허용해주세요.'
            : state === 'on' ? '이 기기로 새 요청과 결과, 편지와 사진 소식을 알려드리고 있어요.' : '새 요청과 결과, 편지와 사진 소식을 이 기기로 알려드려요.'}
      </Sub>
      <ErrorText>{error}</ErrorText>
      {state === 'on' && <Button kind="plain" icon="notifications-off-outline" label="알림 끄기" busy={busy} onPress={turnOff} />}
      {state === 'off' && <Button kind="plain" icon="notifications-outline" label="알림 받기" busy={busy} onPress={turnOn} />}
    </Section>
  );
}

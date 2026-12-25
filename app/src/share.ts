import { Platform, Share } from 'react-native';
import { useToast } from './components/Toast';

export const WEB_URL = process.env.EXPO_PUBLIC_WEB_URL ?? (Platform.OS === 'web' ? window.location.origin : 'http://localhost:8081');

/** 폰의 공유 창을 연다. 공유 창이 없는 브라우저에서는 복사하고, 복사도 못 하면 failed를 알려준다. */
export function useShare() {
  const toast = useToast();
  return async (message: string, failed: string) => {
    if (Platform.OS !== 'web' || typeof navigator.share === 'function') {
      await Share.share({ message }).catch(() => {}); // 보내지 않고 닫은 것도 오류로 온다
      return;
    }
    const copied = await navigator.clipboard?.writeText(message).then(() => true, () => false);
    toast(copied ? '복사했어요. 메신저에 붙여넣어 보내주세요' : failed);
  };
}

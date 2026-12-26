import { api } from '../api';
import { dateTime } from '../format';
import { useLoad, useSubmit } from '../hooks';
import { useRequests } from '../requests';
import { useMe } from '../session';
import { useToast } from './Toast';
import { Button, ErrorText, Notice } from './ui';

/** 우리 집을 탈퇴하기로 했으면 지워지는 날을 온 가족에게 알린다. 탈퇴 요청이 승인되면 바로 나타난다. */
export function ClosingNotice() {
  const me = useMe();
  const toast = useToast();
  const { data, reload } = useLoad(api.closing, { version: useRequests().approvedCount });
  const { busy, error, submit } = useSubmit();
  if (!data?.closesAt) return null;
  return (
    <Notice mood="oops" title={`${dateTime(data.closesAt)}에 우리 집 기록이 모두 지워져요`}
      text={`요청, 살림, 편지, 사진까지 되돌릴 수 없어요. 남기고 싶은 사진은 그 전에 저장해두세요.${me.isKeeper ? '' : ' 취소는 살림지기가 할 수 있어요.'}`}>
      <ErrorText>{error}</ErrorText>
      {me.isKeeper && (
        <Button kind="plain" label="탈퇴 취소하기" busy={busy}
          onPress={() => submit(async () => { await api.cancelClosing(); await reload(); toast('탈퇴를 취소했어요', 'yay'); })} />
      )}
    </Notice>
  );
}

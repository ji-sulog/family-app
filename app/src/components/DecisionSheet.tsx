import { createContext, type ReactNode, useCallback, useContext, useEffect, useRef, useState } from 'react';
import { KeyboardAvoidingView, Modal, Platform, Pressable, ScrollView, StyleSheet, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { api, type FamilyRequest } from '../api';
import { josa, MORE_WHEN_FULL, won } from '../format';
import { useSubmit } from '../hooks';
import { useRequests } from '../requests';
import { useMe, useSession } from '../session';
import { colors, PHONE } from '../theme';
import { useToast } from './Toast';
import { Button, Chip, ErrorText, Field, Row, Sub } from './ui';
import { Text } from './Text';

export type Decision = 'APPROVED' | 'REJECTED';

const quick = (type: FamilyRequest['type'], decision: Decision) => {
  if (type === 'ALLOWANCE') {
    return decision === 'APPROVED' ? ['잘 쓰고 와', '준비물 잘 챙겨가'] : ['조금 줄여서 다시 올려줘', '이번 달은 어려워', '저녁에 같이 얘기하자'];
  }
  if (type === 'CLOSURE') return decision === 'APPROVED' ? ['그동안 고마웠어'] : ['저녁에 같이 얘기하자', '조금 더 써보자'];
  return decision === 'APPROVED' ? ['좋은 생각이야', '같이 하자'] : ['저녁에 같이 얘기하자', '이유를 더 듣고 싶어'];
};

const caution = (type: FamilyRequest['type'], decision: Decision) => {
  if (decision === 'APPROVED' && type === 'VISIBILITY') {
    return `승인하면 ${MORE_WHEN_FULL}도 보여요. 보이는 범위는 가족 탭에서 다시 바꿀 수 있어요.`;
  }
  if (decision === 'APPROVED' && type === 'CLOSURE') {
    return '살림지기가 모두 승인하면 7일 뒤에 우리 집의 요청, 살림, 편지, 사진이 모두 지워져요. 그 전에는 화면 맨 위의 경고를 눌러 취소할 수 있어요.';
  }
  return decision === 'APPROVED' && type === 'ALLOWANCE' ? '이 앱에서 돈이 나가지는 않아요. 돈은 승인한 사람이 따로 보내요. 결정하면 바꿀 수 없어요.' : '결정하면 바꿀 수 없어요.';
};

const DecideContext = createContext<(request: FamilyRequest, decision: Decision) => void>(() => {});

/** 결정하는 창을 연다. */
export const useDecide = () => useContext(DecideContext);

/** 창을 카드가 아니라 모든 화면 위에 하나만 둔다. 카드에 두면 다른 살림지기가 먼저 결정했을 때 카드가 자리를 옮기면서 오류까지 사라진다. */
export function DecisionProvider({ children }: { children: ReactNode }) {
  const [open, setOpen] = useState<{ request: FamilyRequest; decision: Decision }>();
  const decide = useCallback((request: FamilyRequest, decision: Decision) => setOpen({ request, decision }), []);
  return (
    <DecideContext.Provider value={decide}>
      {children}
      {open && <DecisionSheet {...open} onClose={() => setOpen(undefined)} />}
    </DecideContext.Provider>
  );
}

/** 웹에서 뒤로 가기를 누르면 앞 화면으로 가지 않고 창만 닫는다. 앱에서는 Modal의 onRequestClose가 한다. */
function useBackToClose(onBack: (() => void) | undefined) {
  const latest = useRef(onBack);
  latest.current = onBack;
  useEffect(() => {
    if (Platform.OS !== 'web') return;
    // 같은 주소를 한 번 더 쌓아서, 뒤로 가도 이 화면에 머문다
    const stack = () => window.history.pushState(window.history.state, '');
    let open = true;
    const onPop = (e: Event) => {
      e.stopImmediatePropagation(); // 라우터보다 먼저 받아서, 화면이 바뀌지 않게 한다
      if (open && !latest.current) return stack(); // 보내는 중에는 닫지 않는다
      window.removeEventListener('popstate', onPop, true);
      if (open) {
        open = false;
        latest.current?.();
      }
    };
    stack();
    window.addEventListener('popstate', onPop, true);
    return () => {
      if (!open) return;
      // 버튼으로 닫았으면 쌓아둔 주소를 거둔다. 이때 오는 popstate도 onPop이 받아서 버린다
      open = false;
      window.history.back();
    };
  }, []);
}

/** 승인과 반려는 되돌릴 수 없어 한 번 더 확인한다. 종류가 달라도 같은 창에서 결정한다. */
function DecisionSheet({ request, decision, onClose }: { request: FamilyRequest; decision: Decision; onClose: () => void }) {
  const { data, reload, isMyTurn } = useRequests();
  const me = useMe();
  const locked = useSession().status === 'locked';
  const toast = useToast();
  // 안드로이드 앱은 창에 자판이 뜨면 이 값에 자판 높이를 더한다. 창은 이미 줄었으므로 열릴 때의 값을 쓴다
  const [bottom] = useState(useSafeAreaInsets().bottom);
  const [comment, setComment] = useState('');
  const { busy, error, submit } = useSubmit();
  const close = busy ? undefined : onClose;
  useBackToClose(close);
  const approve = decision === 'APPROVED';
  const now = data?.find((r) => r.id === request.id) ?? request;
  const tooLate = !busy && !isMyTurn(now);
  const other = now.approvers.find((a) => a.decision === now.status && a.memberId !== me.id);

  const send = () => submit(async () => {
    try {
      await api.decide(request.id, decision, comment);
    } catch (e) {
      // 다른 사람이 먼저 결정했을 수 있다. 다시 읽으면 아래의 tooLate가 누가 결정했는지 알려준다
      await reload();
      throw e;
    }
    await reload();
    toast(approve ? '도장 꾹! 승인했어요' : '거절하고 이유를 전했어요', approve ? 'yay' : undefined);
    onClose();
  });

  const title = tooLate ? (now.status === 'WITHDRAWN' ? '거둔 요청이에요' : '먼저 결정됐어요') : approve ? '승인할까요?' : '왜 거절하는지 알려주세요';
  return (
    // 창은 화면 밖에 따로 떠서, 잠글 때 뒤의 화면과 함께 숨겨지지 않는다
    <Modal visible={!locked} transparent animationType="fade" aria-label={title} onRequestClose={close}>
      <KeyboardAvoidingView style={styles.area} behavior={Platform.OS === 'ios' ? 'padding' : undefined}>
        <ScrollView style={styles.sheet} keyboardShouldPersistTaps="handled"
          contentContainerStyle={{ padding: 20, gap: 16, paddingBottom: bottom + 20 }}>
          {/* 창이 열리면 첫 초점이 여기로 온다. 입력칸으로 바로 가면 폰의 자판이 올라와 무엇을 결정하는지 가린다 */}
          <View tabIndex={-1} style={styles.head}>
            <Text accessibilityRole="header" style={styles.title}>{title}</Text>
            <Text style={styles.what}>{request.requesterName} · {request.amount != null ? won(request.amount) : request.title}</Text>
            {!tooLate && <Sub>{caution(request.type, decision)}</Sub>}
          </View>
          {tooLate ? (
            <>
              <ErrorText>
                {now.status === 'WITHDRAWN' ? `그 사이 ${josa(now.requesterName, '이', '가')} 요청을 거뒀어요.` : now.status !== 'PENDING' && other
                  ? `그 사이 ${josa(other.name, '이', '가')} ${now.status === 'APPROVED' ? '승인' : '거절'}했어요. 내 결정은 저장되지 않았어요.`
                  : '이미 결정한 요청이에요.'}
              </ErrorText>
              <Button kind="plain" label="확인" onPress={onClose} />
            </>
          ) : (
            <>
              <Field label={approve ? '한마디 (안 적어도 돼요)' : '거절 이유'} value={comment} onChangeText={setComment} maxLength={500} />
              <Row>{quick(request.type, decision).map((q) => <Chip key={q} role="button" label={q} onPress={() => setComment(q)} />)}</Row>
              <ErrorText>{error}</ErrorText>
              <View style={{ flexDirection: 'row', gap: 10 }}>
                <Button kind="plain" label="취소" onPress={onClose} disabled={busy} />
                <Button kind={approve ? 'primary' : 'ink'} label={approve ? '승인 도장 찍기' : '거절하기'} onPress={send} busy={busy}
                  disabled={!approve && !comment.trim()} />
              </View>
            </>
          )}
        </ScrollView>
        <Pressable aria-hidden tabIndex={-1} style={styles.backdrop} onPress={close} />
      </KeyboardAvoidingView>
    </Modal>
  );
}

const styles = StyleSheet.create({
  area: { flex: 1, justifyContent: 'flex-end' },
  backdrop: { position: 'absolute', top: 0, right: 0, bottom: 0, left: 0, zIndex: -1, backgroundColor: 'rgba(43, 38, 32, 0.45)' },
  sheet: { flexGrow: 0, flexShrink: 1, width: '100%', maxWidth: PHONE, maxHeight: '100%', alignSelf: 'center', backgroundColor: colors.background, borderTopLeftRadius: 28, borderTopRightRadius: 28 },
  head: { gap: 4, outlineStyle: 'none' as never },
  what: { color: colors.ink, fontSize: 17, lineHeight: 25, fontWeight: '700' },
  title: { color: colors.ink, fontSize: 22, fontWeight: '800', letterSpacing: -0.4 },
});

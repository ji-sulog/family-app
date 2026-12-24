import { useState } from 'react';
import { KeyboardAvoidingView, Modal, Platform, Pressable, ScrollView, StyleSheet, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { api, type FamilyRequest } from '../api';
import { useSubmit } from '../hooks';
import { useRequests } from '../requests';
import { useSession } from '../session';
import { colors, PHONE } from '../theme';
import { useToast } from './Toast';
import { Button, Chip, ErrorText, Field, Row, Sub } from './ui';
import { Text } from './Text';

export type Decision = 'APPROVED' | 'REJECTED';

const quick = (type: FamilyRequest['type'], decision: Decision) => {
  if (type === 'ALLOWANCE') {
    return decision === 'APPROVED' ? ['잘 쓰고 와', '준비물 잘 챙겨가'] : ['조금 줄여서 다시 올려줘', '이번 달은 어려워', '저녁에 같이 얘기하자'];
  }
  return decision === 'APPROVED' ? ['좋은 생각이야', '같이 하자'] : ['저녁에 같이 얘기하자', '이유를 더 듣고 싶어'];
};

/** 승인과 반려는 되돌릴 수 없어 한 번 더 확인한다. 종류가 달라도 같은 창에서 결정한다. */
export function DecisionSheet({ request, decision, onClose }: {
  request: FamilyRequest;
  decision: Decision;
  onClose: () => void;
}) {
  const { reload } = useRequests();
  const locked = useSession().status === 'locked';
  const toast = useToast();
  const insets = useSafeAreaInsets();
  const [comment, setComment] = useState('');
  const { busy, error, submit } = useSubmit();
  const approve = decision === 'APPROVED';

  const send = () => submit(async () => {
    try {
      await api.decide(request.id, decision, comment);
    } catch (e) {
      // 다른 사람이 먼저 결정했을 수 있으니 뒤의 화면은 최신으로 바꿔둔다
      void reload();
      throw e;
    }
    await reload();
    toast(approve ? '도장 꾹! 승인했어요' : '반려하고 이유를 전했어요', approve ? 'yay' : undefined);
    onClose();
  });

  return (
    // 창은 화면 밖에 따로 떠서, 잠글 때 뒤의 화면과 함께 숨겨지지 않는다
    <Modal visible={!locked} transparent animationType="fade" onRequestClose={onClose}>
      <KeyboardAvoidingView style={{ flex: 1 }} behavior={Platform.OS === 'ios' ? 'padding' : undefined}>
        <Pressable accessibilityLabel="닫기" accessibilityRole="button" style={styles.backdrop} onPress={busy ? undefined : onClose} />
        <ScrollView style={styles.sheet} keyboardShouldPersistTaps="handled"
          contentContainerStyle={{ padding: 20, gap: 16, paddingBottom: insets.bottom + 20 }}>
          <View style={{ gap: 4 }}>
            <Text accessibilityRole="header" style={styles.title}>{approve ? '승인할까요?' : '왜 반려하는지 알려주세요'}</Text>
            <Sub>{request.requesterName} · {request.title} · 결정하면 바꿀 수 없어요</Sub>
          </View>
          <Field label={approve ? '한마디 (안 적어도 돼요)' : '반려 이유'} value={comment} onChangeText={setComment} maxLength={500} />
          <Row>{quick(request.type, decision).map((q) => <Chip key={q} role="button" label={q} onPress={() => setComment(q)} />)}</Row>
          <ErrorText>{error}</ErrorText>
          <View style={{ flexDirection: 'row', gap: 10 }}>
            <Button kind="plain" label="취소" onPress={onClose} disabled={busy} />
            <Button kind={approve ? 'primary' : 'ink'} label={approve ? '승인 도장 찍기' : '반려하기'} onPress={send} busy={busy}
              disabled={!approve && !comment.trim()} />
          </View>
        </ScrollView>
      </KeyboardAvoidingView>
    </Modal>
  );
}

const styles = StyleSheet.create({
  backdrop: { flex: 1, backgroundColor: 'rgba(43, 38, 32, 0.45)' },
  sheet: { flexGrow: 0, flexShrink: 1, width: '100%', maxWidth: PHONE, alignSelf: 'center', backgroundColor: colors.background, borderTopLeftRadius: 28, borderTopRightRadius: 28, marginTop: -28 },
  title: { color: colors.ink, fontSize: 22, fontWeight: '800', letterSpacing: -0.4 },
});

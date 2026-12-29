import { type ComponentRef, type ReactNode, useRef, useState } from 'react';
import { KeyboardAvoidingView, type LayoutChangeEvent, Modal, Platform, Pressable, ScrollView, StyleSheet, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { api, type HelperFound, type HelperItem } from '../api';
import { useBackToClose, useSubmit } from '../hooks';
import { useMe, useSession } from '../session';
import { colors, PHONE } from '../theme';
import { Dojangi } from './Dojangi';
import { ManualText } from './ManualText';
import { Text } from './Text';
import { Button, Chip, ErrorText, Field, IconButton, Row, Sub, TextLink } from './ui';

const SIZE = 60;
/** 버튼과 그 위아래의 틈 */
export const HELPER_SPACE = SIZE + 12;

const FIRST = {
  KEEPER: ['가족을 초대하려면 어떻게 해요?', '살림은 어디에 적어요?', '요청은 어떻게 승인해요?'],
  MEMBER: ['용돈은 어떻게 부탁해요?', '올린 요청을 취소할 수 있어요?', '숫자 4자리를 잊어버렸어요'],
};

/** found는 설명서에서 찾은 것, written은 실험실에서 AI가 쓴 답 */
type Turn = { question: string; found: HelperFound; written?: string };

/** 앱 사용법을 알려주는 도장이. 대화는 여기에만 있어서, 창을 닫아도 남고 앱을 새로 켜면 사라진다. */
export function Helper({ bottom, lab }: { bottom: number; lab: boolean }) {
  const [open, setOpen] = useState(false);
  const [turns, setTurns] = useState<Turn[]>([]);
  const [text, setText] = useState('');
  const [asking, setAsking] = useState<string>();
  const { busy, error, submit } = useSubmit();
  // AI는 오래 걸려서, 쓰는 동안에도 다른 것을 물을 수 있게 따로 센다
  const [writingAt, setWritingAt] = useState<number>();
  const writer = useSubmit(String(writingAt));

  const ask = (question: string) => submit(async () => {
    setAsking(question);
    setText('');
    try {
      const found = await api.searchHelper(question);
      setTurns((all) => [...all, { question, found }]);
    } catch (e) {
      setText((now) => now || question); // 다시 적지 않게 돌려놓는다
      throw e;
    } finally {
      setAsking(undefined);
    }
  });
  const openItem = (item: HelperItem) => setTurns((all) => [...all, { question: item.title, found: { danger: null, items: [item] } }]);
  const write = (at: number) => {
    if (writer.busy) return;
    setWritingAt(at);
    writer.submit(async () => {
      const { answer } = await api.writeHelper(turns[at].question);
      setTurns((all) => all.map((t, i) => (i === at ? { ...t, written: answer } : t)));
    });
  };

  return (
    <>
      <Pressable accessibilityRole="button" accessibilityLabel="도장이에게 사용법 물어보기" onPress={() => setOpen(true)}
        style={({ pressed }) => [styles.button, { bottom: bottom + 8 }, pressed && { transform: [{ scale: 0.95 }] }]}>
        <Dojangi mood="hello" size={46} />
      </Pressable>
      {open && (
        <Sheet {...{ turns, text, setText, asking, busy, error, ask }} onClose={() => setOpen(false)}>
          {(turn, at) => (
            <Answer {...turn} last={at === turns.length - 1} onOpen={openItem} lab={lab && !writer.busy ? () => write(at) : undefined}
              writing={writingAt === at && writer.busy} failure={writingAt === at ? writer.error : undefined} />
          )}
        </Sheet>
      )}
    </>
  );
}

function Sheet({ turns, text, setText, asking, busy, error, ask, onClose, children }: {
  turns: Turn[];
  text: string;
  setText: (text: string) => void;
  asking?: string;
  busy: boolean;
  error?: string;
  ask: (question: string) => void;
  onClose: () => void;
  children: (turn: Turn, at: number) => ReactNode;
}) {
  const me = useMe();
  const locked = useSession().status === 'locked';
  // 안드로이드 앱은 창에 자판이 뜨면 이 값에 자판 높이를 더한다. 창은 이미 줄었으므로 열릴 때의 값을 쓴다
  const [bottom] = useState(useSafeAreaInsets().bottom);
  const scroll = useRef<ComponentRef<typeof ScrollView>>(null);
  const top = useRef(0);
  const shown = useRef<string>(undefined);
  useBackToClose(onClose);
  const question = text.trim();
  const send = () => { if (question && !busy) ask(question); };
  // 항목이 길어서, 끝이 아니라 새로 물은 말이 맨 위에 오게 한다. 같은 자리에서 AI의 답이 늘어날 때는 움직이지 않는다
  const newest = `${turns.length} ${asking ?? ''}`;
  const show = (e: LayoutChangeEvent) => {
    if (shown.current === newest) return;
    shown.current = newest;
    scroll.current?.scrollTo({ y: top.current + e.nativeEvent.layout.y - 12, animated: true });
  };

  return (
    // 창은 화면 밖에 따로 떠서, 잠글 때 뒤의 화면과 함께 숨겨지지 않는다
    <Modal visible={!locked} transparent animationType="fade" aria-label="도장이에게 물어보기" onRequestClose={onClose}>
      <KeyboardAvoidingView style={styles.area} behavior={Platform.OS === 'ios' ? 'padding' : undefined}>
        <View style={styles.sheet}>
          <View tabIndex={-1} style={styles.head}>
            <Text accessibilityRole="header" style={styles.title}>도장이에게 물어보기</Text>
            <IconButton icon="close" label="닫기" onPress={onClose} />
          </View>
          <View style={styles.notice}>
            <Sub>사용 설명서에서 찾아 그대로 보여드려요. 물어본 말은 저장하지 않아요.</Sub>
          </View>
          <ScrollView ref={scroll} style={{ flex: 1 }} keyboardShouldPersistTaps="handled" contentContainerStyle={styles.talk}>
            <Bubble>앱을 쓰는 방법을 알려드려요. 무엇이 궁금하세요?</Bubble>
            {!turns.length && !asking && <Row>{FIRST[me.role].map((q) => <Chip key={q} role="button" label={q} onPress={() => ask(q)} />)}</Row>}
            <View aria-live="polite" style={{ gap: 20 }} onLayout={(e) => { top.current = e.nativeEvent.layout.y; }}>
              {turns.map((turn, i) => (
                <View key={i} style={{ gap: 12 }} onLayout={i === turns.length - 1 && !asking ? show : undefined}>
                  <Bubble mine>{turn.question}</Bubble>
                  {children(turn, i)}
                </View>
              ))}
              {asking && (
                <View style={{ gap: 12 }} onLayout={show}>
                  <Bubble mine>{asking}</Bubble>
                  <Bubble>설명서를 찾아보고 있어요…</Bubble>
                </View>
              )}
            </View>
          </ScrollView>
          <View style={[styles.foot, { paddingBottom: bottom + 12 }]}>
            <ErrorText>{error}</ErrorText>
            <Field label="궁금한 것" value={text} onChangeText={setText} maxLength={500} returnKeyType="send" submitBehavior="submit" onSubmitEditing={send} />
            <Button label="물어보기" onPress={send} busy={busy} disabled={!question} />
          </View>
        </View>
        <Pressable aria-hidden tabIndex={-1} style={styles.backdrop} onPress={onClose} />
      </KeyboardAvoidingView>
    </Modal>
  );
}

function Answer({ found: { danger, items }, written, last, onOpen, lab, writing, failure }: Turn & {
  last: boolean;
  onOpen: (item: HelperItem) => void;
  /** 실험실이 꺼져 있거나 다른 답을 쓰고 있으면 없다 */
  lab?: () => void;
  writing: boolean;
  failure?: string;
}) {
  const me = useMe();
  // 위험하다는 말에는 안내만 펼친다. "사라지고 싶어"에 탈퇴하는 법이 이어지면 안 된다. 잘못 걸린 질문일 수 있어 제목은 남긴다
  const item = danger ? undefined : items[0];
  const others = danger ? items : items.slice(1);
  return (
    <>
      {danger && <Bubble strong>{danger}</Bubble>}
      {!item && !danger && (
        <>
          <Bubble>설명서에서 맞는 내용을 찾지 못했어요. "요청 취소"처럼 하고 싶은 일을 짧게 적어보세요.</Bubble>
          {/* 위험하다는 말을 낱말로 찾아서 놓칠 수 있다. 놓친 말은 대개 여기로 온다 */}
          <Sub>힘들거나 무서운 일이 있으면 청소년 상담 1388, 위급하면 112, 죽고 싶은 마음이 들면 109로 전화하세요.</Sub>
        </>
      )}
      {item && (
        <View style={[styles.bubble, styles.wide]}>
          <Text accessibilityRole="header" style={styles.itemTitle}>{item.title}</Text>
          {item.only && item.only !== me.role && (
            <Sub>{item.only === 'KEEPER' ? '살림지기만 할 수 있는 일이에요. 살림지기에게 부탁해보세요.' : '구성원에게만 해당하는 내용이에요.'}</Sub>
          )}
          <ManualText>{item.body}</ManualText>
        </View>
      )}
      {item && (written || writing) && (
        <View style={[styles.bubble, styles.wide, styles.lab]}>
          <Text style={styles.labTitle}>[실험실] AI가 쓴 답</Text>
          <Text selectable style={styles.words}>{written ?? '답을 쓰고 있어요. 1분쯤 걸릴 수 있어요…'}</Text>
          <Sub>시험 중인 기능이라 틀릴 수 있어요. 위의 설명서가 맞아요.</Sub>
        </View>
      )}
      <ErrorText>{failure}</ErrorText>
      {item && !written && lab && <TextLink label="[실험실] AI가 쓴 답도 보기" onPress={lab} />}
      {last && others.length > 0 && (
        <View style={{ gap: 8 }}>
          <Sub>{danger ? '앱 쓰는 법을 물었다면 여기를 눌러보세요.' : '찾던 내용이 아니면 이것도 보세요.'}</Sub>
          <Row>{others.map((o) => <Chip key={o.title} role="button" label={o.title} onPress={() => onOpen(o)} />)}</Row>
        </View>
      )}
    </>
  );
}

const Bubble = ({ mine, strong, children }: { mine?: boolean; strong?: boolean; children: string }) => (
  <View style={[styles.bubble, mine && styles.mine, strong && styles.strong]}>
    <Text selectable style={styles.words}>{children}</Text>
  </View>
);

const styles = StyleSheet.create({
  button: { position: 'absolute', right: 16, width: SIZE, height: SIZE, borderRadius: SIZE / 2, alignItems: 'center', justifyContent: 'center', backgroundColor: colors.card, borderWidth: 1.5, borderColor: colors.line, boxShadow: '0 3px 10px rgba(43, 38, 32, 0.18)' },
  area: { flex: 1, justifyContent: 'flex-end' },
  backdrop: { position: 'absolute', top: 0, right: 0, bottom: 0, left: 0, zIndex: -1, backgroundColor: 'rgba(43, 38, 32, 0.45)' },
  sheet: { width: '100%', maxWidth: PHONE, height: '88%', alignSelf: 'center', backgroundColor: colors.background, borderTopLeftRadius: 28, borderTopRightRadius: 28 },
  head: { flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between', paddingLeft: 20, paddingRight: 8, paddingTop: 12, outlineStyle: 'none' as never },
  title: { flexShrink: 1, color: colors.ink, fontSize: 20, fontWeight: '800', letterSpacing: -0.4 },
  notice: { paddingHorizontal: 20, paddingBottom: 12, borderBottomWidth: 1, borderColor: colors.line },
  talk: { padding: 20, gap: 12 },
  bubble: { alignSelf: 'flex-start', maxWidth: '88%', paddingHorizontal: 16, paddingVertical: 11, borderRadius: 20, borderBottomLeftRadius: 6, backgroundColor: colors.card, borderWidth: 1, borderColor: colors.line },
  mine: { alignSelf: 'flex-end', borderBottomLeftRadius: 20, borderBottomRightRadius: 6, backgroundColor: colors.sand, borderColor: colors.sand },
  wide: { alignSelf: 'stretch', maxWidth: '100%', gap: 8, paddingVertical: 14 },
  strong: { borderWidth: 2, borderColor: colors.error },
  lab: { borderStyle: 'dashed', borderColor: colors.field, backgroundColor: colors.background },
  itemTitle: { color: colors.ink, fontSize: 17, lineHeight: 25, fontWeight: '700' },
  labTitle: { color: colors.sub, fontSize: 14, fontWeight: '700' },
  words: { color: colors.ink, fontSize: 16, lineHeight: 24 },
  foot: { gap: 10, paddingHorizontal: 20, paddingTop: 12, backgroundColor: colors.card, borderTopWidth: 1, borderColor: colors.line },
});

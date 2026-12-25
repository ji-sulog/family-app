import { randomUUID } from 'expo-crypto';
import { ImageManipulator, SaveFormat } from 'expo-image-manipulator';
import { launchImageLibraryAsync } from 'expo-image-picker';
import { useRouter } from 'expo-router';
import { Image, Platform, StyleSheet, View } from 'react-native';
import { api } from '../../../api';
import { useToast } from '../../../components/Toast';
import { Button, Field, Screen } from '../../../components/ui';
import { DraftForm, RestoredNote, useDiscardDraft, useDraft } from '../../../drafts';
import { useMoveIfHere, useSubmit } from '../../../hooks';
import { colors } from '../../../theme';

/** 긴 쪽이 아니라 넓이로 줄인다. 긴 쪽으로 줄이면 세로로 긴 캡처의 글씨가 뭉개진다. */
const MAX_PIXELS = 1600 * 1600;
const MAX_CAPTION = 200;

type Picked = { jpeg: string };

/** 고르지 않고 닫으면 undefined. 줄여서 JPEG로 바꾼다. 아이폰의 HEIC도 JPEG가 된다. */
async function pick(): Promise<Picked | undefined> {
  const [asset] = (await launchImageLibraryAsync({ mediaTypes: ['images'] })).assets ?? [];
  if (!asset) return undefined;
  try {
    const image = ImageManipulator.manipulate(asset.uri);
    const scale = Math.min(1, Math.sqrt(MAX_PIXELS / (asset.width * asset.height)));
    const size = { width: Math.max(1, Math.round(asset.width * scale)), height: Math.max(1, Math.round(asset.height * scale)) };
    if (scale < 1) image.resize(size);
    // JPEG에는 투명이 없어서 그대로 두면 검게 바뀐다. 흰 바탕을 깐다
    // shortcut: 이 기능은 웹에만 있다. 앱에서도 투명한 그림을 자주 올리면 서버가 PNG를 받아 흰 바탕에 그리게 한다
    if (Platform.OS === 'web') image.extent({ ...size, backgroundColor: '#FFFFFF' });
    const { base64 } = await (await image.renderAsync()).saveAsync({ base64: true, compress: 0.8, format: SaveFormat.JPEG });
    return { jpeg: base64! };
  } catch {
    throw new Error('이 사진은 읽을 수 없어요. 다른 사진을 골라주세요.');
  }
}

export default function NewPhoto() {
  return <DraftForm name="photo"><Form /></DraftForm>;
}

function Form() {
  const router = useRouter();
  const toast = useToast();
  const discard = useDiscardDraft();
  // 답을 못 받고 나갔다가 와서 다시 올려도 같은 사진이게 고른 사진과 함께 남긴다
  const [savedKey, saveKey] = useDraft<string | null>('idempotencyKey', null);
  const [picked, setPicked] = useDraft<Picked | undefined>('picked', undefined);
  const [caption, setCaption] = useDraft('caption', '');
  const { busy, error, submit } = useSubmit();
  const picking = useSubmit();
  const moveIfHere = useMoveIfHere();

  const choose = () => picking.submit(async () => {
    const next = await pick();
    if (!next) return;
    setPicked(next);
    // 앞 사진이 올라갔는데 답만 못 받았을 수 있다. 같은 키로 보내면 새 사진 대신 앞 사진이 돌아온다
    saveKey(null);
  });
  const upload = () => submit(async () => {
    const idempotencyKey = savedKey ?? randomUUID();
    saveKey(idempotencyKey);
    const sent = await api.uploadPhoto({ idempotencyKey, caption: caption.trim(), jpeg: picked!.jpeg });
    discard();
    toast(sent.caption === caption.trim() ? '가족에게 보여줬어요' : '앞서 이미 올라갔어요. 한마디는 처음 적은 대로예요', 'yay');
    moveIfHere(() => router.replace('/photos'));
  });

  return (
    <Screen title="사진 올리기" sub="올린 사진은 우리 가족 모두가 봐요." back="/photos"
      footer={<Button label="올리기" onPress={upload} busy={busy} disabled={!picked || picking.busy} />}
      note={picked ? '찍은 곳의 위치는 지우고 올려요.' : '사진을 골라주세요.'} error={error ?? picking.error}>
      <RestoredNote />
      {picked && (
        <Image source={{ uri: `data:image/jpeg;base64,${picked.jpeg}` }} accessibilityLabel="고른 사진"
          resizeMode="contain" style={styles.preview} />
      )}
      <View style={{ flexDirection: 'row' }}>
        <Button kind="plain" icon="image-outline" label={picked ? '다른 사진 고르기' : '사진 고르기'} busy={picking.busy} disabled={busy} onPress={choose} />
      </View>
      <Field label="한마디 (안 적어도 돼요)" value={caption} onChangeText={setCaption} maxLength={MAX_CAPTION} multiline
        placeholder="바다에서 조개를 주웠어요" />
    </Screen>
  );
}

const styles = StyleSheet.create({
  // 세로로 긴 사진도 한마디 칸을 화면 밖으로 밀어내지 않게 한다
  preview: { width: '100%', height: 280, borderRadius: 18, backgroundColor: colors.sand },
});

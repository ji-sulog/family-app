import Ionicons from '@expo/vector-icons/Ionicons';
import { useRouter } from 'expo-router';
import { ActivityIndicator, Image, Pressable, type StyleProp, StyleSheet, View, type ViewStyle } from 'react-native';
import { api, type Photo } from '../api';
import { day, josa } from '../format';
import { useLoad } from '../hooks';
import { colors } from '../theme';

/** 그림을 보지 못하는 사람에게 읽어줄 말. 예: 지우가 올린 사진, 12월 25일, 바다에서 */
export const describe = (p: Photo) => [`${josa(p.uploaderName, '이', '가')} 올린 사진`, day(new Date(p.uploadedAt)), p.caption].filter(Boolean).join(', ');

export function PhotoImage({ photo, size, style }: { photo: Photo; size: 'FULL' | 'THUMB'; style?: StyleProp<ViewStyle> }) {
  const { data: uri, error } = useLoad(() => api.photoImage(photo.id, size));
  return (
    <View style={[styles.frame, style]}>
      {uri ? <Image source={{ uri }} accessibilityLabel={describe(photo)} resizeMode="cover" style={StyleSheet.absoluteFill} />
        : error ? <Ionicons name="image-outline" size={28} color={colors.sub} accessibilityLabel="사진을 불러오지 못했어요" />
          : <ActivityIndicator color={colors.sub} />}
    </View>
  );
}

/** 누르면 크게 보는 작은 사진 */
export function PhotoThumb({ photo, style }: { photo: Photo; style?: StyleProp<ViewStyle> }) {
  const router = useRouter();
  return (
    <Pressable accessibilityRole="link" accessibilityLabel={describe(photo)} onPress={() => router.push(`/photo/${photo.id}`)}
      style={({ pressed }) => [style, pressed && { opacity: 0.6 }]}>
      <PhotoImage photo={photo} size="THUMB" style={{ aspectRatio: 1 }} />
    </Pressable>
  );
}

const styles = StyleSheet.create({
  frame: { width: '100%', borderRadius: 18, overflow: 'hidden', alignItems: 'center', justifyContent: 'center', backgroundColor: colors.sand },
});

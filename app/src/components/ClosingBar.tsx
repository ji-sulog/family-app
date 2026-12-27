import Ionicons from '@expo/vector-icons/Ionicons';
import { useRouter } from 'expo-router';
import { Pressable, StyleSheet, View } from 'react-native';
import { dateTime } from '../format';
import { useRequests } from '../requests';
import { colors } from '../theme';
import { Text } from './Text';

const DAY_MS = 24 * 60 * 60 * 1000;

/** 우리 집을 지우기로 했으면 지울 때까지 모든 화면 위에 떠 있는 경고. 닫을 수 없고, 탈퇴를 취소해야 사라진다. */
export function ClosingBar() {
  const router = useRouter();
  const { closesAt } = useRequests();
  if (!closesAt) return null;
  const days = Math.max(0, Math.ceil((Date.parse(closesAt) - Date.now()) / DAY_MS));
  return (
    <Pressable accessibilityRole="button" accessibilityHint="자세히 보고 취소할 수 있는 화면으로 가요" onPress={() => router.navigate('/leave')} style={styles.bar}>
      <Ionicons name="warning" size={22} color={colors.card} />
      <View style={{ flex: 1 }}>
        <Text style={styles.title}>우리 집 탈퇴 예정 · {days}일 남음</Text>
        <Text style={styles.text}>{dateTime(closesAt)}에 모든 기록이 지워져요</Text>
      </View>
      <Ionicons name="chevron-forward" size={18} color={colors.card} />
    </Pressable>
  );
}

const styles = StyleSheet.create({
  bar: { flexDirection: 'row', alignItems: 'center', gap: 10, paddingHorizontal: 16, paddingVertical: 8, backgroundColor: colors.error },
  title: { color: colors.card, fontSize: 15, fontWeight: '700' },
  text: { color: colors.card, fontSize: 13 },
});

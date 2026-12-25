import Ionicons from '@expo/vector-icons/Ionicons';
import { Tabs } from 'expo-router';
import type { ColorValue } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import type { IconName } from '../../../components/ui';
import { useUnreadLetters } from '../../../letters';
import { useRequests } from '../../../requests';
import { colors } from '../../../theme';

const icon = (name: string) => ({ focused, color }: { focused: boolean; color: ColorValue }) =>
  <Ionicons name={(focused ? name : `${name}-outline`) as IconName} size={24} color={color as string} />;

export default function TabsLayout() {
  const { mine } = useRequests();
  const { unread } = useUnreadLetters();
  const { bottom } = useSafeAreaInsets();
  return (
    <Tabs
      screenOptions={{
        headerShown: false,
        tabBarActiveTintColor: colors.ink,
        tabBarInactiveTintColor: colors.sub,
        tabBarLabelStyle: { fontSize: 12, fontFamily: 'SeedBold' },
        tabBarLabelPosition: 'below-icon',
        tabBarStyle: { height: 62 + bottom, paddingTop: 4, backgroundColor: colors.card, borderTopColor: colors.line },
        tabBarBadgeStyle: { backgroundColor: colors.seal, color: '#FFFFFF', fontFamily: 'SeedBold' },
      }}
    >
      <Tabs.Screen name="index" options={{ title: '홈', tabBarIcon: icon('home') }} />
      <Tabs.Screen name="requests" options={{ title: '요청함', tabBarIcon: icon('file-tray-full'), tabBarBadge: mine.length || undefined }} />
      <Tabs.Screen name="spending" options={{ title: '살림', tabBarIcon: icon('receipt') }} />
      <Tabs.Screen name="letters" options={{ title: '편지', tabBarIcon: icon('mail'), tabBarBadge: unread?.count || undefined }} />
      <Tabs.Screen name="family" options={{ title: '가족', tabBarIcon: icon('people') }} />
    </Tabs>
  );
}

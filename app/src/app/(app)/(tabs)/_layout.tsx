import Ionicons from '@expo/vector-icons/Ionicons';
import { Tabs } from 'expo-router';
import { type ColorValue, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { api } from '../../../api';
import { Helper, HELPER_SPACE } from '../../../components/Helper';
import { FloatingSpace, type IconName } from '../../../components/ui';
import { useLoad } from '../../../hooks';
import { useUnreadLetters } from '../../../letters';
import { useRequests } from '../../../requests';
import { colors } from '../../../theme';

const TAB_BAR = 62;

const icon = (name: string) => ({ focused, color }: { focused: boolean; color: ColorValue }) =>
  <Ionicons name={(focused ? name : `${name}-outline`) as IconName} size={24} color={color as string} />;

export default function TabsLayout() {
  const { mine } = useRequests();
  const { unread } = useUnreadLetters();
  const { bottom } = useSafeAreaInsets();
  const { data: helper } = useLoad(api.helper);
  return (
    <FloatingSpace.Provider value={helper?.on ? HELPER_SPACE : 0}>
      <View style={{ flex: 1 }}>
        <Tabs
          screenOptions={{
            headerShown: false,
            tabBarActiveTintColor: colors.ink,
            tabBarInactiveTintColor: colors.sub,
            tabBarLabelStyle: { fontSize: 12, fontFamily: 'SeedBold' },
            // 다섯 칸에 다 들어가야 해서 폰의 글자를 키워도 탭 이름과 숫자는 그대로 둔다
            tabBarAllowFontScaling: false,
            tabBarLabelPosition: 'below-icon',
            tabBarStyle: { height: TAB_BAR + bottom, paddingTop: 4, backgroundColor: colors.card, borderTopColor: colors.line },
            tabBarBadgeStyle: { backgroundColor: colors.seal, color: '#FFFFFF', fontFamily: 'SeedBold' },
          }}
        >
          <Tabs.Screen name="index" options={{ title: '홈', tabBarAccessibilityLabel: '홈', tabBarIcon: icon('home') }} />
          <Tabs.Screen name="requests" options={{ title: '요청함', tabBarAccessibilityLabel: mine.length ? `요청함, 내 차례 ${mine.length}건` : '요청함', tabBarIcon: icon('file-tray-full'), tabBarBadge: mine.length || undefined }} />
          <Tabs.Screen name="spending" options={{ title: '살림', tabBarAccessibilityLabel: '살림', tabBarIcon: icon('receipt') }} />
          <Tabs.Screen name="letters" options={{ title: '편지', tabBarAccessibilityLabel: unread?.count ? `편지, 안 읽음 ${unread.count}통` : '편지', tabBarIcon: icon('mail'), tabBarBadge: unread?.count || undefined }} />
          <Tabs.Screen name="family" options={{ title: '가족', tabBarAccessibilityLabel: '가족', tabBarIcon: icon('people') }} />
        </Tabs>
        {helper?.on && <Helper bottom={TAB_BAR + bottom} lab={helper.lab} />}
      </View>
    </FloatingSpace.Provider>
  );
}

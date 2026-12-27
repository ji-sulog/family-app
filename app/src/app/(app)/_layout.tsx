import { Stack } from 'expo-router';
import { View } from 'react-native';
import { ClosingBar } from '../../components/ClosingBar';
import { DecisionProvider } from '../../components/DecisionSheet';
import { DraftsProvider } from '../../drafts';
import { UnreadLettersProvider } from '../../letters';
import { usePushSync } from '../../push';
import { RequestsProvider } from '../../requests';
import { useMe } from '../../session';
import { colors } from '../../theme';

export const unstable_settings = { anchor: '(tabs)' };

export default function AppLayout() {
  const me = useMe();
  usePushSync();
  return (
    // 사람이 바뀌면 앞사람의 화면과 데이터가 남지 않게 통째로 새로 만든다
    <DraftsProvider key={me.id}>
      <RequestsProvider>
        <DecisionProvider>
          <UnreadLettersProvider>
            <ClosingBar />
            <View style={{ flex: 1 }}>
              <Stack screenOptions={{ headerShown: false, contentStyle: { backgroundColor: colors.background }, title: '우리 집 살림' }} />
            </View>
          </UnreadLettersProvider>
        </DecisionProvider>
      </RequestsProvider>
    </DraftsProvider>
  );
}

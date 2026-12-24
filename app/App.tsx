import { StatusBar } from 'expo-status-bar';
import { useMemo, useState } from 'react';
import { ScrollView, StyleSheet, View } from 'react-native';
import { SafeAreaProvider, SafeAreaView } from 'react-native-safe-area-context';
import { createApi, type FamilyRequest, type Spending } from './src/api';
import { thisMonth } from './src/format';
import { AllowanceForm } from './src/screens/AllowanceForm';
import { AgendaForm } from './src/screens/AgendaForm';
import { RequestList } from './src/screens/RequestList';
import { SpendingForm } from './src/screens/SpendingForm';
import { SpendingScreen } from './src/screens/SpendingScreen';
import { VisibilityForm } from './src/screens/VisibilityForm';
import { VisibilitySettings } from './src/screens/VisibilitySettings';
import { SessionContext, useLoad, useSession } from './src/session';
import { Button, Chip, colors, ErrorText, Label, Row, Sub } from './src/ui';

export default function App() {
  const [memberId, setMemberId] = useState(3); // 예시 가족의 민준
  return (
    <SafeAreaProvider>
      <StatusBar style="dark" />
      <SafeAreaView style={styles.page}>
        <View style={styles.phone}>
          {/* 사람을 바꾸면 화면 상태가 섞이지 않게 통째로 새로 만든다 */}
          {__DEV__
            ? <Home key={memberId} memberId={memberId} onSwitch={setMemberId} />
            : <Sub>로그인이 아직 없어서 개발용으로만 쓸 수 있어요.</Sub>}
        </View>
      </SafeAreaView>
    </SafeAreaProvider>
  );
}

function Home({ memberId, onSwitch }: { memberId: number; onSwitch: (id: number) => void }) {
  const api = useMemo(() => createApi(memberId), [memberId]);
  const { data: family, error, reload } = useLoad(api.members);
  const me = family?.find((m) => m.id === memberId);

  if (!family || !me) {
    return (
      <View style={styles.content}>
        {error ? <><ErrorText>{error}</ErrorText><Button label="다시 시도" onPress={reload} /></> : <Sub>불러오는 중이에요.</Sub>}
      </View>
    );
  }
  return (
    <SessionContext.Provider value={{ me, family, api }}>
      {__DEV__ && (
        <View style={styles.switcher}>
          <Label>개발용: 누구로 볼까요?</Label>
          <Row>{family.map((m) => <Chip key={m.id} label={m.name} selected={m.id === me.id} onPress={() => onSwitch(m.id)} />)}</Row>
        </View>
      )}
      <Screens />
    </SessionContext.Provider>
  );
}

type Screen =
  | { name: 'requests' | 'spending' | 'visibilitySettings' }
  | { name: 'spendingForm'; spending: Spending }
  | { name: 'allowance' | 'visibility' | 'agenda'; previous?: FamilyRequest };

const FORM = { ALLOWANCE: 'allowance', VISIBILITY: 'visibility', AGENDA: 'agenda' } as const;

function Screens() {
  const { me } = useSession();
  const [screen, setScreen] = useState<Screen>({ name: 'requests' });
  const [month, setMonth] = useState(thisMonth);
  const goSpending = () => setScreen({ name: 'spending' });
  const goRequests = () => setScreen({ name: 'requests' });

  return (
    <ScrollView contentContainerStyle={styles.content} keyboardShouldPersistTaps="handled">
      {(screen.name === 'requests' || screen.name === 'spending') && (
        <Row>
          <Chip role="tab" label="요청함" selected={screen.name === 'requests'} onPress={goRequests} />
          <Chip role="tab" label="우리 집 살림" selected={screen.name === 'spending'} onPress={goSpending} />
        </Row>
      )}
      {screen.name === 'spending' && (
        <SpendingScreen key={month} month={month} onMonth={setMonth}
          onEdit={(spending) => setScreen({ name: 'spendingForm', spending })}
          onVisibility={() => setScreen(me.role === 'PARENT' ? { name: 'visibilitySettings' } : { name: 'visibility' })} />
      )}
      {screen.name === 'spendingForm' && (
        <SpendingForm spending={screen.spending} onDone={goSpending} onCancel={goSpending} />
      )}
      {screen.name === 'requests' && (
        <>
          <Row>
            {me.role === 'CHILD' && <Button label="용돈 요청하기" onPress={() => setScreen({ name: 'allowance' })} />}
            <Button label="의제 올리기" onPress={() => setScreen({ name: 'agenda' })} />
          </Row>
          <RequestList onRetry={(previous) => setScreen({ name: FORM[previous.type], previous })} />
        </>
      )}
      {screen.name === 'allowance' && (
        <AllowanceForm previous={screen.previous} onDone={goRequests} onCancel={goRequests} />
      )}
      {screen.name === 'visibilitySettings' && <VisibilitySettings onDone={goSpending} />}
      {screen.name === 'visibility' && (
        <VisibilityForm previous={screen.previous} onDone={goRequests} onCancel={goSpending} />
      )}
      {screen.name === 'agenda' && (
        <AgendaForm previous={screen.previous} onDone={goRequests} onCancel={goRequests} />
      )}
    </ScrollView>
  );
}

const styles = StyleSheet.create({
  page: { flex: 1, backgroundColor: colors.yellowSoft },
  phone: { flex: 1, width: '100%', maxWidth: 430, alignSelf: 'center', backgroundColor: colors.background },
  switcher: { padding: 12, gap: 8, borderBottomWidth: 1, borderColor: colors.line, backgroundColor: colors.yellowSoft },
  content: { padding: 16, gap: 14 },
});

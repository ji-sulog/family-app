import { useEffect, useRef } from 'react';
import { AccessibilityInfo, Animated, Platform, StyleSheet, View } from 'react-native';
import type { FamilyRequest } from '../api';
import { stampDate } from '../format';
import { colors } from '../theme';
import { Text } from './Text';

const CELL = 82;
const JUST_NOW_MS = 10_000;

/** 결재 도장. 승인은 둥근 인주 도장, 반려는 네모난 먹색 도장이라 색을 구분하지 못해도 모양과 글자로 안다. */
export function Stamp({ decision, at, size = 58 }: { decision: 'APPROVED' | 'REJECTED'; at?: string | null; size?: number }) {
  const approved = decision === 'APPROVED';
  const color = approved ? colors.seal : colors.reject;
  const scale = useRef(new Animated.Value(1)).current;

  // 방금 찍힌 도장만 내려찍는다
  useEffect(() => {
    if (!at || Date.now() - new Date(at).getTime() > JUST_NOW_MS) return;
    void AccessibilityInfo.isReduceMotionEnabled().then((reduced) => {
      if (reduced) return;
      scale.setValue(1.7);
      Animated.spring(scale, { toValue: 1, friction: 6, tension: 140, useNativeDriver: Platform.OS !== 'web' }).start();
    });
  }, [at, scale]);

  return (
    <Animated.View
      style={[
        styles.stamp,
        { width: size, height: size, borderColor: color, borderRadius: approved ? size / 2 : 9 },
        { transform: [{ rotate: approved ? '-10deg' : '6deg' }, { scale }] },
      ]}
    >
      {/* 도장 크기가 정해져 있어서 글자만 커지면 넘친다 */}
      <Text maxFontSizeMultiplier={1} style={{ color, fontWeight: '900', fontSize: size * 0.29, lineHeight: size * 0.36 }}>{approved ? '승인' : '거절'}</Text>
      {at && size > 50 && <Text maxFontSizeMultiplier={1} style={{ color, fontWeight: '700', fontSize: 11, lineHeight: 13 }}>{stampDate(at)}</Text>}
    </Animated.View>
  );
}

/** 종이 결재 서류의 결재란. 누가 올렸고 누가 결정했는지 한눈에 보인다. */
export function ApprovalBox({ request: r }: { request: FamilyRequest }) {
  return (
    // 다섯 칸부터는 네 칸씩 줄을 바꾼다
    <View style={[styles.box, { width: Math.min(r.approvers.length + 1, 4) * CELL + 1.5 }]}>
      <Cell name={r.requesterName} head="올림" label={`${r.requesterName} 올림`}>
        <Text style={styles.date}>{stampDate(r.createdAt)}</Text>
      </Cell>
      {r.approvers.map((a) => {
        const state = a.decision === 'APPROVED' ? '승인' : a.decision === 'REJECTED' ? '거절' : r.status === 'PENDING' ? '기다리는 중' : '결정 안 함';
        return (
          <Cell key={a.memberId} name={a.name} head="결정" label={`${a.name} ${state}`}>
            {a.decision ? <Stamp decision={a.decision} at={a.decidedAt} />
              : r.status === 'PENDING' ? <Text style={styles.wait}>대기</Text>
                // 다른 사람이 결정해서 비워둔 칸은 종이 결재처럼 빗금을 긋는다
                : <View style={styles.slash} />}
          </Cell>
        );
      })}
    </View>
  );
}

function Cell({ head, name, label, children }: { head: string; name: string; label: string; children: React.ReactNode }) {
  return (
    <View accessible accessibilityLabel={label} style={styles.cell}>
      <View style={styles.cellHead}>
        <Text style={styles.headText}>{head}</Text>
        <Text style={styles.name} numberOfLines={1}>{name}</Text>
      </View>
      <View style={styles.cellBody}>{children}</View>
    </View>
  );
}

const styles = StyleSheet.create({
  stamp: { borderWidth: 2.5, alignItems: 'center', justifyContent: 'center' },
  // 칸마다 오른쪽과 아래에만 선을 그어 겹치지 않게 한다. 줄이 바뀌어도 표 모양이 유지된다.
  box: { flexDirection: 'row', flexWrap: 'wrap', alignSelf: 'flex-start', borderTopWidth: 1.5, borderLeftWidth: 1.5, borderColor: colors.ink, backgroundColor: colors.card },
  cell: { width: CELL, borderRightWidth: 1.5, borderBottomWidth: 1.5, borderColor: colors.ink },
  cellHead: { alignItems: 'center', paddingVertical: 5, paddingHorizontal: 4, borderBottomWidth: 1, borderColor: colors.ink, backgroundColor: colors.sand },
  headText: { color: colors.sub, fontSize: 11, lineHeight: 14 },
  name: { color: colors.ink, fontSize: 14, lineHeight: 18, fontWeight: '700' },
  cellBody: { height: 72, alignItems: 'center', justifyContent: 'center', overflow: 'hidden' },
  date: { color: colors.ink, fontSize: 16, fontWeight: '700' },
  wait: { color: colors.sub, fontSize: 14 },
  slash: { width: 104, height: 1.5, backgroundColor: colors.sub, transform: [{ rotate: '-41deg' }] },
});

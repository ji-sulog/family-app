import { StyleSheet, Text as NativeText, type TextProps } from 'react-native';

/** 앱의 모든 글자. 안드로이드는 직접 넣은 글꼴에 fontWeight가 먹지 않아서, 굵기를 글꼴 이름으로 바꿔준다. 아이폰은 낱말 중간에서 줄을 바꾸지 않게 한다. */
export function Text({ style, ...props }: TextProps) {
  const { fontWeight, ...rest } = StyleSheet.flatten(style) ?? {};
  return <NativeText lineBreakStrategyIOS="hangul-word" {...props} style={[rest, { fontFamily: fontWeight ? 'SeedBold' : 'Seed' }]} />;
}

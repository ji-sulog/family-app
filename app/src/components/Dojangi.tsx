import { Image } from 'react-native';

const MOODS = {
  hello: require('../../assets/dojangi/hello.png'),
  rest: require('../../assets/dojangi/rest.png'),
  yay: require('../../assets/dojangi/yay.png'),
  oops: require('../../assets/dojangi/oops.png'),
};

export type Mood = keyof typeof MOODS;

/** 우리 집 도장 "도장이". 옆에 늘 같은 뜻의 글이 있어 화면 읽기에서는 건너뛴다. 원본은 assets/dojangi의 svg다. */
export function Dojangi({ mood, size = 96 }: { mood: Mood; size?: number }) {
  return <Image source={MOODS[mood]} accessible={false} aria-hidden style={{ width: size, height: size }} />;
}

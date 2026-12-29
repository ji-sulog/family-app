/** 데모로 묶을 때만 있다. import로 가져오면 실제 배포판에도 들어가므로, DevSwitcher처럼 묶을 때 파일째 빠지게 한다. */
export const demo = process.env.EXPO_PUBLIC_DEMO
  ? (require('./components/Demo') as typeof import('./components/Demo'))
  : null;

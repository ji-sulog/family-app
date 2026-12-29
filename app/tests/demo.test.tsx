import { fireEvent, renderRouter, screen } from 'expo-router/testing-library';
import type * as DemoModule from '../src/components/Demo';
import { Refusal, Server, 민준, 엄마 } from './server';

// 실제로 묶을 때는 EXPO_PUBLIC_DEMO로 정해진다
let mockDemo: typeof DemoModule | null = null;
jest.mock('../src/demo', () => ({ get demo() { return mockDemo; } }));

const START = '예시 가족으로 둘러보기';
const press = async (name: string) => fireEvent.press(await screen.findByRole('button', { name }));
const session = (who: typeof 엄마) => ({ id: who.id, name: who.name, role: who.role, familyName: '우리 집', hasPassword: false });

test('데모에서는 가입하지 않고 들어가서 다른 사람으로 바꿔볼 수 있다', async () => {
  mockDemo = require('../src/components/Demo');
  let me: typeof 엄마 | null = null;
  const server = new Server(엄마, [], {
    'GET /api/me': () => { if (!me) throw new Refusal(401, '다시 로그인해주세요.'); return session(me); },
    'POST /api/demo/families': () => { me = 엄마; },
    'GET /api/demo/members': () => [엄마, 민준],
    [`POST /api/demo/login/${민준.id}`]: () => { me = 민준; },
  });
  await renderRouter('./src/app', { initialUrl: '/' });
  await press(START);
  await press('둘러보기: 민준');
  expect(await screen.findByRole('button', { name: '용돈 요청' })).toBeOnTheScreen();
  expect(server.received('POST /api/demo/families')).toHaveLength(1);
});

test('데모가 아니면 둘러보기가 보이지 않는다', async () => {
  mockDemo = null;
  new Server(엄마, [], { 'GET /api/me': () => { throw new Refusal(401, '다시 로그인해주세요.'); } });
  await renderRouter('./src/app', { initialUrl: '/' });
  await screen.findByRole('button', { name: '로그인' });
  expect(screen.queryByRole('button', { name: START })).toBeNull();
});

import { fireEvent, renderRouter, screen } from 'expo-router/testing-library';
import type { Bulletin } from '../src/api';
import { Refusal, Server, 민준, 엄마 } from './server';

jest.mock('expo-crypto', () => ({ randomUUID: () => require('node:crypto').randomUUID() }));

const POST = 'POST /api/bulletins';
const UUID = expect.stringMatching(/^[0-9a-f-]{36}$/);
const DAY = 24 * 60 * 60 * 1000;
const kst = (daysLater: number) => new Date(Date.now() + 9 * 60 * 60 * 1000 + daysLater * DAY).toISOString().slice(0, 10);
const bulletin = (more: Partial<Bulletin> = {}): Bulletin => ({
  id: 5, authorId: 엄마.id, authorName: 엄마.name, body: '토요일 6시 출발', showUntil: kst(3), postedAt: '2026-12-01T10:00:00Z',
  past: false, checked: [], waiting: ['아빠', '민준'], myTurn: true, canRemove: false, ...more,
});

const open = (initialUrl: string) => renderRouter('./src/app', { initialUrl });
const press = async (name: string, role: 'button' | 'radio' = 'button') => fireEvent.press(await screen.findByRole(role, { name }));
const write = async (label: string, text: string) => fireEvent.changeText(await screen.findByLabelText(label), text);

test('홈에서 확인하면 버튼이 사라지고 이름이 옮겨간다', async () => {
  let now = [bulletin()];
  const server = new Server(민준, [], {
    'GET /api/bulletins/now': () => now,
    'POST /api/bulletins/5/check': () => { now = [bulletin({ myTurn: false, checked: ['민준'], waiting: ['아빠'] })]; },
  });
  await open('/');
  expect(await screen.findByText('아직: 아빠, 민준')).toBeOnTheScreen();
  await press('확인했어요');
  expect(await screen.findByText('확인: 민준 · 아직: 아빠')).toBeOnTheScreen();
  expect(screen.queryByRole('button', { name: '확인했어요' })).toBeNull();
  expect(screen.queryByRole('button', { name: '공지 내리기' })).toBeNull();
  expect(server.received('POST /api/bulletins/5/check')).toHaveLength(1);
});

test('보는 사이에 내려간 공지를 확인하면 알려주고 목록에서 없앤다', async () => {
  let now = [bulletin()];
  new Server(민준, [], {
    'GET /api/bulletins/now': () => now,
    'POST /api/bulletins/5/check': () => { now = []; throw new Refusal(404, '공지를 찾을 수 없어요.'); },
  });
  await open('/');
  await press('확인했어요');
  expect(await screen.findByText('이미 내려간 공지예요')).toBeOnTheScreen();
  expect(screen.queryByText('토요일 6시 출발')).toBeNull();
});

test('홈에는 세 개까지만 보인다', async () => {
  new Server(민준, [], { 'GET /api/bulletins/now': () => [1, 2, 3, 4].map((id) => bulletin({ id, body: `공지 ${id}번` })) });
  await open('/');
  expect(await screen.findByText('공지 3번')).toBeOnTheScreen();
  expect(screen.queryByText('공지 4번')).toBeNull();
});

test('고른 날까지 붙여두고, 실패해서 다시 눌러도 같은 멱등성 키로 간다', async () => {
  let answer = (): unknown => { throw new Refusal(500, '문제가 생겼어요.'); };
  const server = new Server(민준, [], { [POST]: () => answer(), 'GET /api/bulletins': () => ({ bulletins: [bulletin()], hasMore: false }) });
  await open('/new/bulletin');
  await write('알릴 내용', ' 토요일 6시 출발 ');
  await press('한 달', 'radio');
  await press('공지 올리기');
  await screen.findByText('문제가 생겼어요.');
  answer = () => bulletin({ showUntil: kst(30) });
  await press('공지 올리기');

  expect(await screen.findByRole('button', { name: '공지 쓰기' })).toBeOnTheScreen();
  const [first, second] = server.received(POST);
  expect(first).toEqual({ idempotencyKey: UUID, body: '토요일 6시 출발', showUntil: kst(30) });
  expect(second).toEqual(first);
});

test('30일보다 뒤의 날짜로는 올릴 수 없다', async () => {
  new Server(민준, []);
  await open('/new/bulletin');
  await write('알릴 내용', '먼 훗날');
  await press('날짜 고르기', 'radio');
  await write('붙여둘 마지막 날 8자리', kst(31).replaceAll('-', ''));
  expect(screen.getByRole('button', { name: '공지 올리기' })).toBeDisabled();
  await write('붙여둘 마지막 날 8자리', kst(30).replaceAll('-', ''));
  expect(screen.getByRole('button', { name: '공지 올리기' })).toBeEnabled();
});

test('내리기는 한 번 더 묻고, 이미 내려간 공지여도 오류로 보이지 않는다', async () => {
  let all = [bulletin({ canRemove: true, myTurn: false }), bulletin({ id: 4, body: '지난 일', past: true, myTurn: false, checked: ['아빠'], waiting: ['민준'] })];
  const server = new Server(엄마, [], {
    'GET /api/bulletins': () => ({ bulletins: all, hasMore: false }),
    'DELETE /api/bulletins/5': () => { all = all.slice(1); throw new Refusal(404, '공지를 찾을 수 없어요.'); },
  });
  await open('/bulletins');
  expect(await screen.findByText(/지난 공지$/)).toBeOnTheScreen();
  expect(screen.getByText('확인: 아빠')).toBeOnTheScreen();
  await press('공지 내리기');
  expect(server.received('DELETE /api/bulletins/5')).toHaveLength(0);
  await press('정말 내리기');
  expect(await screen.findByText('공지를 내렸어요')).toBeOnTheScreen();
  expect(screen.queryByText('토요일 6시 출발')).toBeNull();
  expect(screen.queryByText('공지를 찾을 수 없어요.')).toBeNull();
});

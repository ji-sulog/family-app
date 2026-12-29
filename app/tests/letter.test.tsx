import { fireEvent, renderRouter, screen } from 'expo-router/testing-library';
import { Refusal, Server, 민준, 아빠, 엄마 } from './server';

jest.mock('expo-crypto', () => ({ randomUUID: () => require('node:crypto').randomUUID() }));

const open = (initialUrl: string) => renderRouter('./src/app', { initialUrl });
const press = async (name: string, role: 'button' | 'checkbox' | 'radio' | 'tab' = 'button') => fireEvent.press(await screen.findByRole(role, { name }));
const write = async (label: string, text: string) => fireEvent.changeText(await screen.findByLabelText(label), text);
const LETTER = 'POST /api/letters';
const MEMO = 'POST /api/memo';
const DAY = 24 * 60 * 60 * 1000;
const UUID = expect.stringMatching(/^[0-9a-f-]{36}$/);

const letter = (to: typeof 민준, arrivesAt: string) => ({
  id: 7, senderId: 민준.id, senderName: 민준.name, replyToId: null, sentAt: '2026-12-01T10:00:00Z', arrivesAt,
  recipients: [{ memberId: to.id, name: to.name, readAt: null }],
});
const boxes = (letters: unknown[] = []) => ({
  'GET /api/letters': () => ({ letters, hasMore: false }),
  'GET /api/memo': () => ({ entries: [], hasMore: false }),
});

test('나를 고르면 가족이 빠지고, 고른 날짜가 함께 간다', async () => {
  const server = new Server(민준, [], { ...boxes(), [LETTER]: () => letter(민준, new Date(Date.now() + 7 * DAY).toISOString()) });
  await open('/new/letter');
  await press('아빠', 'checkbox');
  await press('나', 'checkbox');
  expect(screen.getByRole('checkbox', { name: '아빠' })).not.toBeChecked();
  await write('편지 내용', '잘 지내고 있지?');
  await press('일주일 뒤', 'radio');
  await press('편지 보내기');

  expect(await screen.findByRole('tab', { name: '받은 편지' })).toBeOnTheScreen();
  const arriveOn = new Date(Date.now() + 7 * DAY + 9 * 60 * 60 * 1000).toISOString().slice(0, 10);
  expect(server.received(LETTER)).toEqual([{ idempotencyKey: UUID, body: '잘 지내고 있지?', recipientIds: [민준.id], replyToId: null, arriveOn }]);
});

test('도착할 날이 1년 안의 날짜가 아니면 보낼 수 없다', async () => {
  const server = new Server(민준, [], boxes());
  await open('/new/letter');
  await press('엄마', 'checkbox');
  await write('편지 내용', '생일 축하해요');
  await press('날짜 고르기', 'radio');
  for (const wrong of ['20200101', '20990101', '20270230']) {
    await write('도착할 날 8자리', wrong);
    expect(await screen.findByText('내일부터 1년 안의 날짜를 적어주세요.')).toBeOnTheScreen();
    await press('편지 보내기');
  }
  expect(server.received(LETTER)).toEqual([]);
});

test('나에게 쓴 편지는 도착하기 전에는 열리지 않는다', async () => {
  new Server(민준, [], boxes([letter(민준, new Date(Date.now() + DAY).toISOString())]));
  await open('/letters');
  await press('보낸 편지', 'tab');
  expect(await screen.findByRole('link', { name: /^나에게 쓴 편지, .* 아침에 도착해요$/ })).toBeDisabled();
});

test('메모를 저장했는데 답을 못 받고 고쳐서 다시 저장하면, 같은 키로 보내고 고친 글을 마저 저장한다', async () => {
  let saved: { id: number; body: string; version: number; writtenAt: string } | undefined;
  const server = new Server(민준, [], {
    ...boxes(),
    [MEMO]: ({ body }) => {
      if (saved) return saved;
      saved = { id: 5, body, version: 0, writtenAt: '2026-12-01T10:00:00Z' };
      throw new TypeError('Network request failed');
    },
    'PUT /api/memo/5': ({ body, version }) => (saved = { ...saved!, body, version: version + 1 }),
    'GET /api/memo/5': () => saved,
  });
  await open('/new/memo');
  await write('메모 내용', '우유 사기');
  await press('메모 저장');
  await screen.findByText('서버에 연결할 수 없어요. 잠시 뒤 다시 해주세요.');
  await write('메모 내용', '우유와 빵 사기');
  await press('메모 저장');

  expect(await screen.findByText('우유와 빵 사기')).toBeOnTheScreen();
  const [first, second] = server.received(MEMO);
  expect(second.idempotencyKey).toBe(first.idempotencyKey);
  expect(server.received('PUT /api/memo/5')).toEqual([{ body: '우유와 빵 사기', version: 0 }]);
});

test('다른 기기에서 먼저 고친 메모면 알려주고, 적던 글은 두었다가 다시 열면 새 글을 보여준다', async () => {
  const detail = '다른 기기에서 먼저 고친 메모예요. 적은 글을 복사해두고 다시 열어주세요.';
  let memo = { id: 5, body: '처음 글', version: 3, writtenAt: '2026-12-01T10:00:00Z' };
  new Server(민준, [], {
    'GET /api/memo/5': () => memo,
    'PUT /api/memo/5': () => { memo = { ...memo, body: '다른 기기 글', version: 4 }; throw new Refusal(409, detail); },
  });
  await open('/memo/5');
  await press('메모 고치기');
  await write('메모 내용', '내가 고친 글');
  await press('메모 저장');

  expect(await screen.findByText(detail)).toBeOnTheScreen();
  expect(screen.getByLabelText('메모 내용').props.value).toBe('내가 고친 글');

  await press('뒤로');
  await press('메모 고치기');
  expect((await screen.findByLabelText('메모 내용')).props.value).toBe('다른 기기 글');
});

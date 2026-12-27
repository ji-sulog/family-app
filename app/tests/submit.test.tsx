import { act, fireEvent, renderRouter, screen } from 'expo-router/testing-library';
import { allowance, decided, Server, waiting, 민준, 아빠, 엄마 } from './server';

// 폰이 만드는 값이라 시험에서는 Node의 것을 쓴다. jest-expo가 넣어주는 것은 빈 값이다.
jest.mock('expo-crypto', () => ({ randomUUID: () => require('node:crypto').randomUUID() }));

const open = (initialUrl: string) => renderRouter('./src/app', { initialUrl });
const press = async (name: string) => fireEvent.press(await screen.findByRole('button', { name }));
const write = async (label: string, text: string) => fireEvent.changeText(await screen.findByLabelText(label), text);
const ALLOWANCE = 'POST /api/requests/allowance';
const AGENDA = 'POST /api/requests/agenda';
const UUID = expect.stringMatching(/^[0-9a-f-]{36}$/);

async function fillAllowance() {
  await write('얼마가 필요해요? (원)', '30000');
  await write('어디에 쓸 거예요?', '미술 준비물');
}

test('용돈 요청이 실패해 다시 누르거나 나갔다 와서 보내도 같은 멱등성 키로 간다', async () => {
  let connected = false;
  const server: Server = new Server(민준, [], {
    [ALLOWANCE]: () => {
      if (!connected) throw new TypeError('Network request failed');
      return (server.requests = [allowance()])[0];
    },
  });
  await open('/');
  await press('용돈 요청');
  await fillAllowance();

  await press('요청 보내기');
  expect(await screen.findByText('서버에 연결할 수 없어요. 잠시 뒤 다시 해주세요.')).toBeOnTheScreen();
  await press('요청 보내기');
  await press('뒤로');
  await press('용돈 요청');
  await screen.findByText('쓰다 만 내용을 불러왔어요.');
  connected = true;
  await press('요청 보내기');

  expect(await screen.findByText('민준 · 용돈 · 기다리는 중')).toBeOnTheScreen();
  const [first, ...again] = server.received(ALLOWANCE);
  expect(first).toEqual({ idempotencyKey: UUID, previousRequestId: null, amount: 30_000, reason: '미술 준비물', neededBy: null });
  expect(again).toEqual([first, first]);
});

test('요청 보내기를 빠르게 두 번 눌러도 요청은 한 번만 간다', async () => {
  const server: Server = new Server(민준, [], { [ALLOWANCE]: () => (server.requests = [allowance()])[0] });
  await open('/new/allowance');
  await fillAllowance();

  const send = await screen.findByRole('button', { name: '요청 보내기' });
  // 버튼이 흐려지기 전에 두 번째 손가락이 닿는다
  await act(async () => { send.props.onClick({}); send.props.onClick({}); });

  expect(await screen.findByText('민준 · 용돈 · 기다리는 중')).toBeOnTheScreen();
  expect(server.received(ALLOWANCE)).toHaveLength(1);
});

test('반려된 요청을 고쳐서 다시 올리면 앞 내용이 채워져 있고, 앞 요청의 번호가 함께 간다', async () => {
  const rejected = allowance({ status: 'REJECTED', approvers: [decided(엄마, 'REJECTED', '조금 줄여서 다시 올려줘'), waiting(아빠)] });
  const server: Server = new Server(민준, [rejected], {
    [ALLOWANCE]: (body) => (server.requests = [allowance({ id: 11, amount: body.amount, previousRequestId: 10 }), rejected])[0],
  });
  await open('/request/10');
  await press('고쳐서 다시 올리기');

  expect((await screen.findByLabelText('얼마가 필요해요? (원)')).props.value).toBe('30,000');
  expect(screen.getByLabelText('어디에 쓸 거예요?').props.value).toBe('미술 준비물');
  await write('얼마가 필요해요? (원)', '20000');
  await press('요청 보내기');

  expect(await screen.findByText('앞서 올린 요청 보기')).toBeOnTheScreen();
  expect(server.received(ALLOWANCE)).toEqual([{ idempotencyKey: UUID, previousRequestId: 10, amount: 20_000, reason: '미술 준비물', neededBy: null }]);
});

test('의제는 결정할 사람을 고르기 전에는 보낼 수 없고, 고른 사람과 보이는 범위가 그대로 간다', async () => {
  const server: Server = new Server(민준, [], {
    [AGENDA]: () => (server.requests = [allowance({ type: 'AGENDA', title: '할머니 댁 가기', amount: null, approvers: [waiting(아빠)], openToFamily: true })])[0],
  });
  await open('/new/agenda');
  await write('무엇을 정할까요?', '할머니 댁 가기');
  await write('왜 그렇게 하고 싶어요?', '오래 못 뵈었어요');
  await press('요청 보내기');
  expect(screen.getByText('결정할 사람을 골라주세요.')).toBeOnTheScreen();
  expect(server.received(AGENDA)).toEqual([]);

  await fireEvent.press(await screen.findByRole('checkbox', { name: '아빠' }));
  await fireEvent.press(screen.getByRole('radio', { name: '가족 모두' }));
  await press('요청 보내기');

  expect(await screen.findByText('민준 · 물어보기 · 기다리는 중')).toBeOnTheScreen();
  expect(server.received(AGENDA)).toEqual([{
    idempotencyKey: UUID, previousRequestId: null, title: '할머니 댁 가기', reason: '오래 못 뵈었어요', approverIds: [아빠.id], openToFamily: true,
  }]);
});

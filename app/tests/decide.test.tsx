import { act, fireEvent, renderRouter, screen } from 'expo-router/testing-library';
import { refreshScreen } from '../src/hooks';
import { allowance, decided, Refusal, Server, waiting, 민준, 아빠, 엄마 } from './server';

const open = (initialUrl: string) => renderRouter('./src/app', { initialUrl });
const button = (name: string) => screen.findByRole('button', { name });
const press = async (name: string) => fireEvent.press(await button(name));
const DECISION = 'POST /api/requests/10/decision';

test('구성원의 홈에는 용돈 요청 버튼이 있고, 결정하는 버튼은 없다', async () => {
  new Server(민준, [allowance()]);
  await open('/');

  await screen.findByText('기다리는 내 요청');
  expect(screen.getByRole('button', { name: '용돈 요청' })).toBeOnTheScreen();
  expect(screen.queryByRole('button', { name: '승인' })).toBeNull();
  expect(screen.queryByRole('button', { name: '거절' })).toBeNull();
});

test('살림지기의 홈에는 결정할 차례인 요청이 승인, 거절 버튼과 함께 나오고, 용돈 요청 버튼은 없다', async () => {
  // 두 번째 것은 아빠만 결정하는 의제라 엄마의 차례가 아니다
  new Server(엄마, [allowance(), allowance({ id: 11, type: 'AGENDA', title: '할머니 댁 가기', amount: null, approvers: [waiting(아빠)] })]);
  await open('/');

  await screen.findByText('내가 결정할 차례');
  expect(screen.getByText('30,000원')).toBeOnTheScreen();
  expect(screen.getAllByRole('button', { name: '승인' })).toHaveLength(1);
  expect(screen.getAllByRole('button', { name: '거절' })).toHaveLength(1);
  expect(screen.queryByRole('button', { name: '용돈 요청' })).toBeNull();
});

test('거절은 이유를 적기 전에는 보낼 수 없고, 적으면 이유와 함께 간다', async () => {
  const server: Server = new Server(엄마, [allowance()], {
    [DECISION]: ({ comment }) => (server.requests = [allowance({ status: 'REJECTED', approvers: [decided(엄마, 'REJECTED', comment), waiting(아빠)] })])[0],
  });
  await open('/');

  await press('거절');
  await press('거절하기');
  await fireEvent.changeText(screen.getByLabelText('거절 이유'), '   ');
  await press('거절하기');
  expect(server.received(DECISION)).toEqual([]);

  await fireEvent.changeText(screen.getByLabelText('거절 이유'), '이번 달은 어려워');
  await press('거절하기');
  expect(server.received(DECISION)).toEqual([{ decision: 'REJECTED', comment: '이번 달은 어려워' }]);
  expect(await screen.findByText('거절하고 이유를 전했어요')).toBeOnTheScreen();
  expect(screen.queryByRole('button', { name: '거절하기' })).toBeNull();
});

test('승인은 한마디를 적지 않아도 간다', async () => {
  const server: Server = new Server(엄마, [allowance()], {
    [DECISION]: () => (server.requests = [allowance({ status: 'APPROVED', approvers: [decided(엄마, 'APPROVED'), waiting(아빠)] })])[0],
  });
  await open('/');

  await press('승인');
  expect(server.received(DECISION)).toEqual([]); // 한 번 더 확인하기 전에는 보내지 않는다
  await press('승인 도장 찍기');
  expect(server.received(DECISION)).toEqual([{ decision: 'APPROVED', comment: null }]);
  expect(await screen.findByText('도장 꾹! 승인했어요')).toBeOnTheScreen();
});

test('그 사이 다른 살림지기가 결정했으면, 누가 결정했고 내 결정은 저장되지 않았다고 알려준다', async () => {
  const server: Server = new Server(엄마, [allowance()], {
    [DECISION]: () => {
      server.requests = [allowance({ status: 'REJECTED', approvers: [waiting(엄마), decided(아빠, 'REJECTED', '저녁에 얘기하자')] })];
      throw new Refusal(409, '이미 결정이 끝난 요청이에요.');
    },
  });
  await open('/');

  await press('승인');
  await press('승인 도장 찍기');
  expect(await screen.findByText('그 사이 아빠가 거절했어요. 내 결정은 저장되지 않았어요.')).toBeOnTheScreen();
  expect(screen.queryByText('도장 꾹! 승인했어요')).toBeNull();
  expect(screen.queryByRole('button', { name: '승인 도장 찍기' })).toBeNull();
});

test('서버가 결정을 받아주지 않으면 서버가 준 안내를 보여주고 창을 닫지 않는다', async () => {
  new Server(엄마, [allowance()], { [DECISION]: () => { throw new Refusal(409, '이미 결정이 끝난 요청이에요.'); } });
  await open('/');

  await press('승인');
  await press('승인 도장 찍기');
  expect(await screen.findByText('이미 결정이 끝난 요청이에요.')).toBeOnTheScreen();
  expect(await button('승인 도장 찍기')).toBeOnTheScreen();
});

test('요청 거두기는 아무도 결정하지 않은 내 요청에만 보인다', async () => {
  const agenda = { type: 'AGENDA', title: '할머니 댁 가기', amount: null } as const;
  new Server(민준, [
    allowance(),
    allowance({ ...agenda, id: 11, approvers: [decided(엄마, 'APPROVED'), waiting(아빠)] }),
    allowance({ ...agenda, id: 12, requesterId: 아빠.id, requesterName: 아빠.name, approvers: [waiting(민준)] }),
  ]);

  const mine = await open('/request/10');
  expect(await button('요청 거두기')).toBeOnTheScreen();
  await mine.unmount();

  const half = await open('/request/11');
  await screen.findByLabelText('엄마 승인');
  expect(screen.queryByRole('button', { name: '요청 거두기' })).toBeNull();
  await half.unmount();

  await open('/request/12');
  await screen.findByLabelText('아빠 올림');
  expect(screen.queryByRole('button', { name: '요청 거두기' })).toBeNull();
});

test('알림을 누르면 이미 열려 있던 요청 화면이 15초를 기다리지 않고 새 상태로 바뀐다', async () => {
  const server = new Server(민준, [allowance()]);
  await open('/request/10');
  await screen.findByText('민준 · 용돈 · 기다리는 중');

  server.requests = [allowance({ status: 'REJECTED', approvers: [decided(엄마, 'REJECTED', '이번 달은 어려워'), waiting(아빠)] })];
  const pressedAt = Date.now();
  await act(async () => refreshScreen()); // 서비스 워커의 알림을 받은 push.tsx가 부르는 것

  expect(screen.getByText('민준 · 용돈 · 거절됐어요')).toBeOnTheScreen();
  expect(screen.getByText('이번 달은 어려워')).toBeOnTheScreen();
  expect(Date.now()).toBe(pressedAt); // 가짜 시계가 움직이지 않았으니 15초마다 하는 확인 덕분이 아니다
});

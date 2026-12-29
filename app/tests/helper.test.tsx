import { act, fireEvent, renderRouter, screen } from 'expo-router/testing-library';
import type { HelperItem } from '../src/api';
import { Refusal, Server, 민준 } from './server';

const SEARCH = 'POST /api/helper/search';
const ANSWER = 'POST /api/helper/answers';
const LAB = '[실험실] AI가 쓴 답도 보기';
const item = (title: string, body: string, only: HelperItem['only'] = null): HelperItem => ({ title, body, only });
const 용돈 = item('용돈을 부탁하려면', '1. **홈**에서 **용돈 요청**을 눌러요.\n2. 얼마가 필요한지 적어요.', 'MEMBER');
const 초대 = item('가족을 초대하려면', '**가족** 탭에서 등록해요.', 'KEEPER');

const press = async (name: string) => fireEvent.press(await screen.findByRole('button', { name }));
/** 도장이를 눌러 묻는다. */
async function ask(question: string, answers: Record<string, () => unknown>, lab = true) {
  const server = new Server(민준, [], { 'GET /api/helper': () => ({ on: true, lab }), ...answers });
  await renderRouter('./src/app', { initialUrl: '/' });
  await press('도장이에게 사용법 물어보기');
  await fireEvent.changeText(await screen.findByLabelText('궁금한 것'), question);
  await press('물어보기');
  return server;
}

test('도우미가 꺼져 있으면 도장이가 보이지 않는다', async () => {
  new Server(민준, []);
  await renderRouter('./src/app', { initialUrl: '/' });
  await screen.findByRole('button', { name: '용돈 요청' });
  expect(screen.queryByRole('button', { name: '도장이에게 사용법 물어보기' })).toBeNull();
});

test('설명서 항목을 그대로 보여주고, 다른 후보를 누르면 서버에 다시 묻지 않고 그 항목을 보여준다', async () => {
  const server = await ask('용돈 줘', { [SEARCH]: () => ({ danger: null, items: [용돈, 초대] }) });
  expect(await screen.findByRole('header', { name: 용돈.title })).toBeOnTheScreen();
  expect(screen.getByText('홈에서 용돈 요청을 눌러요.')).toBeOnTheScreen();
  expect(server.received(ANSWER)).toHaveLength(0);

  await press(초대.title);
  expect(await screen.findByText('살림지기만 할 수 있는 일이에요. 살림지기에게 부탁해보세요.')).toBeOnTheScreen();
  expect(server.received(SEARCH)).toEqual([{ question: '용돈 줘' }]);
});

test('AI의 답은 실험실을 눌렀을 때만 받고, 틀릴 수 있다는 말과 함께 보여준다', async () => {
  const server = await ask('용돈 줘', { [SEARCH]: () => ({ danger: null, items: [용돈] }), [ANSWER]: () => ({ answer: 'AI의 답이에요.' }) });
  await press(LAB);
  expect(await screen.findByText('AI의 답이에요.')).toBeOnTheScreen();
  expect(screen.getByText('[실험실] AI가 쓴 답')).toBeOnTheScreen();
  expect(screen.getByText('시험 중인 기능이라 틀릴 수 있어요. 위의 설명서가 맞아요.')).toBeOnTheScreen();
  expect(server.received(ANSWER)).toEqual([{ question: '용돈 줘' }]);
});

test('AI가 쓰는 동안에도 다른 것을 물을 수 있고, 답은 물었던 자리에 들어간다', async () => {
  let finish = (_: unknown) => {};
  let items = [용돈];
  await ask('용돈 줘', { [SEARCH]: () => ({ danger: null, items }), [ANSWER]: () => new Promise((done) => { finish = done; }) });
  await press(LAB);
  await screen.findByText('답을 쓰고 있어요. 1분쯤 걸릴 수 있어요…');
  items = [초대];
  await fireEvent.changeText(screen.getByLabelText('궁금한 것'), '할머니 초대');
  await press('물어보기');
  await screen.findByRole('header', { name: 초대.title });
  expect(screen.queryByRole('button', { name: LAB })).toBeNull();

  await act(async () => finish({ answer: 'AI의 답이에요.' }));
  await screen.findByText('AI의 답이에요.');
  expect(screen.getAllByText('[실험실] AI가 쓴 답')).toHaveLength(1);
  const inOrder = screen.getAllByText(/^(AI의 답이에요\.|할머니 초대)$/).map((words) => words.props.children);
  expect(inOrder).toEqual(['AI의 답이에요.', '할머니 초대']);
});

test('위험하다는 말에는 안내만 펼치고, 설명서는 제목만 두고 AI에게 넘기지 않는다', async () => {
  await ask('학교에서 맞았어', { [SEARCH]: () => ({ danger: '위급하면 112', items: [용돈] }) });
  expect(await screen.findByText('위급하면 112')).toBeOnTheScreen();
  expect(screen.queryByRole('button', { name: LAB })).toBeNull();
  expect(screen.queryByText('홈에서 용돈 요청을 눌러요.')).toBeNull();
  await press(용돈.title);
  expect(await screen.findByText('홈에서 용돈 요청을 눌러요.')).toBeOnTheScreen();
});

test('찾지 못하거나 실험실이 꺼져 있으면 실험실 버튼이 없다', async () => {
  let items: HelperItem[] = [];
  await ask('오늘 날씨', { [SEARCH]: () => ({ danger: null, items }) }, false);
  expect(await screen.findByText(/맞는 내용을 찾지 못했어요/)).toBeOnTheScreen();
  expect(screen.getByText(/1388.*112.*109/)).toBeOnTheScreen(); // 위험하다는 말을 놓쳤을 때도 번호는 보인다
  items = [용돈];
  await fireEvent.changeText(screen.getByLabelText('궁금한 것'), '용돈 줘');
  await press('물어보기');
  await screen.findByRole('header', { name: 용돈.title });
  expect(screen.queryByRole('button', { name: LAB })).toBeNull();
});

test('실패하면 까닭을 보여주고 적은 말을 돌려놓는다', async () => {
  await ask('용돈 줘', { [SEARCH]: () => { throw new Refusal(503, '지금은 답하기 어려워요.'); } });
  expect(await screen.findByText('지금은 답하기 어려워요.')).toBeOnTheScreen();
  expect(screen.getByLabelText('궁금한 것').props.value).toBe('용돈 줘');
});

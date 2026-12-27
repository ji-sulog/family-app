import { renderRouter, screen } from 'expo-router/testing-library';
import type { Spending } from '../src/api';
import { Server, 민준 } from './server';

const mine = { memberId: 민준.id, name: 민준.name, regular: 50_000, requested: 30_000 };
const dining = { category: 'DINING', label: '외식·여가', amount: 120_000 };
const spending = (more: Partial<Spending>): Spending =>
  ({ month: '2026-12', visibility: 'FULL', expenses: [dining], allowances: [mine], total: null, lastChanges: [], ...more });

test('공동 지출만 보는 구성원의 살림에는 서버가 준 공동 지출과 내 용돈만 있고, 전체 합계는 자리도 없다', async () => {
  new Server(민준, [], { 'GET /api/spending/달': () => spending({ visibility: 'SHARED_ONLY' }) });
  await renderRouter('./src/app', { initialUrl: '/spending' });

  await screen.findByText('공동 지출만 보고 있어요');
  expect(screen.getAllByText(/^[\d,]+원$/).map((t) => t.props.children)).toEqual(['80,000원', '120,000원']);
  expect(screen.queryByText('가족 지출 합계')).toBeNull();
  expect(screen.queryByText(/%/)).toBeNull(); // 비율을 보여주면 합계를 거꾸로 셈할 수 있다
});

test('전체 공개인 구성원에게는 가족 지출 합계도 보인다', async () => {
  new Server(민준, [], {
    'GET /api/spending/달': () => spending({ expenses: [dining, { category: 'LIVING', label: '생활비', amount: 600_000 }], total: 800_000 }),
  });
  await renderRouter('./src/app', { initialUrl: '/spending' });

  await screen.findByText('가족 지출 합계');
  expect(screen.getAllByText(/^[\d,]+원$/).map((t) => t.props.children)).toEqual(['800,000원', '80,000원', '120,000원', '600,000원']);
});

import type { FamilyRequest, Me, Member } from '../src/api';

const member = (id: number, name: string, role: Member['role']): Member =>
  ({ id, name, role, joined: true, joinedAt: null, visibility: null, recommendedVisibility: null });
export const 엄마 = member(1, '엄마', 'KEEPER');
export const 아빠 = member(2, '아빠', 'KEEPER');
export const 민준 = member(3, '민준', 'MEMBER');

export const waiting = (m: Member) => ({ memberId: m.id, name: m.name, decision: null, comment: null, decidedAt: null });
export const decided = (m: Member, decision: 'APPROVED' | 'REJECTED', comment: string | null = null) =>
  ({ memberId: m.id, name: m.name, decision, comment, decidedAt: '2026-12-01T11:00:00Z' });

/** 민준이 올려서 엄마와 아빠의 결정을 기다리는 용돈 요청 */
export const allowance = (more: Partial<FamilyRequest> = {}): FamilyRequest => ({
  id: 10, type: 'ALLOWANCE', title: '용돈 30,000원', reason: '미술 준비물', status: 'PENDING',
  requesterId: 민준.id, requesterName: 민준.name, previousRequestId: null, createdAt: '2026-12-01T10:00:00Z',
  amount: 30_000, neededBy: null, approvers: [waiting(엄마), waiting(아빠)], openToFamily: false, newResult: false, ...more,
});

/** 서버가 거절한 답. 다른 오류를 던지면 연결이 끊긴 것이 된다. */
export class Refusal {
  constructor(readonly status: number, readonly detail: string) {}
}

/** 가짜 서버. 전역 fetch 하나만 바꾼다. 온 요청을 적어두고 정해둔 답을 준다. requests를 바꾸면 서버의 상태가 바뀐다. */
export class Server {
  private sent: { to: string; body: any }[] = [];

  constructor(me: Member, public requests: FamilyRequest[], answers: Record<string, (body: any) => unknown> = {}) {
    const all: typeof answers = {
      'GET /api/me': (): Me => ({ id: me.id, name: me.name, role: me.role, familyName: '우리 집', hasPassword: true }),
      'GET /api/local/members': () => [],
      'GET /api/members': () => [엄마, 아빠, 민준],
      'GET /api/requests': () => this.requests,
      'GET /api/family/closing': () => ({ closesAt: null }),
      'GET /api/letters/unread': () => ({ count: 0, senders: [] }),
      'GET /api/bulletins/now': () => [],
      'GET /api/photos': () => ({ photos: [], hasMore: false }),
      'GET /api/helper': () => ({ on: false, lab: false }),
      'GET /api/spending/달': () => ({ month: '2026-12', visibility: null, expenses: [], allowances: [], total: null, lastChanges: [] }),
      ...Object.fromEntries(requests.map((r) => [`GET /api/requests/${r.id}`, () => this.requests.find((now) => now.id === r.id)])),
      ...answers,
    };
    globalThis.fetch = (async (url: string, { method, body: json }: { method: string; body?: string }) => {
      const to = `${method} ${new URL(url).pathname}`.replace(/\d{4}-\d{2}$/, '달');
      const body = json && JSON.parse(json);
      this.sent.push({ to, body });
      try {
        if (!all[to]) throw new Refusal(404, `가짜 서버에 없는 주소: ${to}`);
        const result = await all[to](body);
        return { ok: true, status: 200, text: async () => JSON.stringify(result) ?? '' };
      } catch (e) {
        if (!(e instanceof Refusal)) throw e;
        return { ok: false, status: e.status, json: async () => ({ detail: e.detail }) };
      }
    }) as unknown as typeof fetch;
  }

  /** 이 주소로 온 요청의 내용을 온 순서대로 */
  received(to: string) {
    return this.sent.filter((s) => s.to === to).map((s) => s.body);
  }
}

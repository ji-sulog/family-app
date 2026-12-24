const BASE_URL = process.env.EXPO_PUBLIC_API_URL ?? 'http://localhost:8080';

export type Visibility = 'SHARED_ONLY' | 'FULL';

export type Member = {
  id: number;
  name: string;
  role: 'PARENT' | 'CHILD';
  /** 부모가 볼 때 자녀에게만 있다. */
  visibility: Visibility | null;
  recommendedVisibility: Visibility | null;
};

export type Approver = {
  memberId: number;
  name: string;
  decision: 'APPROVED' | 'REJECTED' | null;
  comment: string | null;
  decidedAt: string | null;
};

export type FamilyRequest = {
  id: number;
  type: 'ALLOWANCE' | 'VISIBILITY' | 'AGENDA';
  title: string;
  reason: string;
  status: 'PENDING' | 'APPROVED' | 'REJECTED';
  requesterId: number;
  requesterName: string;
  previousRequestId: number | null;
  createdAt: string;
  amount: number | null;
  neededBy: string | null;
  approvers: Approver[];
};

export type Spending = {
  month: string;
  visibility: Visibility | null;
  expenses: { category: string; label: string; amount: number | null }[];
  allowances: { childId: number; name: string; regular: number; requested: number }[];
  total: number | null;
};

export type Api = ReturnType<typeof createApi>;

export function createApi(memberId: number) {
  async function call<T>(method: string, path: string, body?: unknown): Promise<T> {
    let response: Response;
    try {
      response = await fetch(BASE_URL + path, {
        method,
        headers: { 'Content-Type': 'application/json', 'X-Member-Id': String(memberId) },
        body: body === undefined ? undefined : JSON.stringify(body),
      });
    } catch {
      throw new Error('서버에 연결할 수 없어요. 잠시 뒤 다시 해주세요.');
    }
    if (!response.ok) {
      const problem = await response.json().catch(() => null);
      throw new Error(problem?.detail ?? '문제가 생겼어요. 잠시 뒤 다시 해주세요.');
    }
    const text = await response.text();
    return (text ? JSON.parse(text) : undefined) as T;
  }

  return {
    members: () => call<Member[]>('GET', '/api/members'),
    requests: () => call<FamilyRequest[]>('GET', '/api/requests'),
    submitAllowance: (body: {
      idempotencyKey: string;
      amount: number;
      reason: string;
      neededBy: string | null;
      previousRequestId: number | null;
    }) => call<FamilyRequest>('POST', '/api/requests/allowance', body),
    changeVisibility: (childId: number, visibility: Visibility) =>
      call<Member[]>('PUT', `/api/members/${childId}/visibility`, { visibility }),
    submitVisibility: (body: { idempotencyKey: string; reason: string; previousRequestId: number | null }) =>
      call<FamilyRequest>('POST', '/api/requests/visibility', body),
    submitAgenda: (body: {
      idempotencyKey: string;
      title: string;
      reason: string;
      approverIds: number[];
      previousRequestId: number | null;
    }) => call<FamilyRequest>('POST', '/api/requests/agenda', body),
    spending: (month: string) => call<Spending>('GET', `/api/spending/${month}`),
    updateSpending: (month: string, body: {
      expenses: Record<string, number>;
      regularAllowances: Record<number, number>;
    }) => call<Spending>('PUT', `/api/spending/${month}`, body),
    decide: (id: number, decision: 'APPROVED' | 'REJECTED', comment: string) =>
      call<FamilyRequest>('POST', `/api/requests/${id}/decision`, { decision, comment: comment.trim() || null }),
  };
}

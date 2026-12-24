const BASE_URL = process.env.EXPO_PUBLIC_API_URL ?? 'http://localhost:8080';

export type Visibility = 'SHARED_ONLY' | 'FULL';

export type Member = {
  id: number;
  name: string;
  role: 'PARENT' | 'CHILD';
  /** 부모가 등록만 해두고 아직 가입하지 않았으면 false */
  joined: boolean;
  /** 마지막으로 초대 링크로 들어온 때. 부모에게만 알려준다. */
  joinedAt: string | null;
  /** 부모가 볼 때 자녀에게만 있다. */
  visibility: Visibility | null;
  recommendedVisibility: Visibility | null;
};

export type Me = { id: number; name: string; role: Member['role']; familyName: string };

export type Invitation = { token: string; expiresAt: string };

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

export class ApiError extends Error {
  constructor(message: string, readonly status: number) {
    super(message);
  }
}

let onStopped = (_: 'guest' | 'locked') => {};
/** 쓰는 도중 로그인이 끊기거나(guest) 자리를 비워 잠기면(locked) 부른다. */
export const setOnStopped = (handler: typeof onStopped) => {
  onStopped = handler;
};

export async function call<T>(method: string, path: string, body?: unknown): Promise<T> {
  let response: Response;
  try {
    // 세션은 쿠키에 있다. 스크립트에서 읽을 수 없고 요청에만 붙는다.
    response = await fetch(BASE_URL + path, {
      method,
      credentials: 'include',
      headers: { 'Content-Type': 'application/json' },
      body: body === undefined ? undefined : JSON.stringify(body),
    });
  } catch {
    throw new ApiError('서버에 연결할 수 없어요. 잠시 뒤 다시 해주세요.', 0);
  }
  if (!response.ok) {
    if (response.status === 401 && !path.startsWith('/api/auth/')) onStopped('guest');
    if (response.status === 423) onStopped('locked');
    const problem = await response.json().catch(() => null);
    throw new ApiError(problem?.detail ?? '문제가 생겼어요. 잠시 뒤 다시 해주세요.', response.status);
  }
  const text = await response.text();
  return (text ? JSON.parse(text) : undefined) as T;
}

export const api = {
  me: () => call<Me>('GET', '/api/me'),
  login: (body: { loginId: string; password: string; pin: string }) => call<void>('POST', '/api/auth/login', body),
  logout: () => call<void>('POST', '/api/auth/logout'),
  createFamily: (body: { familyName: string; name: string; loginId: string; password: string; pin: string }) =>
    call<void>('POST', '/api/auth/families', body),
  openInvitation: (token: string) => call<{ familyName: string; name: string }>('POST', '/api/auth/invitation', { token }),
  join: (body: { token: string; pin: string }) => call<void>('POST', '/api/auth/join', body),
  unlock: (pin: string) => call<void>('POST', '/api/auth/unlock', { pin }),
  registerMember: (body: { name: string; role: Member['role']; birthDate: string | null }) =>
    call<Member[]>('POST', '/api/members', body),
  removeMember: (id: number) => call<Member[]>('DELETE', `/api/members/${id}`),
  invite: (id: number) => call<Invitation>('POST', `/api/members/${id}/invitation`),
  request: (id: number) => call<FamilyRequest>('GET', `/api/requests/${id}`),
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

export const BASE_URL = process.env.EXPO_PUBLIC_API_URL ?? 'http://localhost:8080';

export type Visibility = 'SHARED_ONLY' | 'FULL';

export type Member = {
  id: number;
  name: string;
  role: 'KEEPER' | 'MEMBER';
  /** 살림지기가 등록만 해두고 아직 가입하지 않았으면 false */
  joined: boolean;
  /** 마지막으로 초대 링크로 들어온 때. 살림지기에게만 알려준다. */
  joinedAt: string | null;
  /** 살림지기가 볼 때 구성원에게만 있다. */
  visibility: Visibility | null;
  recommendedVisibility: Visibility | null;
};

export type Me = { id: number; name: string; role: Member['role']; familyName: string; hasPassword: boolean };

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
  type: 'ALLOWANCE' | 'VISIBILITY' | 'AGENDA' | 'CLOSURE';
  title: string;
  reason: string;
  /** WITHDRAWN: 올린 사람이 거뒀다 */
  status: 'PENDING' | 'APPROVED' | 'REJECTED' | 'WITHDRAWN';
  requesterId: number;
  requesterName: string;
  previousRequestId: number | null;
  createdAt: string;
  amount: number | null;
  neededBy: string | null;
  approvers: Approver[];
  /** 가족 모두에게 보이는 의제 */
  openToFamily: boolean;
  /** 내가 올린 요청이 끝났는데 아직 열어보지 않았다 */
  newResult: boolean;
};

export type Spending = {
  month: string;
  visibility: Visibility | null;
  expenses: { category: string; label: string; amount: number | null }[];
  allowances: { memberId: number; name: string; regular: number; requested: number }[];
  total: number | null;
  /** 칸마다 마지막으로 고친 기록. 살림지기에게만 온다. */
  lastChanges: LastChange[];
};

/** category나 memberId(정기 용돈) 중 하나로 칸이 정해진다. before가 null이면 처음 적은 것 */
export type LastChange = { category: string | null; memberId: number | null; by: string; before: number | null; at: string };

/** seen: 고치기 전에 본 금액, amount: 새 금액. null은 적지 않은 것 */
export type SpendingChange = { seen: number | null; amount: number | null };

export type LetterBox = 'RECEIVED' | 'SENT';

/** 목록에는 내용이 없다. 봉투를 열어야 읽을 수 있다. */
export type LetterEnvelope = {
  id: number;
  senderId: number;
  senderName: string;
  /** 답장이 아니면 null */
  replyToId: number | null;
  sentAt: string;
  /** 받은 사람에게 보이기 시작하는 때. 예약하지 않았으면 sentAt과 같다. */
  arrivesAt: string;
  /** readAt은 보낸 사람은 모두의 것을, 받은 사람은 자기 것만 본다. */
  recipients: { memberId: number; name: string; readAt: string | null }[];
};

export type Letter = LetterEnvelope & { body: string };

/** 쓴 사람만 읽는다. version은 고칠 때 보고 있던 글이 최신인지 확인하는 번호다. */
export type Memo = { id: number; body: string; version: number; writtenAt: string };

export type UnreadLetters = { count: number; senders: string[] };

/** 우리 가족 모두가 본다. 그림은 api.photoImage로 따로 받는다. */
export type Photo = {
  id: number;
  uploaderId: number;
  uploaderName: string;
  /** 안 적었으면 빈 글 */
  caption: string;
  width: number;
  height: number;
  uploadedAt: string;
  /** 올린 사람과 살림지기만 지운다. */
  canDelete: boolean;
};

export type PhotoPage = { photos: Photo[]; hasMore: boolean };

/** 우리 가족 모두가 본다. checked와 waiting에 올린 사람은 없다. */
export type Bulletin = {
  id: number;
  authorId: number;
  authorName: string;
  body: string;
  /** 이날까지 홈에 보인다. 예: 2026-12-31 */
  showUntil: string;
  postedAt: string;
  past: boolean;
  checked: string[];
  waiting: string[];
  /** 내가 확인할 차례인지 */
  myTurn: boolean;
  /** 올린 사람과 살림지기만 내린다. */
  canRemove: boolean;
};

/** 사용 설명서의 한 항목. body는 설명서에 적힌 그대로다. only는 그 역할만 할 수 있는 일이라는 뜻이다. */
export type HelperItem = { title: string; only: Member['role'] | null; body: string };

/** 도우미가 찾은 것. 가까운 항목이 없으면 items가 비어 있다. danger는 위험하다는 말에 먼저 보여줄 안내다. */
export type HelperFound = { danger: string | null; items: HelperItem[] };

export class ApiError extends Error {
  constructor(message: string, readonly status: number) {
    super(message);
  }
}

let actingAs: number | null = null;
/** 이 화면이 누구의 것인지. 다른 탭에서 사람을 바꾸면 쿠키도 함께 바뀌므로, 서버가 쿠키의 사람과 같은지 확인한다. */
export const setActingAs = (id: number | null) => {
  actingAs = id;
};

let onStopped = (_: 'guest' | 'locked' | 'switched') => {};
/** 쓰는 도중 로그인이 끊기거나(guest), 자리를 비워 잠기거나(locked), 다른 탭에서 사람이 바뀌면(switched) 부른다. */
export const setOnStopped = (handler: typeof onStopped) => {
  onStopped = handler;
};

async function send(method: string, path: string, body?: unknown): Promise<Response> {
  let response: Response;
  try {
    // 세션은 쿠키에 있다. 스크립트에서 읽을 수 없고 요청에만 붙는다.
    response = await fetch(BASE_URL + path, {
      method,
      credentials: 'include',
      headers: {
        'Content-Type': 'application/json',
        ...(actingAs !== null && path !== '/api/me' && { 'X-Acting-As': String(actingAs) }),
      },
      body: body === undefined ? undefined : JSON.stringify(body),
    });
  } catch {
    throw new ApiError('서버에 연결할 수 없어요. 잠시 뒤 다시 해주세요.', 0);
  }
  if (!response.ok) {
    if (response.status === 401 && !path.startsWith('/api/auth/') && path !== '/api/me') onStopped('guest');
    if (response.status === 423) onStopped('locked');
    if (response.status === 412) onStopped('switched');
    const problem = await response.json().catch(() => null);
    throw new ApiError(problem?.detail ?? '문제가 생겼어요. 잠시 뒤 다시 해주세요.', response.status);
  }
  return response;
}

export async function call<T>(method: string, path: string, body?: unknown): Promise<T> {
  const text = await (await send(method, path, body)).text();
  return (text ? JSON.parse(text) : undefined) as T;
}

/** 받은 그림을 화면에 바로 쓸 수 있는 주소로 바꾼다. */
export async function toImageUri(response: Response): Promise<string> {
  const blob = await response.blob();
  return new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onload = () => resolve(reader.result as string);
    reader.onerror = () => reject(new ApiError('사진을 보여줄 수 없어요.', 0));
    reader.readAsDataURL(blob);
  });
}

export const api = {
  me: () => call<Me>('GET', '/api/me'),
  login: (body: { loginId: string; password: string; pin: string }) => call<void>('POST', '/api/auth/login', body),
  logout: () => call<void>('POST', '/api/auth/logout'),
  createFamily: (body: { familyName: string; name: string; loginId: string; password: string; pin: string }) =>
    call<void>('POST', '/api/auth/families', body),
  openInvitation: (token: string) => call<{ familyName: string; name: string; lastJoinedAt: string | null }>('POST', '/api/auth/invitation', { token }),
  join: (body: { token: string; pin: string }) => call<void>('POST', '/api/auth/join', body),
  /** 지금 비밀번호를 먼저 넣어야 하는지. 새 링크로 막 들어왔으면 묻지 않는다. */
  password: () => call<{ needsCurrent: boolean; loginId: string }>('GET', '/api/password'),
  changePassword: (body: { current: string | null; password: string }) => call<void>('PUT', '/api/password', body),
  /** 번호를 잊었을 때 아이디로 다시 들어올 수 있는지. 잠겨 있어도 답한다. */
  wayBack: () => call<{ hasPassword: boolean }>('GET', '/api/auth/way-back'),
  unlock: (pin: string) => call<void>('POST', '/api/auth/unlock', { pin }),
  registerMember: (body: { name: string; role: Member['role']; birthDate: string | null }) =>
    call<Member[]>('POST', '/api/members', body),
  removeMember: (id: number) => call<Member[]>('DELETE', `/api/members/${id}`),
  /** 아직 쓸 수 있는 링크가 있으면 409. replace면 그 링크를 버리고 새로 만든다. */
  invite: (id: number, replace: boolean) => call<Invitation>('POST', `/api/members/${id}/invitation?replace=${replace}`),
  request: (id: number) => call<FamilyRequest>('GET', `/api/requests/${id}`),
  markResultSeen: (id: number) => call<void>('POST', `/api/requests/${id}/seen`),
  members: () => call<Member[]>('GET', '/api/members'),
  requests: () => call<FamilyRequest[]>('GET', '/api/requests'),
  submitAllowance: (body: {
    idempotencyKey: string;
    amount: number;
    reason: string;
    neededBy: string | null;
    previousRequestId: number | null;
  }) => call<FamilyRequest>('POST', '/api/requests/allowance', body),
  changeVisibility: (memberId: number, visibility: Visibility) =>
    call<Member[]>('PUT', `/api/members/${memberId}/visibility`, { visibility }),
  submitVisibility: (body: { idempotencyKey: string; reason: string; previousRequestId: number | null }) =>
    call<FamilyRequest>('POST', '/api/requests/visibility', body),
  submitAgenda: (body: {
    idempotencyKey: string;
    title: string;
    reason: string;
    approverIds: number[];
    openToFamily: boolean;
    previousRequestId: number | null;
  }) => call<FamilyRequest>('POST', '/api/requests/agenda', body),
  spending: (month: string) => call<Spending>('GET', `/api/spending/${month}`),
  updateSpending: (month: string, body: {
    expenses: Record<string, SpendingChange>;
    regularAllowances: Record<number, SpendingChange>;
  }) => call<Spending>('PUT', `/api/spending/${month}`, body),
  decide: (id: number, decision: 'APPROVED' | 'REJECTED', comment: string) =>
    call<FamilyRequest>('POST', `/api/requests/${id}/decision`, { decision, comment: comment.trim() || null }),
  submitClosure: (body: { idempotencyKey: string; reason: string; previousRequestId: number | null }) =>
    call<FamilyRequest>('POST', '/api/requests/closure', body),
  /** 우리 집 기록을 지우는 때. 탈퇴하기로 하지 않았으면 null */
  closing: () => call<{ closesAt: string | null }>('GET', '/api/family/closing'),
  /** 살림지기가 나뿐일 때만. 둘 이상이면 요청을 올린다. */
  closeAlone: (pin: string) => call<void>('POST', '/api/family/closing', { pin }),
  cancelClosing: () => call<void>('DELETE', '/api/family/closing'),
  leave: (pin: string) => call<void>('POST', '/api/me/leave', { pin }),
  withdraw: (id: number) => call<FamilyRequest>('POST', `/api/requests/${id}/withdraw`),
  /** 모델이 연결되어 있지 않으면 꺼져 있다. */
  /** lab: AI가 답을 쓰는 실험실이 켜져 있는지 */
  helper: () => call<{ on: boolean; lab: boolean }>('GET', '/api/helper'),
  searchHelper: (question: string) => call<HelperFound>('POST', '/api/helper/search', { question }),
  writeHelper: (question: string) => call<{ answer: string }>('POST', '/api/helper/answers', { question }),
  pushKey: () => call<{ publicKey: string }>('GET', '/api/push/key'),
  pushOn: (body: { endpoint: string; publicKey: string; authSecret: string }) => call<void>('PUT', '/api/push', body),
  pushOff: (endpoint: string) => call<void>('POST', '/api/push/off', { endpoint }),
  letters: (box: LetterBox, before?: number) =>
    call<{ letters: LetterEnvelope[]; hasMore: boolean }>('GET', `/api/letters?box=${box}${before ? `&before=${before}` : ''}`),
  unreadLetters: () => call<UnreadLetters>('GET', '/api/letters/unread'),
  /** 봉투를 연다. 읽음을 남기지 못했으면 내용도 보여주지 않는다. */
  openLetter: async (id: number) => {
    await call<void>('POST', `/api/letters/${id}/read`);
    return call<Letter>('GET', `/api/letters/${id}`);
  },
  sendLetter: (body: { idempotencyKey: string; body: string; recipientIds: number[]; replyToId: number | null; arriveOn: string | null }) =>
    call<Letter>('POST', '/api/letters', body),
  memos: (before?: number) => call<{ entries: Memo[]; hasMore: boolean }>('GET', `/api/memo${before ? `?before=${before}` : ''}`),
  memo: (id: number) => call<Memo>('GET', `/api/memo/${id}`),
  writeMemo: (body: { idempotencyKey: string; body: string }) => call<Memo>('POST', '/api/memo', body),
  editMemo: (id: number, body: { version: number; body: string }) => call<Memo>('PUT', `/api/memo/${id}`, body),
  removeMemo: (id: number) => call<void>('DELETE', `/api/memo/${id}`),
  photos: (before?: number) => call<PhotoPage>('GET', `/api/photos${before ? `?before=${before}` : ''}`),
  photo: (id: number) => call<Photo>('GET', `/api/photos/${id}`),
  /** 주소만으로는 열리지 않게, 그림도 다른 요청처럼 로그인한 사람으로 받아온다. */
  photoImage: async (id: number, size: 'FULL' | 'THUMB') => toImageUri(await send('GET', `/api/photos/${id}/image?size=${size}`)),
  uploadPhoto: (body: { idempotencyKey: string; caption: string; jpeg: string }) => call<Photo>('POST', '/api/photos', body),
  removePhoto: (id: number) => call<void>('DELETE', `/api/photos/${id}`),
  /** 지금 붙어 있는 것. 내가 확인할 것이 먼저다. */
  bulletinsNow: () => call<Bulletin[]>('GET', '/api/bulletins/now'),
  bulletins: (before?: number) => call<{ bulletins: Bulletin[]; hasMore: boolean }>('GET', `/api/bulletins${before ? `?before=${before}` : ''}`),
  postBulletin: (body: { idempotencyKey: string; body: string; showUntil: string }) => call<Bulletin>('POST', '/api/bulletins', body),
  checkBulletin: (id: number) => call<void>('POST', `/api/bulletins/${id}/check`),
  removeBulletin: (id: number) => call<void>('DELETE', `/api/bulletins/${id}`),
};

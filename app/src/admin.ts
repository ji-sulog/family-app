import { createContext, useContext } from 'react';
import { ApiError, BASE_URL, type FamilyRequest, type Invitation, type Member, type Spending, toImageUri } from './api';

export type FamilySummary = { id: number; name: string; memberNames: string[]; loginIds: string[] };

export type FamilyDetail = {
  id: number;
  name: string;
  members: Member[];
  /** 구성원 번호별. 아이디가 없는 사람은 들어 있지 않다. */
  loginIds: Record<number, string>;
  requests: FamilyRequest[];
  spending: Spending;
  letters: Envelope[];
  /** 그림은 adminApi.photo로 연다. */
  photos: { id: number; uploaderName: string; caption: string; uploadedAt: string }[];
  bulletins: { id: number; authorName: string; body: string; showUntil: string; postedAt: string }[];
};

/** 편지의 겉봉. 내용은 adminApi.letter로 연다. */
export type Envelope = {
  id: number;
  senderName: string;
  replyToId: number | null;
  sentAt: string;
  /** 바로 보낸 편지는 sentAt과 같다. */
  arrivesAt: string;
  recipients: { memberId: number; name: string; readAt: string | null }[];
};

export type Audit = {
  id: number;
  action: 'VIEW_FAMILY' | 'OPEN_LETTER' | 'OPEN_PHOTO' | 'RENAME_MEMBER' | 'REMOVE_MEMBER' | 'ISSUE_LINK' | 'END_LOGINS';
  familyId: number;
  familyName: string | null;
  targetId: number | null;
  /** 지운 사람이거나 편지, 사진이면 null */
  targetName: string | null;
  at: string;
};

let onStopped = () => {};
/** 관리자로 로그인하지 않았거나 30분이 지나 끊겼을 때 부른다. */
export const setOnAdminStopped = (handler: () => void) => {
  onStopped = handler;
};

/** 가족용 call과 따로 둔다. 관리자의 요청에는 누구의 화면인지(X-Acting-As)를 붙이지 않고, 끊겨도 가족의 로그인 상태는 건드리지 않는다. */
async function send(method: string, path: string, body?: unknown): Promise<Response> {
  let response: Response;
  try {
    response = await fetch(`${BASE_URL}/api/admin${path}`, {
      method,
      credentials: 'include',
      headers: { 'Content-Type': 'application/json' },
      body: body === undefined ? undefined : JSON.stringify(body),
    });
  } catch {
    throw new ApiError('서버에 연결할 수 없어요. 잠시 뒤 다시 해주세요.', 0);
  }
  if (!response.ok) {
    // 403은 가족으로 로그인되어 있다는 뜻이다
    if ((response.status === 401 || response.status === 403) && path !== '/login') onStopped();
    const problem = await response.json().catch(() => null);
    throw new ApiError(problem?.detail ?? '문제가 생겼어요. 잠시 뒤 다시 해주세요.', response.status);
  }
  return response;
}

async function call<T>(method: string, path: string, body?: unknown): Promise<T> {
  const text = await (await send(method, path, body)).text();
  return (text ? JSON.parse(text) : undefined) as T;
}

export const adminApi = {
  login: (loginId: string, password: string) => call<void>('POST', '/login', { loginId, password }),
  logout: () => call<void>('POST', '/logout'),
  search: (word: string) => call<FamilySummary[]>('GET', `/families?q=${encodeURIComponent(word)}`),
  family: (id: string, month: string) => call<FamilyDetail>('GET', `/families/${id}?month=${month}`),
  /** 열 때마다 관리 기록에 남는다. 받은 사람에게 읽음으로 보이지는 않는다. */
  letter: (id: number) => call<{ body: string }>('GET', `/letters/${id}`),
  /** 편지처럼 열 때마다 기록에 남는다. */
  photo: async (id: number) => toImageUri(await send('GET', `/photos/${id}/image`)),
  rename: (id: number, name: string) => call<Member[]>('PUT', `/members/${id}/name`, { name }),
  remove: (id: number) => call<Member[]>('DELETE', `/members/${id}`),
  /** 아직 쓸 수 있는 링크가 있으면 409. replace면 그 링크를 버리고 새로 만든다. */
  issueLink: (id: number, replace: boolean) => call<Invitation>('POST', `/members/${id}/invitation?replace=${replace}`),
  endLogins: (id: number) => call<void>('POST', `/members/${id}/logout`),
  audits: () => call<Audit[]>('GET', '/audit'),
};

/** 로그인할 때마다 올라간다. 화면은 이 수가 바뀌면 다시 불러온다. */
export const AdminLogins = createContext(0);
export const useAdminLogins = () => useContext(AdminLogins);

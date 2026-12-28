import type { LastChange } from './api';

export const won = (amount: number) => `${amount.toLocaleString('ko-KR')}원`;

/** 입력칸에서 숫자만 남긴다. 1억 원보다 큰 값은 서버가 거절하므로 9자리까지만 받는다. */
export const digits = (text: string) => text.replace(/\D/g, '').replace(/^0+(?=\d)/, '').slice(0, 9);

export const comma = (value: string) => (value ? Number(value).toLocaleString('ko-KR') : '');

/** 서버와 같은 한국 시간 기준의 이번 달. 예: 2026-12 */
export const thisMonth = () => new Date(Date.now() + 9 * 60 * 60 * 1000).toISOString().slice(0, 7);

/** 서버와 같은 한국 시간 기준으로 며칠 뒤의 날짜. 예: 2026-12-28 */
export const kstDate = (daysLater: number) => new Date(Date.now() + (9 + daysLater * 24) * 60 * 60 * 1000).toISOString().slice(0, 10);

/** 숫자 8자리를 날짜로. 2월 30일처럼 없는 날이면 null */
export function toDate(text: string) {
  const iso = `${text.slice(0, 4)}-${text.slice(4, 6)}-${text.slice(6, 8)}`;
  const date = new Date(`${iso}T00:00:00Z`);
  return text.length === 8 && !Number.isNaN(date.getTime()) && date.toISOString().startsWith(iso) ? iso : null;
}

export function addMonth(month: string, step: number) {
  const [year, m] = month.split('-').map(Number);
  return new Date(Date.UTC(year, m - 1 + step, 1)).toISOString().slice(0, 7);
}

export function monthName(month: string) {
  const [year, m] = month.split('-').map(Number);
  return `${year}년 ${m}월`;
}

const pad = (n: number) => String(n).padStart(2, '0');

/** "12월 25일". 올해가 아니면 연도도 적는다. */
export function day(d: Date) {
  const date = `${d.getMonth() + 1}월 ${d.getDate()}일`;
  return d.getFullYear() === new Date().getFullYear() ? date : `${d.getFullYear()}년 ${date}`;
}

/** "2026-12-31"을 "12월 31일"로 */
export const dateName = (date: string) => day(new Date(`${date}T00:00:00`));

export function dateTime(iso: string) {
  const d = new Date(iso);
  return `${day(d)} ${d.getHours()}:${pad(d.getMinutes())}`;
}

/** "방금", "5분 전", "3시간 전"처럼 짧게. 오래된 것은 날짜로 적는다. */
export function ago(iso: string) {
  const minutes = Math.floor((Date.now() - new Date(iso).getTime()) / 60_000);
  if (minutes < 1) return '방금';
  if (minutes < 60) return `${minutes}분 전`;
  if (minutes < 60 * 24) return `${Math.floor(minutes / 60)}시간 전`;
  return day(new Date(iso));
}

/** 살림 칸을 마지막으로 고친 기록. amount는 지금 금액이다. 예: 아빠가 고침 · 이전 300,000원 · 12월 25일 13:20 */
export function changeNote(change: LastChange | undefined, amount: number | null) {
  if (!change) return undefined;
  const who = josa(change.by, '이', '가');
  const what = change.before ? `${amount === null ? '지움' : '고침'} · 이전 ${won(change.before)}` : '적음';
  return `${who} ${what} · ${dateTime(change.at)}`;
}

/** 도장에 찍는 날짜. 예: 12.24 */
export function stampDate(iso: string) {
  const d = new Date(iso);
  return `${d.getMonth() + 1}.${pad(d.getDate())}`;
}

// shortcut: 공동 지출이 아닌 항목 이름을 화면에도 적어둔다. ExpenseCategory의 항목이 바뀌면 함께 고친다
export const MORE_WHEN_FULL = '생활비, 교육비, 주거·통신, 기타와 가족 지출 합계';

/** 이름 뒤에 붙는 조사. 받침이 있으면 앞의 것, 없으면 뒤의 것. 예: josa('민준', '이', '가') */
export function josa(name: string, withFinal: string, withoutFinal: string) {
  const code = name.charCodeAt(name.length - 1) - 0xac00;
  return name + (code >= 0 && code <= 11171 && code % 28 > 0 ? withFinal : withoutFinal);
}

/** "민준으로", "할머니로". ㄹ 받침은 받침이 없는 것처럼 "로"를 붙인다. 예: 아들로 */
export const asPerson = (name: string) =>
  (name.charCodeAt(name.length - 1) - 0xac00) % 28 === 8 ? `${name}로` : josa(name, '으로', '로');

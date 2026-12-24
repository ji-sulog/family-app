export const won = (amount: number) => `${amount.toLocaleString('ko-KR')}원`;

/** 입력칸에서 숫자만 남긴다. 1억 원보다 큰 값은 서버가 거절하므로 9자리까지만 받는다. */
export const digits = (text: string) => text.replace(/\D/g, '').replace(/^0+(?=\d)/, '').slice(0, 9);

export const comma = (value: string) => (value ? Number(value).toLocaleString('ko-KR') : '');

/** 서버와 같은 한국 시간 기준의 이번 달. 예: 2026-12 */
export const thisMonth = () => new Date(Date.now() + 9 * 60 * 60 * 1000).toISOString().slice(0, 7);

export function addMonth(month: string, step: number) {
  const [year, m] = month.split('-').map(Number);
  return new Date(Date.UTC(year, m - 1 + step, 1)).toISOString().slice(0, 7);
}

export function monthName(month: string) {
  const [year, m] = month.split('-').map(Number);
  return `${year}년 ${m}월`;
}

const pad = (n: number) => String(n).padStart(2, '0');

export function dateTime(iso: string) {
  const d = new Date(iso);
  return `${d.getMonth() + 1}월 ${d.getDate()}일 ${d.getHours()}:${pad(d.getMinutes())}`;
}

/** "방금", "5분 전", "어제"처럼 짧게. 오래된 것은 날짜로 적는다. */
export function ago(iso: string) {
  const minutes = Math.floor((Date.now() - new Date(iso).getTime()) / 60_000);
  if (minutes < 1) return '방금';
  if (minutes < 60) return `${minutes}분 전`;
  if (minutes < 60 * 24) return `${Math.floor(minutes / 60)}시간 전`;
  const d = new Date(iso);
  return `${d.getMonth() + 1}월 ${d.getDate()}일`;
}

/** 도장에 찍는 날짜. 예: 12.24 */
export function stampDate(iso: string) {
  const d = new Date(iso);
  return `${d.getMonth() + 1}.${pad(d.getDate())}`;
}

/** 이름 뒤에 붙는 조사. 받침이 있으면 앞의 것, 없으면 뒤의 것. 예: josa('민준', '이', '가') */
export function josa(name: string, withFinal: string, withoutFinal: string) {
  const code = name.charCodeAt(name.length - 1) - 0xac00;
  return name + (code >= 0 && code <= 11171 && code % 28 > 0 ? withFinal : withoutFinal);
}

/** "민준으로", "할머니로". ㄹ 받침은 받침이 없는 것처럼 "로"를 붙인다. 예: 아들로 */
export const asPerson = (name: string) =>
  (name.charCodeAt(name.length - 1) - 0xac00) % 28 === 8 ? `${name}로` : josa(name, '으로', '로');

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

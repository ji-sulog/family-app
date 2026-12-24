export const won = (amount: number) => `${amount.toLocaleString('ko-KR')}원`;

/** 입력칸에서 숫자만 남긴다. 1억 원보다 큰 값은 서버가 거절하므로 9자리까지만 받는다. */
export const digits = (text: string) => text.replace(/\D/g, '').replace(/^0+(?=\d)/, '').slice(0, 9);

export const comma = (value: string) => (value ? Number(value).toLocaleString('ko-KR') : '');

const pad = (n: number) => String(n).padStart(2, '0');

export function dateTime(iso: string) {
  const d = new Date(iso);
  return `${d.getMonth() + 1}월 ${d.getDate()}일 ${d.getHours()}:${pad(d.getMinutes())}`;
}

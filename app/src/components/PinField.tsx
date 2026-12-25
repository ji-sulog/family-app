import type { TextInputProps } from 'react-native';
import { Field } from './ui';

/** 서버의 규칙과 같다. 네 자리가 같거나 1234이면 안 된다. */
export const validPin = (pin: string) => /^(?!(\d)\1{3}$)(?!1234$)\d{4}$/.test(pin);

/** 새로 정할 때는 잘못 누른 것을 알아볼 수 있게 숫자를 보여주고, 잠금을 풀 때만 가린다. */
export function PinField({ value, onChange, isNew, note, ...input }: {
  value: string;
  onChange: (pin: string) => void;
  isNew?: boolean;
  /** 새로 정할 때 덧붙일 말 */
  note?: string;
} & Pick<TextInputProps, 'autoFocus' | 'onSubmitEditing'>) {
  return (
    <Field big label={isNew ? '앱을 열 때 쓸 숫자 4자리' : '숫자 4자리'} value={value} maxLength={4}
      onChangeText={(t) => onChange(t.replace(/\D/g, ''))} inputMode="numeric" autoComplete="off" secureTextEntry={!isNew}
      hint={!isNew ? undefined : value.length === 4 && !validPin(value) ? '너무 쉬운 번호예요. 다른 번호로 정해주세요.'
        : `5분 넘게 자리를 비웠다가 열 때 물어봐요. 0000이나 1234는 안 돼요.${note ? ` ${note}` : ''}`}
      {...input} />
  );
}

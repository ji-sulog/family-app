import { Field } from './ui';

export const validId = (id: string) => /^[a-z0-9_]{4,20}$/.test(id);
export const validPassword = (password: string) => /^[\x21-\x7E]{8,64}$/.test(password);

/** 새로 가입할 때 쓰는 아이디와 비밀번호 칸 */
export function AuthFields({ loginId, password, onLoginId, onPassword }: {
  loginId: string;
  password: string;
  onLoginId: (value: string) => void;
  onPassword: (value: string) => void;
}) {
  return (
    <>
      <Field label="아이디" value={loginId} onChangeText={(t) => onLoginId(t.toLowerCase())} maxLength={20} autoCapitalize="none"
        autoCorrect={false} autoComplete="username-new" textContentType="username" hint="영문 소문자, 숫자, _로 4~20자" />
      <NewPasswordField label="비밀번호" value={password} onChange={onPassword} />
    </>
  );
}

export function NewPasswordField({ label, value, onChange, onSubmitEditing }: {
  label: string;
  value: string;
  onChange: (value: string) => void;
  onSubmitEditing?: () => void;
}) {
  return (
    <Field label={label} value={value} onChangeText={onChange} maxLength={64} secureTextEntry autoCapitalize="none"
      autoComplete="new-password" textContentType="newPassword" hint="영문, 숫자, 기호로 8자 이상" onSubmitEditing={onSubmitEditing} />
  );
}

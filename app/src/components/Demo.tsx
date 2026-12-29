import { call } from '../api';
import { useSubmit } from '../hooks';
import { useSession } from '../session';
import { MemberSwitcher } from './MemberSwitcher';
import { Button, ErrorText, Section, Sub } from './ui';

/** 로그인 화면의 첫 버튼. 누른 사람만 보는 예시 가족을 만들고 엄마로 들어간다. */
export function DemoStart() {
  const { refresh } = useSession();
  const { busy, error, submit } = useSubmit();
  const start = () => submit(async () => {
    await call('POST', '/api/demo/families');
    await refresh();
  });
  return (
    <Section title="가입하지 않고 둘러보기">
      <Button label="예시 가족으로 둘러보기" onPress={start} busy={busy} />
      <ErrorText>{error}</ErrorText>
      <Sub>엄마, 아빠, 민준, 서연으로 바꿔가며 눌러볼 수 있어요. 나만 보는 가족이고 하루가 지나면 지워져요. 진짜 이름이나 사진은 올리지 마세요.</Sub>
    </Section>
  );
}

/** 들어온 뒤 화면 맨 위에서 사람을 바꾼다. 직접 가입한 가족에게는 보이지 않는다. */
export function DemoSwitcher() {
  const { me } = useSession();
  return me && <MemberSwitcher label="둘러보기" path="/api/demo" />;
}

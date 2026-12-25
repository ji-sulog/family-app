import { useRouter } from 'expo-router';
import { useState } from 'react';
import { adminApi, useAdminLogins } from '../../admin';
import { Button, Card, ErrorText, Field, LoadState, Screen, Section, Sub, TextLink } from '../../components/ui';
import { useLoad, useSubmit } from '../../hooks';

export default function AdminHome() {
  const router = useRouter();
  const [word, setWord] = useState('');
  const [searched, setSearched] = useState('');
  const logout = useSubmit();

  return (
    <Screen title="가족 찾기">
      <Field label="이름, 로그인 아이디, 가족 번호" value={word} onChangeText={setWord} maxLength={50} returnKeyType="search"
        onSubmitEditing={() => setSearched(word)} />
      <Button label="찾기" onPress={() => setSearched(word)} />
      <Found key={searched} word={searched} />
      <TextLink label="관리 기록 보기" onPress={() => router.push('/admin/audit')} />
      <ErrorText>{logout.error}</ErrorText>
      {/* 보던 내용이 브라우저에 남지 않게 페이지를 통째로 다시 연다 */}
      <Button kind="plain" label="로그아웃" busy={logout.busy}
        onPress={() => logout.submit(async () => { await adminApi.logout(); window.location.assign('/admin'); })} />
    </Screen>
  );
}

function Found({ word }: { word: string }) {
  const router = useRouter();
  const { data, error, reload } = useLoad(() => adminApi.search(word), { version: useAdminLogins(), evenLocked: true });
  return (
    <>
      <LoadState loaded={!!data} error={error} onRetry={reload} />
      {data && (
        <Section title={data.length === 50 ? '최근 50집' : `${data.length}집`}>
          {data.map((f) => (
            <Card key={f.id}>
              <TextLink label={`${f.name} (${f.id}번)`} onPress={() => router.push(`/admin/${f.id}`)} />
              <Sub>{f.memberNames.join(', ')}</Sub>
              {f.loginIds.length > 0 && <Sub>아이디 {f.loginIds.join(', ')}</Sub>}
            </Card>
          ))}
          {data.length === 0 && <Sub>찾은 가족이 없어요.</Sub>}
        </Section>
      )}
    </>
  );
}

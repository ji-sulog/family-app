import { adminApi, type Audit, useAdminLogins } from '../../admin';
import { Card, Label, LoadState, Screen, Sub } from '../../components/ui';
import { dateTime } from '../../format';
import { useLoad } from '../../hooks';

const ACTION: Record<Audit['action'], string> = {
  VIEW_FAMILY: '가족을 열어봄',
  OPEN_LETTER: '편지를 열어봄',
  OPEN_PHOTO: '사진을 열어봄',
  RENAME_MEMBER: '이름을 고침',
  REMOVE_MEMBER: '등록을 지움',
  ISSUE_LINK: '초대 링크를 만듦',
  END_LOGINS: '모든 기기에서 로그아웃시킴',
};

export default function AdminAudit() {
  const { data, error, reload } = useLoad(adminApi.audits, { version: useAdminLogins(), evenLocked: true });
  return (
    <Screen title="관리 기록" sub="열어본 것과 바꾼 것이 저절로 남아요. 최근 200건까지 보여줘요." back="/admin" onRefresh={reload}>
      <LoadState loaded={!!data} error={error} onRetry={reload} />
      {data && (
        <Card>
          {data.map((a) => (
            <Sub key={a.id}>
              <Label>{ACTION[a.action]}</Label>
              {`\n${a.familyName ?? '지워진 가족'} (${a.familyId}번)`}
              {a.targetId !== null && ` · ${a.action === 'OPEN_LETTER' ? '편지' : a.action === 'OPEN_PHOTO' ? '사진' : a.targetName ?? '지워진 사람'} (${a.targetId}번)`}
              {` · ${dateTime(a.at)}`}
            </Sub>
          ))}
          {data.length === 0 && <Sub>아직 기록이 없어요.</Sub>}
        </Card>
      )}
    </Screen>
  );
}

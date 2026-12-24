import type { Visibility } from '../api';
import { useLoad, useSession, useSubmit } from '../session';
import { Button, Card, Chip, ErrorText, Label, Row, Sub, Title } from '../ui';

const OPTIONS: { value: Visibility; label: string }[] = [
  { value: 'SHARED_ONLY', label: '가족 공동 지출만' },
  { value: 'FULL', label: '전체 공개' },
];

export function VisibilitySettings({ onDone }: { onDone: () => void }) {
  const { api } = useSession();
  const { data, error: loadError, reload } = useLoad(api.members);
  const { error, submit } = useSubmit();

  const change = (childId: number, visibility: Visibility) => submit(async () => {
    await api.changeVisibility(childId, visibility);
    await reload();
  });

  return (
    <>
      <Title>자녀에게 보여줄 범위</Title>
      <Sub>중학생이 되면 가족 살림을 함께 보는 동반자가 될 수 있어요.</Sub>
      <ErrorText>{loadError ?? error}</ErrorText>
      {data?.filter((m) => m.role === 'CHILD').map((child) => (
        <Card key={child.id}>
          <Label>{child.name}</Label>
          <Row>
            {OPTIONS.map((o) => (
              <Chip key={o.value} label={o.label} selected={child.visibility === o.value}
                onPress={() => change(child.id, o.value)} />
            ))}
          </Row>
          <Sub>나이 기준 추천: {OPTIONS.find((o) => o.value === child.recommendedVisibility)?.label}</Sub>
        </Card>
      ))}
      <Sub>누르면 바로 바뀌어요. 자녀 화면에는 지금 어떤 범위로 보고 있는지 항상 표시돼요.</Sub>
      <Button label="확인" onPress={onDone} />
    </>
  );
}

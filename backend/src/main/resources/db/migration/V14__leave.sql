-- 나간 사람. 결정 이력과 용돈 기록이 이 줄을 가리키므로 지우지 않고, 누구인지 알 수 있는 것(이름, 생년월일)을 비운다.
ALTER TABLE member ADD COLUMN left_at TIMESTAMPTZ;
ALTER TABLE member DROP CONSTRAINT ck_member_birth_date;
ALTER TABLE member ADD CONSTRAINT ck_member_birth_date CHECK (role = 'KEEPER' OR birth_date IS NOT NULL OR left_at IS NOT NULL);

-- 탈퇴하기로 한 가족. 이때가 지나면 그 집의 기록을 모두 지운다. 그 전에 줄을 지우면 취소다.
-- family에 칸을 더하지 않은 까닭: 승인하는 트랜잭션이 요청 행을 잡은 채 family 행까지 고치면, 반대 순서로 잡는 "나가기"와 서로 기다린다.
CREATE TABLE family_closing (
  family_id  BIGINT PRIMARY KEY REFERENCES family(id),
  closes_at  TIMESTAMPTZ NOT NULL
);

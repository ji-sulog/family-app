-- 로컬에서 써보기 위한 예시 가족. local 프로필에서만 실행된다.
INSERT INTO family (id, name) VALUES (1, '우리 집'), (2, '옆집')
ON CONFLICT (id) DO NOTHING;

INSERT INTO member (id, family_id, role, name, birth_date, visibility) VALUES
  (1, 1, 'KEEPER', '엄마', NULL, NULL),
  (2, 1, 'KEEPER', '아빠', NULL, NULL),
  (3, 1, 'MEMBER',  '민준', DATE '2012-05-10', 'FULL'),
  (4, 1, 'MEMBER',  '서연', DATE '2016-09-01', 'SHARED_ONLY'),
  (5, 2, 'KEEPER', '옆집 엄마', NULL, NULL)
ON CONFLICT (id) DO NOTHING;

-- 예시 가족은 모두 가입한 것으로 본다. 비밀번호가 없어 개발용 전환 버튼으로만 들어갈 수 있다.
UPDATE member SET joined_at = now() WHERE id <= 5 AND joined_at IS NULL;

-- 번호를 직접 넣었으므로 새로 가입하는 가족의 번호가 겹치지 않게 맞춘다.
SELECT setval(pg_get_serial_sequence('family', 'id'), (SELECT max(id) FROM family));
SELECT setval(pg_get_serial_sequence('member', 'id'), (SELECT max(id) FROM member));

-- 로컬에서 써보기 위한 예시 가족. local 프로필에서만 실행된다.
INSERT INTO family (id, name) VALUES (1, '우리 집'), (2, '옆집')
ON CONFLICT (id) DO NOTHING;

INSERT INTO member (id, family_id, role, name, birth_date, visibility) VALUES
  (1, 1, 'PARENT', '엄마', NULL, NULL),
  (2, 1, 'PARENT', '아빠', NULL, NULL),
  (3, 1, 'CHILD',  '민준', DATE '2012-05-10', 'FULL'),
  (4, 1, 'CHILD',  '서연', DATE '2016-09-01', 'SHARED_ONLY'),
  (5, 2, 'PARENT', '옆집 엄마', NULL, NULL)
ON CONFLICT (id) DO NOTHING;

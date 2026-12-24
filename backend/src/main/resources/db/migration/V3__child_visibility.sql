ALTER TABLE member ADD COLUMN visibility VARCHAR(20);

-- 이미 있는 자녀는 나이로 정한 기본값을 준다. 규칙은 Visibility.recommendedFor()와 같다.
UPDATE member
SET visibility = CASE
  WHEN EXTRACT(YEAR FROM now() AT TIME ZONE 'Asia/Seoul') - EXTRACT(YEAR FROM birth_date) >= 14 THEN 'FULL'
  ELSE 'SHARED_ONLY'
END
WHERE role = 'CHILD';

ALTER TABLE member ADD CONSTRAINT ck_child_visibility CHECK ((role = 'CHILD') = (visibility IS NOT NULL));

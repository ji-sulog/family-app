-- 역할을 가족관계가 아니라 하는 일로 나눈다. 용돈을 받는 삼촌도, 지켜보기만 하는 할머니도 구성원이다.
--   PARENT -> KEEPER(살림지기), CHILD -> MEMBER(구성원)
ALTER TABLE member DROP CONSTRAINT member_check;
ALTER TABLE member DROP CONSTRAINT ck_child_visibility;
UPDATE member SET role = CASE role WHEN 'PARENT' THEN 'KEEPER' ELSE 'MEMBER' END;
ALTER TABLE member ADD CONSTRAINT ck_member_role CHECK (role IN ('KEEPER', 'MEMBER'));
ALTER TABLE member ADD CONSTRAINT ck_member_birth_date CHECK (role = 'KEEPER' OR birth_date IS NOT NULL);
ALTER TABLE member ADD CONSTRAINT ck_member_visibility CHECK ((role = 'MEMBER') = (visibility IS NOT NULL));

ALTER TABLE allowance_entry RENAME COLUMN child_id TO member_id;
ALTER INDEX ix_entry_child_month RENAME TO ix_entry_member_month;
ALTER TABLE spending_change RENAME COLUMN child_id TO member_id;

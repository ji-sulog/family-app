-- 누가 만든 링크인지 남긴다. 그 부모를 로그아웃시키면 그 부모가 만들어 둔 링크도 함께 버린다.
-- 만든 사람을 알 수 없는 옛 링크는 버릴 수 없으므로 지금 비운다.
DELETE FROM invitation;
ALTER TABLE invitation ADD COLUMN issued_by BIGINT NOT NULL REFERENCES member(id);

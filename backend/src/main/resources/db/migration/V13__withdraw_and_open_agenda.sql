-- 올린 사람이 거둔 요청은 status가 WITHDRAWN이 된다. 지우지 않고 남긴다.
ALTER TABLE family_request ADD CONSTRAINT ck_request_status CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'WITHDRAWN'));

-- 의제를 가족 모두에게 보일지. 이미 있는 의제는 그대로 관계있는 사람만 본다.
ALTER TABLE family_request ADD COLUMN open_to_family BOOLEAN NOT NULL DEFAULT false;

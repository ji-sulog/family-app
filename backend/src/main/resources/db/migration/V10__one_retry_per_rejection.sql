-- 거절된 요청 하나에 다시 올린 요청은 하나뿐이다. 그 요청이 또 거절되면 거기에 이어서 올린다.
ALTER TABLE family_request ADD CONSTRAINT uk_request_previous UNIQUE (previous_request_id);

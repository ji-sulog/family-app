-- 둘러보는 사람마다 하나씩 만드는 예시 가족. demo 프로필에서만 실행된다.
CREATE TABLE IF NOT EXISTS demo_family (
  family_id   BIGINT PRIMARY KEY REFERENCES family(id) ON DELETE CASCADE,
  created_at  TIMESTAMPTZ NOT NULL
);

-- 가족과 기록을 한 번에 만들고 엄마의 번호를 돌려준다.
CREATE OR REPLACE FUNCTION create_demo_family(ts TIMESTAMPTZ) RETURNS BIGINT LANGUAGE plpgsql AS $$
DECLARE
  home BIGINT; mom BIGINT; dad BIGINT; minjun BIGINT; seoyeon BIGINT; made BIGINT;
  this_month CHAR(7) := to_char(ts AT TIME ZONE 'Asia/Seoul', 'YYYY-MM');
  long_ago TIMESTAMPTZ := ts - interval '30 days';
BEGIN
  INSERT INTO family (name) VALUES ('우리 집') RETURNING id INTO home;
  INSERT INTO demo_family VALUES (home, ts);
  INSERT INTO member (family_id, role, name, joined_at) VALUES (home, 'KEEPER', '엄마', long_ago) RETURNING id INTO mom;
  INSERT INTO member (family_id, role, name, joined_at) VALUES (home, 'KEEPER', '아빠', long_ago) RETURNING id INTO dad;
  INSERT INTO member (family_id, role, name, birth_date, visibility, joined_at)
    VALUES (home, 'MEMBER', '민준', DATE '2012-05-10', 'FULL', long_ago) RETURNING id INTO minjun;
  INSERT INTO member (family_id, role, name, birth_date, visibility, joined_at)
    VALUES (home, 'MEMBER', '서연', DATE '2016-09-01', 'SHARED_ONLY', long_ago) RETURNING id INTO seoyeon;

  -- 거절된 용돈. 이유를 보고 다시 올릴 수 있다
  INSERT INTO family_request (family_id, requester_id, type, title, reason, status, idempotency_key, created_at, result_seen_at)
    VALUES (home, minjun, 'ALLOWANCE', '용돈 요청', '게임 아이템', 'REJECTED', gen_random_uuid(), ts - interval '5 days', ts - interval '4 days') RETURNING id INTO made;
  INSERT INTO allowance_request VALUES (made, 50000, NULL);
  INSERT INTO request_approver VALUES (made, mom, NULL, NULL, NULL),
    (made, dad, 'REJECTED', '게임 아이템은 모아둔 용돈으로 사자. 얼마나 모았는지 먼저 이야기해줘.', ts - interval '4 days');

  -- 승인된 용돈. 서연은 아직 결과를 열어보지 않았다
  INSERT INTO family_request (family_id, requester_id, type, title, reason, status, idempotency_key, created_at)
    VALUES (home, seoyeon, 'ALLOWANCE', '용돈 요청', '친구 생일 선물', 'APPROVED', gen_random_uuid(), ts - interval '2 days') RETURNING id INTO made;
  INSERT INTO allowance_request VALUES (made, 5000, NULL);
  INSERT INTO request_approver VALUES (made, mom, 'APPROVED', NULL, ts - interval '1 day'), (made, dad, NULL, NULL, NULL);
  INSERT INTO allowance_entry (member_id, request_id, expense_month, amount)
    VALUES (seoyeon, made, to_char((ts - interval '1 day') AT TIME ZONE 'Asia/Seoul', 'YYYY-MM'), 5000);

  -- 둘이 모두 승인해야 하는 의제. 민준만 승인했다
  INSERT INTO family_request (family_id, requester_id, type, title, reason, status, idempotency_key, created_at, open_to_family)
    VALUES (home, dad, 'AGENDA', '이번 주말에 할머니 댁 가기', '할머니가 김장을 도와달라고 하세요. 토요일 아침에 가서 일요일 저녁에 와요.',
      'PENDING', gen_random_uuid(), ts - interval '3 hours', true) RETURNING id INTO made;
  INSERT INTO request_approver VALUES (made, mom, NULL, NULL, NULL), (made, minjun, 'APPROVED', NULL, ts - interval '2 hours');

  -- 엄마나 아빠의 결정을 기다리는 용돈
  INSERT INTO family_request (family_id, requester_id, type, title, reason, status, idempotency_key, created_at)
    VALUES (home, minjun, 'ALLOWANCE', '용돈 요청', '미술 준비물', 'PENDING', gen_random_uuid(), ts - interval '1 hour') RETURNING id INTO made;
  INSERT INTO allowance_request VALUES (made, 30000, NULL);
  INSERT INTO request_approver (request_id, member_id) VALUES (made, mom), (made, dad);

  INSERT INTO allowance_entry (member_id, expense_month, amount) VALUES (minjun, this_month, 50000), (seoyeon, this_month, 20000);
  INSERT INTO family_expense (family_id, expense_month, category, amount) VALUES
    (home, this_month, 'LIVING', 820000), (home, this_month, 'EDUCATION', 450000), (home, this_month, 'HOUSING', 310000),
    (home, this_month, 'DINING', 180000), (home, this_month, 'TRAVEL', 120000);

  INSERT INTO letter (sender_id, body, idempotency_key, sent_at, arrives_at)
    VALUES (seoyeon, '엄마, 오늘 학교에서 그림으로 상 받았어! 저녁에 보여줄게.', gen_random_uuid(), ts - interval '2 hours', ts - interval '2 hours') RETURNING id INTO made;
  INSERT INTO letter_recipient (letter_id, member_id) VALUES (made, mom);

  INSERT INTO bulletin (family_id, author_id, body, show_until, idempotency_key, posted_at)
    VALUES (home, mom, '일요일 저녁 8시에 다 같이 분리수거해요.', (ts AT TIME ZONE 'Asia/Seoul')::date + 5, gen_random_uuid(), ts - interval '1 day');
  RETURN mom;
END $$;

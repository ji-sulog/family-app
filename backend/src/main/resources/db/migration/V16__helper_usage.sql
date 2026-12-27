-- 도우미의 실험실(AI가 쓰는 답)을 하루에 몇 번 썼는지. 무엇을 물었는지는 적지 않는다.
-- member_id가 비어 있는 줄은 서비스 전체를 센다. NULL도 같은 값으로 보게 해서 하루에 한 줄만 생긴다.
CREATE TABLE helper_usage (
  member_id  BIGINT REFERENCES member(id),
  day        DATE NOT NULL,
  count      INT NOT NULL,
  UNIQUE NULLS NOT DISTINCT (member_id, day)
);

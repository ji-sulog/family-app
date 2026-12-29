-- 도우미가 얼마나 빨리, 얼마나 자주 제대로 답하는지. 누가 무엇을 물었는지는 적지 않는다.
-- shortcut: 오래된 줄을 지우지 않는다. 한 줄이 50바이트쯤이라, 수백만 줄이 되면 달마다 지운다.
CREATE TABLE helper_call (
  at      TIMESTAMPTZ NOT NULL DEFAULT now(),
  kind    VARCHAR(6) NOT NULL CHECK (kind IN ('FIND', 'WRITE')),
  result  VARCHAR(6) NOT NULL CHECK (result IN ('OK', 'NONE', 'FAILED')), -- NONE: 설명서에서 맞는 항목을 찾지 못함
  millis  INT NOT NULL
);

-- 시간은 답한 것만 센다. 자리가 없어 바로 거절한 것이 섞이면 빨라 보인다.
CREATE VIEW helper_report AS
SELECT (at AT TIME ZONE 'Asia/Seoul')::date AS day, kind, count(*) AS calls,
       round(100.0 * count(*) FILTER (WHERE result = 'FAILED') / count(*), 1) AS failed_percent,
       round(100.0 * count(*) FILTER (WHERE result = 'NONE') / nullif(count(*) FILTER (WHERE result <> 'FAILED'), 0), 1) AS none_percent,
       round(percentile_cont(0.5) WITHIN GROUP (ORDER BY millis) FILTER (WHERE result <> 'FAILED')) AS median_ms,
       round(percentile_cont(0.95) WITHIN GROUP (ORDER BY millis) FILTER (WHERE result <> 'FAILED')) AS p95_ms
FROM helper_call GROUP BY 1, 2;

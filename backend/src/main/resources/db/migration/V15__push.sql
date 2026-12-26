-- 푸시 서비스에 우리 서버임을 알리는 열쇠. 처음 켤 때 만들고 계속 쓴다. 바뀌면 모든 기기가 알림을 다시 켜야 한다.
CREATE TABLE push_key (
  id           SMALLINT PRIMARY KEY CHECK (id = 1),
  public_key   VARCHAR(100) NOT NULL,
  private_key  VARCHAR(300) NOT NULL
);

-- 알림을 켠 브라우저마다 한 줄. 한 브라우저를 다른 사람이 이어 쓰면 줄의 주인이 바뀐다.
-- 켤 때의 login_version을 적어둔다. 그 기기가 로그아웃되면 번호가 어긋나 알림도 끊긴다.
CREATE TABLE push_subscription (
  endpoint       VARCHAR(1000) PRIMARY KEY,
  member_id      BIGINT NOT NULL REFERENCES member(id),
  login_version  INT NOT NULL,
  public_key     VARCHAR(100) NOT NULL,
  auth_secret    VARCHAR(50) NOT NULL,
  updated_at     TIMESTAMPTZ NOT NULL
);
CREATE INDEX ix_push_member ON push_subscription(member_id);

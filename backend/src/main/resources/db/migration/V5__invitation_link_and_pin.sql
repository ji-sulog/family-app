-- 초대 링크를 새로 만들면 이 번호가 올라가고, 옛 번호로 만든 로그인은 모두 끊긴다.
ALTER TABLE member ADD COLUMN login_version INT NOT NULL DEFAULT 0;

-- 앱을 다시 열 때 묻는 숫자 4자리. 로그인할 때마다 새로 정한다.
CREATE TABLE pin (
  member_id     BIGINT PRIMARY KEY REFERENCES member(id) ON DELETE CASCADE,
  pin_hash      VARCHAR(100) NOT NULL,
  failed_count  INT NOT NULL DEFAULT 0
);

-- 짧은 초대 코드는 링크로 바뀌었으므로 남아 있던 코드는 버린다.
DELETE FROM invitation;

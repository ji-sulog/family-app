-- 도착 예약. 바로 보낸 편지는 보낸 때가 곧 도착한 때다.
ALTER TABLE letter ADD COLUMN arrives_at TIMESTAMPTZ;
UPDATE letter SET arrives_at = sent_at;
ALTER TABLE letter ALTER COLUMN arrives_at SET NOT NULL;

-- 도착했다고 알렸는지. 예약한 편지만 false로 시작한다.
ALTER TABLE letter ADD COLUMN notified BOOLEAN NOT NULL DEFAULT TRUE;
CREATE INDEX ix_letter_due ON letter(arrives_at) WHERE NOT notified;

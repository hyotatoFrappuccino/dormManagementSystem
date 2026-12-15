-- 기존 member.warning_count는 보존하며, 이후 등록하는 경고만 상세하게 기록한다.
CREATE TABLE IF NOT EXISTS fridge_warning (
    member_id BIGINT NOT NULL,
    warning_index INT NOT NULL,
    warning_date DATE NOT NULL,
    memo VARCHAR(500) NOT NULL,
    PRIMARY KEY (member_id, warning_index),
    CONSTRAINT fk_fridge_warning_member FOREIGN KEY (member_id) REFERENCES member (member_id)
        ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

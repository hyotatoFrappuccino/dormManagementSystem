-- 기존 member.warning_count는 보존하며, 이후 등록하는 경고만 상세하게 기록한다.
CREATE TABLE IF NOT EXISTS fridge_warning (
    fridge_warning_id BIGINT NOT NULL AUTO_INCREMENT,
    member_id BIGINT NOT NULL,
    warning_date DATE NOT NULL,
    memo VARCHAR(500) NOT NULL,
    created_date DATETIME(6),
    last_modified_date DATETIME(6),
    created_by VARCHAR(255),
    last_modified_by VARCHAR(255),
    PRIMARY KEY (fridge_warning_id),
    KEY idx_fridge_warning_member (member_id),
    CONSTRAINT fk_fridge_warning_member FOREIGN KEY (member_id) REFERENCES member (member_id)
        ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

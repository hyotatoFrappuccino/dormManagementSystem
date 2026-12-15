-- 기존 MySQL payment.type이 ENUM('BANK_TRANSFER','ON_SITE')인 경우 앱 배포 전에 실행합니다.
-- VARCHAR를 사용하거나 새로 생성한 스키마에서는 실행할 필요가 없습니다.
ALTER TABLE payment
    MODIFY COLUMN `type` ENUM('BANK_TRANSFER', 'ON_SITE', 'MEDICINE') NOT NULL;

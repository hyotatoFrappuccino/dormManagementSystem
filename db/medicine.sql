-- 앱 배포 전에 실행합니다.

-- 1) 기존 MySQL payment.type이 ENUM('BANK_TRANSFER','ON_SITE')인 경우에만 실행합니다.
--    VARCHAR를 사용하거나 새로 생성한 스키마에서는 실행할 필요가 없습니다.
ALTER TABLE payment
    MODIFY COLUMN `type` ENUM('BANK_TRANSFER', 'ON_SITE', 'MEDICINE') NOT NULL;

-- 2) 약품 보관 여부를 회차별 신청 단위로 기록합니다. 기존 신청은 모두 일반 신청(0)으로 둡니다.
ALTER TABLE fridge_application
    ADD COLUMN medicine BIT(1) NOT NULL DEFAULT b'0';

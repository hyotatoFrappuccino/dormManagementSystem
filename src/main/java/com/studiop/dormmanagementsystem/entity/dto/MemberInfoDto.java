package com.studiop.dormmanagementsystem.entity.dto;

import com.studiop.dormmanagementsystem.entity.enums.PaymentStatus;

import java.util.List;

public record MemberInfoDto(
        String name,
        PaymentStatus isPaid, // 일반 납부 상태 (약품 납부 제외)
        boolean medicineEligible,
        Boolean isAgreed,
        String building,
        String roomNumber,
        int warningCount,
        int legacyWarningCount, // 날짜·메모 기록이 없는 기존 경고 수
        List<FridgeWarningDto> warnings // 최근에 등록한 순서
) {
}
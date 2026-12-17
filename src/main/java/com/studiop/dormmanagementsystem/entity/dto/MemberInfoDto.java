package com.studiop.dormmanagementsystem.entity.dto;

import com.studiop.dormmanagementsystem.entity.enums.PaymentStatus;

public record MemberInfoDto(
        String name,
        PaymentStatus isPaid, // 일반 납부 상태 (약품 납부 제외)
        boolean medicineEligible, // 약품 대상자 여부 (MEDICINE 납부 PAID)
        Boolean isAgreed,
        String building,
        String roomNumber,
        int warningCount
) {
}
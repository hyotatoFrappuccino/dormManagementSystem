package com.studiop.dormmanagementsystem.entity.dto;

import com.studiop.dormmanagementsystem.entity.FridgeWarning;
import com.studiop.dormmanagementsystem.entity.Member;

import java.util.List;

public record MemberFridgeApplicationResponse(
        Long id,
        String studentId,
        String name,
        String phone,
        String buildingName,
        String roomNumber,
        boolean medicine,
        int warningCount,
        List<FridgeWarning> warnings,
        List<FridgeApplicationInfo> fridgeApplications
) {
    public static MemberFridgeApplicationResponse fromEntity(Member member, boolean medicine) {
        List<FridgeApplicationInfo> applications = member.getFridgeApplications().stream()
                .map(FridgeApplicationInfo::fromEntity)
                .toList();

        return new MemberFridgeApplicationResponse(
                member.getId(),
                member.getStudentId(),
                member.getName(),
                member.getPhone(),
                member.getBuilding().getName(),
                member.getRoomNumber(),
                medicine,
                member.getWarningCount(),
                member.getWarningsNewestFirst(),
                applications
        );
    }
}
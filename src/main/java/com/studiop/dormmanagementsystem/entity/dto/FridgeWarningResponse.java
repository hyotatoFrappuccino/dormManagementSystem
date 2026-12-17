package com.studiop.dormmanagementsystem.entity.dto;

import com.studiop.dormmanagementsystem.entity.Member;

import java.util.List;

public record FridgeWarningResponse(int warningCount, int legacyWarningCount, List<FridgeWarningDto> warnings) {
    public static FridgeWarningResponse fromEntity(Member member) {
        return new FridgeWarningResponse(
                member.getWarningCount(), member.getLegacyWarningCount(), FridgeWarningDto.newestFirst(member));
    }
}

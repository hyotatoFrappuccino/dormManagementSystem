package com.studiop.dormmanagementsystem.entity.dto;

import com.studiop.dormmanagementsystem.entity.FridgeWarning;
import com.studiop.dormmanagementsystem.entity.Member;

import java.util.List;

public record FridgeWarningResponse(int warningCount, List<FridgeWarning> warnings) {
    public static FridgeWarningResponse fromEntity(Member member) {
        return new FridgeWarningResponse(member.getWarningCount(), member.getWarningsNewestFirst());
    }
}

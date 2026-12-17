package com.studiop.dormmanagementsystem.entity.dto;

import com.studiop.dormmanagementsystem.entity.FridgeWarning;
import com.studiop.dormmanagementsystem.entity.Member;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public record FridgeWarningDto(Long id, LocalDate warningDate, String memo) {

    public static FridgeWarningDto fromEntity(FridgeWarning warning) {
        return new FridgeWarningDto(warning.getId(), warning.getWarningDate(), warning.getMemo());
    }

    public static List<FridgeWarningDto> newestFirst(Member member) {
        List<FridgeWarningDto> result = new ArrayList<>(member.getWarnings().stream()
                .map(FridgeWarningDto::fromEntity)
                .toList());
        Collections.reverse(result);
        return result;
    }
}

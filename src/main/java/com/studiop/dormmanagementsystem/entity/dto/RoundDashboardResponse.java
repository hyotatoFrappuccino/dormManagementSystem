package com.studiop.dormmanagementsystem.entity.dto;

import com.studiop.dormmanagementsystem.entity.enums.FridgeType;

import java.util.Map;

public record RoundDashboardResponse(
        int totalUsers,
        int medicineUsers,
        Map<Long, Map<FridgeType, Integer>> usageByBuilding
) {}

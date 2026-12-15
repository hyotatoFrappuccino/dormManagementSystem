package com.studiop.dormmanagementsystem.service;

import com.studiop.dormmanagementsystem.entity.Building;
import com.studiop.dormmanagementsystem.entity.FridgeApplication;
import com.studiop.dormmanagementsystem.entity.Round;
import com.studiop.dormmanagementsystem.entity.dto.RoundDashboardResponse;
import com.studiop.dormmanagementsystem.entity.dto.RoundDto;
import com.studiop.dormmanagementsystem.entity.dto.RoundRequest;
import com.studiop.dormmanagementsystem.entity.enums.FridgeType;
import com.studiop.dormmanagementsystem.entity.enums.PaymentStatus;
import com.studiop.dormmanagementsystem.entity.enums.PaymentType;
import com.studiop.dormmanagementsystem.exception.EntityException;
import com.studiop.dormmanagementsystem.repository.RoundRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.studiop.dormmanagementsystem.exception.ErrorCode.*;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class RoundService {

    private final RoundRepository roundRepository;

    public Round getById(Long id) {
        return roundRepository.findById(id)
                .orElseThrow(() -> new EntityException(RESOURCE_NOT_FOUND));
    }

    public RoundDto getDtoById(Long id) {
        return RoundDto.fromEntity(getById(id));
    }

    public List<RoundDto> getAllRounds() {
        return roundRepository.findAll().stream().map(RoundDto::fromEntity).toList();
    }

    @Transactional
    public Round addRound(RoundRequest request) {
        isOverlapping(request.startDate(), request.endDate());
        Round round = Round.builder()
                .name(request.name())
                .startDate(request.startDate())
                .endDate(request.endDate())
                .password(request.password())
                .build();
        return roundRepository.save(round);
    }

    @Transactional
    public void updateRound(Long id, RoundRequest request) {
        isOverlapping(request.startDate(), request.endDate());
        Round round = getById(id);
        round.updateRound(request.name(), request.startDate(), request.endDate(), request.password());
    }

    @Transactional
    public void deleteRound(Long id) {
        roundRepository.delete(getById(id));
    }

    public Map<Long, Map<FridgeType, Integer>> getFridgeCountByBuilding(Long id) {
        List<FridgeApplication> fridgeApplications = getById(id).getFridgeApplications();

        // 결과를 반환할 Map. 각 건물에 대해 {FridgeType -> count} 형식으로 반환
        Map<Long, Map<FridgeType, Integer>> fridgeCountByBuilding = new HashMap<>();

        for (FridgeApplication fridgeApplication : fridgeApplications) {
            Building building = fridgeApplication.getBuilding();
            FridgeType type = fridgeApplication.getType();  // 냉장/냉동/통합 타입

            // 건물에 해당하는 카운트를 가져오거나 초기화
            fridgeCountByBuilding.putIfAbsent(building.getId(), new HashMap<>());
            Map<FridgeType, Integer> buildingFridgeCount = fridgeCountByBuilding.get(building.getId());

            // 'ALL' 타입일 경우 냉장, 냉동 슬롯 모두 업데이트
            if (type == FridgeType.ALL) {
                buildingFridgeCount.put(FridgeType.REFRIGERATOR, buildingFridgeCount.getOrDefault(FridgeType.REFRIGERATOR, 0) + 1);
                buildingFridgeCount.put(FridgeType.FREEZER, buildingFridgeCount.getOrDefault(FridgeType.FREEZER, 0) + 1);
            } else {
                // 해당 타입의 카운트를 업데이트
                buildingFridgeCount.put(type, buildingFridgeCount.getOrDefault(type, 0) + 1);
            }
        }
        return fridgeCountByBuilding;
    }

    public RoundDashboardResponse getDashboard(Long id) {
        if (!roundRepository.existsById(id)) {
            throw new EntityException(RESOURCE_NOT_FOUND);
        }
        var applications = roundRepository.findDashboardApplications(id, PaymentType.MEDICINE, PaymentStatus.PAID);
        Set<String> students = new HashSet<>();
        Map<Long, Map<FridgeType, Integer>> usage = new HashMap<>();
        int totalUsers = 0;
        int medicineUsers = 0;
        for (var application : applications) {
            // 중복 납부나 중복 신청이 있어도 해당 학번의 가장 최근 신청 한 건만 집계한다.
            if (!students.add(application.getStudentId())) {
                continue;
            }
            if (application.isMedicine()) {
                medicineUsers++;
                continue;
            }
            totalUsers++;
            countSlots(usage, application.getBuildingId(), application.getType());
        }
        return new RoundDashboardResponse(totalUsers, medicineUsers, usage);
    }

    private void countSlots(Map<Long, Map<FridgeType, Integer>> usage, Long buildingId, FridgeType type) {
        Map<FridgeType, Integer> counts = usage.computeIfAbsent(buildingId, key -> new HashMap<>());
        if (type == FridgeType.ALL) {
            counts.merge(FridgeType.REFRIGERATOR, 1, Integer::sum);
            counts.merge(FridgeType.FREEZER, 1, Integer::sum);
        } else {
            counts.merge(type, 1, Integer::sum);
        }
    }

    private void isOverlapping(LocalDate startDate, LocalDate endDate) {
        if (roundRepository.findAll().stream()
                .anyMatch(existing ->
                        !(endDate.isBefore(existing.getStartDate()) || startDate.isAfter(existing.getEndDate()))
                )) {
            throw new EntityException(DUPLICATE_ROUND);
        }
    }
}

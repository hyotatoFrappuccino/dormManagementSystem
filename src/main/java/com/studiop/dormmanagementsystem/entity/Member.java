package com.studiop.dormmanagementsystem.entity;

import com.studiop.dormmanagementsystem.entity.enums.PaymentStatus;
import com.studiop.dormmanagementsystem.exception.EntityException;
import com.studiop.dormmanagementsystem.exception.ErrorCode;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Fetch;
import org.hibernate.annotations.FetchMode;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class Member extends BaseEntity {

    private static final int WARNING_LIMIT = 3;

    @Id
    @GeneratedValue
    @Column(name = "member_id")
    private Long id;

    @Column(nullable = false)
    private String studentId;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String phone;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "building_id")
    private Building building;

    @Column(nullable = false)
    private String roomNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PaymentStatus paymentStatus;

    // 기존 경고에는 상세 기록이 없으므로 누적 횟수는 별도로 유지한다.
    private int warningCount;

    @Builder.Default
    @Getter(AccessLevel.NONE)
    @OneToMany(mappedBy = "member", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    @Fetch(FetchMode.SUBSELECT)
    private List<FridgeWarning> warnings = new ArrayList<>();

    @Builder.Default
    @OneToMany(mappedBy = "member", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<FridgeApplication> fridgeApplications = new ArrayList<>();

    // 학기가 바뀌어 건물·호실 등이 달라질 수 있으므로 최신 서약서 기준으로 갱신한다.
    public void updateFromSurvey(Survey survey) {
        this.name = survey.getName();
        this.phone = survey.getPhoneNumber();
        this.building = survey.getBuilding();
        this.roomNumber = survey.getRoomNumber();
    }

    public void addFridgeApplication(FridgeApplication application) {
        this.fridgeApplications.add(application);
    }

    public void removeFridgeApplication(FridgeApplication application) {
        this.fridgeApplications.remove(application);
    }

    public boolean hasReachedWarningLimit() {
        return warningCount >= WARNING_LIMIT;
    }

    public List<FridgeWarning> getWarnings() {
        return Collections.unmodifiableList(warnings);
    }

    public int getLegacyWarningCount() {
        return Math.max(warningCount - warnings.size(), 0);
    }

    public FridgeWarning increaseWarningCount(LocalDate warningDate, String memo) {
        if (hasReachedWarningLimit()) {
            throw new EntityException(ErrorCode.WARNING_LIMIT_REACHED);
        }
        FridgeWarning warning = new FridgeWarning(this, warningDate, memo);
        warnings.add(warning);
        warningCount++;
        return warning;
    }

    public void deleteWarning(Long warningId) {
        warnings.stream()
                .filter(w -> w.getId().equals(warningId))
                .findFirst()
                .ifPresent(warning -> {
                    warnings.remove(warning);
                    warningCount--;
                });
    }

    public void deleteLegacyWarning() {
        if (getLegacyWarningCount() > 0) {
            warningCount--;
        }
    }
}
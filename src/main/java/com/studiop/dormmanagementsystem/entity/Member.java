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
    @ElementCollection
    @CollectionTable(name = "fridge_warning", joinColumns = @JoinColumn(name = "member_id"))
    @OrderColumn(name = "warning_index")
    @Fetch(FetchMode.SUBSELECT)
    private List<FridgeWarning> warnings = new ArrayList<>();

    @Builder.Default
    @OneToMany(mappedBy = "member", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<FridgeApplication> fridgeApplications = new ArrayList<>();

    public void addFridgeApplication(FridgeApplication application) {
        this.fridgeApplications.add(application);
    }

    public void removeFridgeApplication(FridgeApplication application) {
        this.fridgeApplications.remove(application);
    }

    public boolean hasReachedWarningLimit() {
        return warningCount >= WARNING_LIMIT;
    }

    public List<FridgeWarning> getWarningsNewestFirst() {
        List<FridgeWarning> result = new ArrayList<>(warnings);
        Collections.reverse(result);
        return result;
    }

    public void increaseWarningCount(LocalDate warningDate, String memo) {
        if (hasReachedWarningLimit()) {
            throw new EntityException(ErrorCode.WARNING_LIMIT_REACHED);
        }
        warnings.add(new FridgeWarning(warningDate, memo == null ? "" : memo.strip()));
        warningCount++;
    }

    public void decreaseWarningCount() {
        if (warningCount > 0) {
            // 입력한 날짜와 관계없이 마지막으로 등록한 경고부터 취소한다.
            if (!warnings.isEmpty()) {
                warnings.remove(warnings.size() - 1);
            }
            warningCount--;
        }
    }
}
package com.studiop.dormmanagementsystem.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class FridgeWarning extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "fridge_warning_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

    @Column(name = "warning_date", nullable = false)
    private LocalDate warningDate;

    @Column(nullable = false, length = 500)
    private String memo;

    FridgeWarning(Member member, LocalDate warningDate, String memo) {
        this.member = member;
        this.warningDate = warningDate;
        this.memo = memo == null ? "" : memo.strip();
    }
}

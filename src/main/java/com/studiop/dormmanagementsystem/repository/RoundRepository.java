package com.studiop.dormmanagementsystem.repository;

import com.studiop.dormmanagementsystem.entity.Round;
import com.studiop.dormmanagementsystem.entity.enums.FridgeType;
import com.studiop.dormmanagementsystem.entity.enums.PaymentStatus;
import com.studiop.dormmanagementsystem.entity.enums.PaymentType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface RoundRepository extends JpaRepository<Round, Long> {
    interface DashboardApplication {
        String getStudentId();
        Long getBuildingId();
        FridgeType getType();
        boolean isMedicine();
    }

    @Query("""
            select m.studentId as studentId, a.building.id as buildingId, a.type as type,
                   case when p.id is null then false else true end as medicine
            from FridgeApplication a
            join a.member m
            left join Payment p on p.studentId = m.studentId and p.type = :paymentType and p.status = :status
            where a.round.id = :roundId
            order by a.appliedAt desc, a.id desc
            """)
    List<DashboardApplication> findDashboardApplications(@Param("roundId") Long roundId,
                                                       @Param("paymentType") PaymentType paymentType,
                                                       @Param("status") PaymentStatus status);
}
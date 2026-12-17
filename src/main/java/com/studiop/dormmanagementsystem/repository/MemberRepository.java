package com.studiop.dormmanagementsystem.repository;

import com.studiop.dormmanagementsystem.entity.Member;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface MemberRepository extends JpaRepository<Member, Long> {
    Optional<Member> findByStudentId(String studentId);

    // 경고 변경과 신청을 같은 회원 단위로 직렬화한다.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Member> findForUpdateById(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Member> findForUpdateByStudentId(String studentId);

    @Query("SELECT DISTINCT m FROM Member m LEFT JOIN FETCH m.fridgeApplications fa LEFT JOIN FETCH fa.round r JOIN FETCH m.building")
    List<Member> findAllWithFridgeApplications();
}
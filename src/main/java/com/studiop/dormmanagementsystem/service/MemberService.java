package com.studiop.dormmanagementsystem.service;

import com.studiop.dormmanagementsystem.entity.Member;
import com.studiop.dormmanagementsystem.entity.dto.FridgeWarningRequest;
import com.studiop.dormmanagementsystem.entity.dto.FridgeWarningResponse;
import com.studiop.dormmanagementsystem.entity.dto.MemberFridgeApplicationResponse;
import com.studiop.dormmanagementsystem.entity.enums.PaymentStatus;
import com.studiop.dormmanagementsystem.entity.enums.PaymentType;
import com.studiop.dormmanagementsystem.exception.EntityException;
import com.studiop.dormmanagementsystem.repository.MemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static com.studiop.dormmanagementsystem.exception.ErrorCode.*;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class MemberService {

    private final MemberRepository memberRepository;

    public Member getById(Long id) {
        return memberRepository.findById(id)
                .orElseThrow(() -> new EntityException(RESOURCE_NOT_FOUND));
    }

    public Optional<Member> findByStudentId(String studentId) {
        return memberRepository.findByStudentId(studentId);
    }

    @Transactional
    public Optional<Member> findForApplication(String studentId) {
        return memberRepository.findForUpdateByStudentId(studentId);
    }

    public List<MemberFridgeApplicationResponse> getAllMemberWithApplications() {
        List<Member> members = memberRepository.findAllWithFridgeApplications();
        Set<Long> medicineIds = memberRepository.findMemberIdsByPayment(PaymentType.MEDICINE, PaymentStatus.PAID);
        return members.stream()
                .map(member -> MemberFridgeApplicationResponse.fromEntity(member, medicineIds.contains(member.getId())))
                .toList();
    }

    @Transactional
    public Member addMember(Member member) {
        return memberRepository.save(member);
    }

    @Transactional
    public void deleteMemberById(Long id) {
        memberRepository.delete(getById(id));
    }

    // ====== 경고 ===== //

    public int getWarningCount(Long id) {
        return memberRepository.findById(id)
                .map(Member::getWarningCount)
                .orElseThrow(() -> new EntityException(RESOURCE_NOT_FOUND));
    }

    @Transactional
    public FridgeWarningResponse increaseWarning(Long id, FridgeWarningRequest request) {
        Member member = getForWarningUpdate(id);
        member.increaseWarningCount(request.warningDate(), request.memo());
        return FridgeWarningResponse.fromEntity(member);
    }

    @Transactional
    public FridgeWarningResponse decreaseWarning(Long id) {
        Member member = getForWarningUpdate(id);
        member.decreaseWarningCount();
        return FridgeWarningResponse.fromEntity(member);
    }

    private Member getForWarningUpdate(Long id) {
        return memberRepository.findForUpdateById(id)
                .orElseThrow(() -> new EntityException(RESOURCE_NOT_FOUND));
    }
}
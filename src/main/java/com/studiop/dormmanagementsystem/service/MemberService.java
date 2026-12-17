package com.studiop.dormmanagementsystem.service;

import com.studiop.dormmanagementsystem.entity.Member;
import com.studiop.dormmanagementsystem.entity.dto.FridgeWarningRequest;
import com.studiop.dormmanagementsystem.entity.dto.FridgeWarningResponse;
import com.studiop.dormmanagementsystem.entity.dto.MemberFridgeApplicationResponse;
import com.studiop.dormmanagementsystem.exception.EntityException;
import com.studiop.dormmanagementsystem.repository.FridgeWarningRepository;
import com.studiop.dormmanagementsystem.repository.MemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

import static com.studiop.dormmanagementsystem.exception.ErrorCode.*;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class MemberService {

    private final MemberRepository memberRepository;
    private final FridgeWarningRepository fridgeWarningRepository;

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
        return members.stream()
                .map(MemberFridgeApplicationResponse::fromEntity)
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
        // 응답에 경고 ID를 담기 위해 바로 저장한다.
        fridgeWarningRepository.save(member.increaseWarningCount(request.warningDate(), request.memo()));
        return FridgeWarningResponse.fromEntity(member);
    }

    @Transactional
    public void deleteWarning(Long id, Long warningId) {
        getForWarningUpdate(id).deleteWarning(warningId);
    }

    @Transactional
    public void deleteLegacyWarning(Long id) {
        getForWarningUpdate(id).deleteLegacyWarning();
    }

    private Member getForWarningUpdate(Long id) {
        return memberRepository.findForUpdateById(id)
                .orElseThrow(() -> new EntityException(RESOURCE_NOT_FOUND));
    }
}
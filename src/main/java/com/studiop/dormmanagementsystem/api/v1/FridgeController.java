package com.studiop.dormmanagementsystem.api.v1;

import com.studiop.dormmanagementsystem.entity.Survey;
import com.studiop.dormmanagementsystem.entity.dto.FridgeApplyRequest;
import com.studiop.dormmanagementsystem.entity.dto.FridgeMemberInfoResponse;
import com.studiop.dormmanagementsystem.entity.dto.FridgeWarningRequest;
import com.studiop.dormmanagementsystem.entity.dto.FridgeWarningResponse;
import com.studiop.dormmanagementsystem.entity.dto.MemberFridgeApplicationResponse;
import com.studiop.dormmanagementsystem.service.FridgeService;
import com.studiop.dormmanagementsystem.service.MemberService;
import com.studiop.dormmanagementsystem.service.SurveyService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/fridge")
@RequiredArgsConstructor
public class FridgeController {

    private final FridgeService fridgeService;
    private final MemberService memberService;
    private final SurveyService surveyService;

    @Operation(summary = "냉장고 신청 관련 학생 정보 조회")
    @GetMapping("/{studentId}")
    public ResponseEntity<FridgeMemberInfoResponse> getMember(@PathVariable String studentId) {
        FridgeMemberInfoResponse response = new FridgeMemberInfoResponse(
                fridgeService.getMemberInfo(studentId),
                fridgeService.getFridgeByMemberInfo(studentId)
        );
        return ResponseEntity.ok(response);
    }

    @Operation(summary = "냉장고 신청 관련 학생 정보 조회 - 이름으로 조회")
    @GetMapping("/name/{name}")
    public ResponseEntity<List<String>> getMemberByName(@PathVariable String name) {
        List<Survey> surveysByName = surveyService.getSurveysByName(name);

        List<String> uniqueStudentIds = surveysByName.stream()
                .map(Survey::getStudentId).distinct().collect(Collectors.toList());

        return ResponseEntity.ok(uniqueStudentIds);
    }

    @Operation(summary = "냉장고 신청 목록 전체 조회")
    @GetMapping
    public ResponseEntity<List<MemberFridgeApplicationResponse>> getAllMemberFridgeApplications() {
        List<MemberFridgeApplicationResponse> response = memberService.getAllMemberWithApplications();
        return ResponseEntity.ok(response);
    }

    @Operation(summary = "냉장고 신청")
    @PostMapping
    public ResponseEntity<Void> apply(final @RequestBody @Valid FridgeApplyRequest request) {
        fridgeService.apply(request);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "냉장고 신청 목록 전체 삭제")
    @PreAuthorize("hasRole('PRESIDENT')")
    @DeleteMapping
    public ResponseEntity<Void> deleteAll() {
        fridgeService.deleteAllFridgeApplication();
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "냉장고 신청 취소")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        fridgeService.deleteFridgeApplication(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "경고 조회")
    @GetMapping("/{id}/warningCount")
    public ResponseEntity<Integer> getWarningCount(@PathVariable Long id) {
        return ResponseEntity.ok(memberService.getWarningCount(id));
    }

    @Operation(summary = "경고 추가")
    @PostMapping("/{id}/warningCount/increase")
    public ResponseEntity<FridgeWarningResponse> increaseWarningCount(
            @PathVariable Long id, @Valid @RequestBody FridgeWarningRequest request) {
        return ResponseEntity.ok(memberService.increaseWarning(id, request));
    }

    @Operation(summary = "신규 경고 삭제", description = "날짜·메모가 기록된 경고 한 건을 삭제한다.")
    @DeleteMapping("/{id}/warnings/{warningId}")
    public ResponseEntity<Void> deleteWarning(@PathVariable Long id, @PathVariable Long warningId) {
        memberService.deleteWarning(id, warningId);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "기존 경고 삭제", description = "상세 기록이 없는 기존 경고를 1회 줄인다.")
    @DeleteMapping("/{id}/warnings/legacy")
    public ResponseEntity<Void> deleteLegacyWarning(@PathVariable Long id) {
        memberService.deleteLegacyWarning(id);
        return ResponseEntity.noContent().build();
    }
}

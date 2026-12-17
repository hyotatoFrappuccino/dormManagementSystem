package com.studiop.dormmanagementsystem.service;

import com.studiop.dormmanagementsystem.entity.*;
import com.studiop.dormmanagementsystem.entity.dto.FridgeApplyRequest;
import com.studiop.dormmanagementsystem.entity.dto.FridgeWarningDto;
import com.studiop.dormmanagementsystem.entity.dto.FridgeWarningRequest;
import com.studiop.dormmanagementsystem.entity.enums.FridgeType;
import com.studiop.dormmanagementsystem.entity.enums.PaymentStatus;
import com.studiop.dormmanagementsystem.exception.EntityException;
import com.studiop.dormmanagementsystem.exception.ErrorCode;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.Mockito.when;

@DataJpaTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:fridge_test;MODE=MySQL;NON_KEYWORDS=MEMBER,ROUND",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({MemberService.class, FridgeService.class, RoundService.class})
class FridgeWarningTest {
    private static final String STUDENT = "202600001";
    private static final LocalDate DATE = LocalDate.of(2026, 3, 2);

    @Autowired EntityManager em;
    @Autowired MemberService members;
    @Autowired FridgeService fridge;
    @MockitoBean SurveyService surveys;
    @MockitoBean PaymentService payments;
    private Long memberId;
    private Long roundId;

    @BeforeEach
    void setUp() {
        Building building = Building.builder().name("테스트관").type(FridgeType.ALL).build();
        em.persist(building);
        Member member = Member.builder().studentId(STUDENT).name("관생").phone("010-0000-0000")
                .roomNumber("101").building(building).paymentStatus(PaymentStatus.PAID)
                .warningCount(1).build(); // 상세 내역이 없는 기존 경고
        em.persist(member);
        memberId = member.getId();
        Round round = Round.builder().name("1회차").startDate(DATE).endDate(DATE.plusDays(7)).build();
        em.persist(round);
        roundId = round.getId();
        when(surveys.getSurveys(STUDENT)).thenReturn(List.of(Survey.builder()
                .name("관생").building(building).roomNumber("101").agreed(true).build()));
        when(payments.getPaymentStatus(STUDENT)).thenReturn(PaymentStatus.PAID);
        flushAndClear();
    }

    private void flushAndClear() {
        em.flush();
        em.clear();
    }

    @Test
    void storesWarningsInRegistrationOrderAndKeepsLegacyCount() {
        members.increaseWarning(memberId, new FridgeWarningRequest(DATE, "  이름 미기재  "));
        members.increaseWarning(memberId, new FridgeWarningRequest(DATE.minusDays(2), null));
        flushAndClear();

        var member = members.getAllMemberWithApplications().get(0);
        assertThat(member.warningCount()).isEqualTo(3);
        assertThat(member.legacyWarningCount()).isOne();
        assertThat(member.warnings())
                .extracting(FridgeWarningDto::warningDate, FridgeWarningDto::memo)
                .containsExactly(tuple(DATE.minusDays(2), ""), tuple(DATE, "이름 미기재"));
        assertThat(members.decreaseWarning(memberId).warnings())
                .extracting(FridgeWarningDto::warningDate, FridgeWarningDto::memo)
                .containsExactly(tuple(DATE, "이름 미기재"));
        flushAndClear();
        assertThat(members.decreaseWarning(memberId).warningCount()).isOne();
        assertThat(members.decreaseWarning(memberId).warningCount()).isZero();
        assertThat(members.decreaseWarning(memberId).warningCount()).isZero();
        flushAndClear();
        assertThat(members.getWarningCount(memberId)).isZero();
    }

    @Test
    void thirdWarningPreventsReplacementAndSurvivesLastCancellation() {
        members.increaseWarning(memberId, new FridgeWarningRequest(DATE, "두 번째"));
        fridge.apply(new FridgeApplyRequest(roundId, STUDENT, "FREEZER", false));
        members.increaseWarning(memberId, new FridgeWarningRequest(DATE, "세 번째"));
        flushAndClear();

        var applications = fridge.getFridgeByMemberInfo(STUDENT);
        assertThat(fridge.getMemberInfo(STUDENT).warningCount()).isEqualTo(3);
        assertThat(applications).hasSize(1);
        fridge.deleteFridgeApplication(applications.get(0).id());
        flushAndClear();
        assertThat(fridge.getFridgeByMemberInfo(STUDENT)).isEmpty();
        assertThat(fridge.getMemberInfo(STUDENT).warningCount()).isEqualTo(3);
        assertThatThrownBy(() -> fridge.apply(new FridgeApplyRequest(roundId, STUDENT, "REFRIGERATOR", false)))
                .isInstanceOf(EntityException.class)
                .hasMessage(ErrorCode.APPLICATION_BLOCKED_BY_WARNINGS.getMessage());
    }

    @Test
    void thirdWarningBlocksExistingApplicationChanges() {
        fridge.apply(new FridgeApplyRequest(roundId, STUDENT, "FREEZER", false));
        members.increaseWarning(memberId, new FridgeWarningRequest(DATE, "두 번째"));
        members.increaseWarning(memberId, new FridgeWarningRequest(DATE, "세 번째"));
        flushAndClear();
        assertThatThrownBy(() -> fridge.apply(new FridgeApplyRequest(roundId, STUDENT, "REFRIGERATOR", false)))
                .isInstanceOf(EntityException.class)
                .hasMessage(ErrorCode.APPLICATION_BLOCKED_BY_WARNINGS.getMessage());
        assertThat(fridge.getFridgeByMemberInfo(STUDENT).get(0).type()).isEqualTo(FridgeType.FREEZER);
    }

    @Test
    void decreasingFromThreeAllowsApplicationAgain() {
        members.increaseWarning(memberId, new FridgeWarningRequest(DATE, "두 번째"));
        members.increaseWarning(memberId, new FridgeWarningRequest(DATE, "세 번째"));
        assertThat(members.decreaseWarning(memberId).warningCount()).isEqualTo(2);
        fridge.apply(new FridgeApplyRequest(roundId, STUDENT, "REFRIGERATOR", false));
        flushAndClear();
        assertThat(fridge.getFridgeByMemberInfo(STUDENT)).hasSize(1);
    }

    @Test
    void rejectsFurtherWarningsAtLimit() {
        var request = new FridgeWarningRequest(DATE, "메모");
        members.increaseWarning(memberId, request);
        members.increaseWarning(memberId, request);
        assertThatThrownBy(() -> members.increaseWarning(memberId, request))
                .isInstanceOf(EntityException.class)
                .hasMessage(ErrorCode.WARNING_LIMIT_REACHED.getMessage());
    }

    @Test
    void deletesSelectedWarningByIdAndKeepsTheOthers() {
        Long first = members.increaseWarning(memberId, new FridgeWarningRequest(DATE.minusDays(5), "첫 번째"))
                .warnings().get(0).id();
        Long second = members.increaseWarning(memberId, new FridgeWarningRequest(DATE.minusDays(3), " 두 번째 "))
                .warnings().get(0).id();
        assertThat(first).isNotNull().isNotEqualTo(second);
        flushAndClear();

        members.deleteWarning(memberId, first);
        flushAndClear();
        var response = members.getAllMemberWithApplications().get(0);
        assertThat(members.getWarningCount(memberId)).isEqualTo(2);
        assertThat(response.legacyWarningCount()).isOne();
        assertThat(response.warnings()).containsExactly(new FridgeWarningDto(second, DATE.minusDays(3), "두 번째"));
    }

    @Test
    void ignoresDeletingWarningThatWasAlreadyDeleted() {
        Long first = members.increaseWarning(memberId, new FridgeWarningRequest(DATE.minusDays(5), "첫 번째"))
                .warnings().get(0).id();
        members.increaseWarning(memberId, new FridgeWarningRequest(DATE.minusDays(3), null));
        // 다른 관리자가 같은 경고를 먼저 지운 상황
        members.deleteWarning(memberId, first);
        flushAndClear();

        members.deleteWarning(memberId, first);
        flushAndClear();
        assertThat(members.getWarningCount(memberId)).isEqualTo(2);
        assertThat(members.getAllMemberWithApplications().get(0).warnings())
                .extracting(FridgeWarningDto::warningDate)
                .containsExactly(DATE.minusDays(3));
    }

    @Test
    void ignoresDeletingAnotherMembersWarning() {
        Member other = Member.builder().studentId("202600009").name("다른 관생").phone("010-1111-1111")
                .roomNumber("102").building(em.find(Member.class, memberId).getBuilding())
                .paymentStatus(PaymentStatus.PAID).build();
        em.persist(other);
        Long othersWarning = members.increaseWarning(other.getId(), new FridgeWarningRequest(DATE, "다른 학생"))
                .warnings().get(0).id();
        flushAndClear();

        members.deleteWarning(memberId, othersWarning);
        flushAndClear();
        assertThat(members.getWarningCount(memberId)).isOne();
        assertThat(members.getWarningCount(other.getId())).isOne();
    }

    @Test
    void deletingLegacyWarningOnlyDecreasesCount() {
        members.increaseWarning(memberId, new FridgeWarningRequest(DATE, "신규"));
        flushAndClear();

        members.deleteLegacyWarning(memberId);
        flushAndClear();
        var response = members.getAllMemberWithApplications().get(0);
        assertThat(members.getWarningCount(memberId)).isOne();
        assertThat(response.legacyWarningCount()).isZero();
        assertThat(response.warnings()).extracting(FridgeWarningDto::memo).containsExactly("신규");

        // 기존 경고가 없으면 아무것도 바꾸지 않는다.
        members.deleteLegacyWarning(memberId);
        flushAndClear();
        assertThat(members.getWarningCount(memberId)).isOne();
        assertThat(members.getAllMemberWithApplications().get(0).warnings()).hasSize(1);
    }
}

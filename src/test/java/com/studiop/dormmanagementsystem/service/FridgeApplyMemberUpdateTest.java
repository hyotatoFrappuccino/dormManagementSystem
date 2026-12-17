package com.studiop.dormmanagementsystem.service;

import com.studiop.dormmanagementsystem.entity.Building;
import com.studiop.dormmanagementsystem.entity.Member;
import com.studiop.dormmanagementsystem.entity.Round;
import com.studiop.dormmanagementsystem.entity.Survey;
import com.studiop.dormmanagementsystem.entity.dto.FridgeApplyRequest;
import com.studiop.dormmanagementsystem.entity.enums.FridgeType;
import com.studiop.dormmanagementsystem.entity.enums.PaymentStatus;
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
import static org.mockito.Mockito.when;

@DataJpaTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:fridge_apply_member_update_test;MODE=MySQL;NON_KEYWORDS=MEMBER,ROUND",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({MemberService.class, FridgeService.class, RoundService.class})
class FridgeApplyMemberUpdateTest {
    private static final String STUDENT = "202600003";
    private static final LocalDate DATE = LocalDate.of(2026, 9, 7);

    @Autowired EntityManager em;
    @Autowired FridgeService fridge;
    @MockitoBean SurveyService surveys;
    @MockitoBean PaymentService payments;
    private Building previousBuilding;
    private Building currentBuilding;
    private Long memberId;
    private Long roundId;

    @BeforeEach
    void setUp() {
        previousBuilding = Building.builder().name("이전관").type(FridgeType.ALL).build();
        currentBuilding = Building.builder().name("현재관").type(FridgeType.ALL).build();
        em.persist(previousBuilding);
        em.persist(currentBuilding);
        // 이전 학기에 신청하면서 생성된 회원
        Member member = Member.builder().studentId(STUDENT).name("이전이름").phone("010-1111-1111")
                .building(previousBuilding).roomNumber("101").paymentStatus(PaymentStatus.PAID)
                .warningCount(1).build();
        em.persist(member);
        memberId = member.getId();
        Round round = Round.builder().name("1회차").startDate(DATE).endDate(DATE.plusDays(20)).build();
        em.persist(round);
        roundId = round.getId();
        when(payments.getPaymentStatus(STUDENT)).thenReturn(PaymentStatus.PAID);
        em.flush();
        em.clear();
    }

    private Survey survey(Building building, String name, String phone, String room) {
        return Survey.builder().studentId(STUDENT).name(name).phoneNumber(phone)
                .building(building).roomNumber(room).agreed(true).build();
    }

    @Test
    void existingMemberIsUpdatedFromLatestSurvey() {
        when(surveys.getSurveys(STUDENT)).thenReturn(List.of(
                survey(previousBuilding, "이전이름", "010-1111-1111", "101"),
                survey(currentBuilding, "현재이름", "010-2222-2222", "202")));

        fridge.apply(new FridgeApplyRequest(roundId, STUDENT, "REFRIGERATOR", false));
        em.flush();
        em.clear();

        Member member = em.find(Member.class, memberId);
        assertThat(member.getBuilding().getId()).isEqualTo(currentBuilding.getId());
        assertThat(member.getRoomNumber()).isEqualTo("202");
        assertThat(member.getName()).isEqualTo("현재이름");
        assertThat(member.getPhone()).isEqualTo("010-2222-2222");
        // 서약서와 무관한 회원 정보는 유지한다.
        assertThat(member.getWarningCount()).isOne();
        assertThat(member.getPaymentStatus()).isEqualTo(PaymentStatus.PAID);
        assertThat(member.getFridgeApplications())
                .extracting(application -> application.getBuilding().getId())
                .containsExactly(currentBuilding.getId());
    }

    @Test
    void doesNotCreateAnotherMemberForExistingStudent() {
        when(surveys.getSurveys(STUDENT)).thenReturn(List.of(survey(currentBuilding, "현재이름", "010-2222-2222", "202")));

        fridge.apply(new FridgeApplyRequest(roundId, STUDENT, "FREEZER", false));
        em.flush();
        em.clear();

        List<Member> members = em.createQuery("select m from Member m where m.studentId = :studentId", Member.class)
                .setParameter("studentId", STUDENT)
                .getResultList();
        assertThat(members).extracting(Member::getId).containsExactly(memberId);
        assertThat(em.createQuery("select count(a) from FridgeApplication a", Long.class).getSingleResult()).isOne();
    }
}

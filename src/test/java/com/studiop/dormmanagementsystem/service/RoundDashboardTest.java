package com.studiop.dormmanagementsystem.service;

import com.studiop.dormmanagementsystem.entity.Building;
import com.studiop.dormmanagementsystem.entity.FridgeApplication;
import com.studiop.dormmanagementsystem.entity.Member;
import com.studiop.dormmanagementsystem.entity.Payment;
import com.studiop.dormmanagementsystem.entity.Round;
import com.studiop.dormmanagementsystem.entity.dto.MemberFridgeApplicationResponse;
import com.studiop.dormmanagementsystem.entity.dto.RoundDashboardResponse;
import com.studiop.dormmanagementsystem.entity.enums.FridgeType;
import com.studiop.dormmanagementsystem.entity.enums.PaymentStatus;
import com.studiop.dormmanagementsystem.entity.enums.PaymentType;
import com.studiop.dormmanagementsystem.exception.EntityException;
import com.studiop.dormmanagementsystem.exception.ErrorCode;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.time.LocalDate;
import java.util.Map;

import static com.studiop.dormmanagementsystem.entity.enums.FridgeType.*;
import static com.studiop.dormmanagementsystem.entity.enums.PaymentStatus.PAID;
import static com.studiop.dormmanagementsystem.entity.enums.PaymentStatus.REFUNDED;
import static com.studiop.dormmanagementsystem.entity.enums.PaymentType.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

@DataJpaTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:round_dashboard;MODE=MySQL;NON_KEYWORDS=MEMBER,ROUND",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({RoundService.class, MemberService.class})
class RoundDashboardTest {
    private static final LocalDate DATE = LocalDate.of(2026, 3, 2);

    @Autowired EntityManager em;
    @Autowired RoundService rounds;
    @Autowired MemberService members;

    @Test
    void fridgeManagementMarksOnlyMembersWithActiveMedicinePayments() {
        Round current = round(0);
        Building building = building("새롬관", ALL);
        Member medicine = member("1001", building);
        Member refunded = member("1002", building);
        Member regular = member("1003", building);
        apply(current, medicine, REFRIGERATOR);
        apply(current, refunded, REFRIGERATOR);
        apply(current, regular, REFRIGERATOR);
        payment(medicine, MEDICINE, PAID);
        payment(medicine, MEDICINE, PAID);
        payment(medicine, ON_SITE, PAID);
        payment(refunded, MEDICINE, REFUNDED);
        payment(refunded, ON_SITE, PAID);
        payment(regular, BANK_TRANSFER, PAID);
        em.flush();
        em.clear();

        assertThat(members.getAllMemberWithApplications())
                .extracting(MemberFridgeApplicationResponse::studentId, MemberFridgeApplicationResponse::medicine)
                .containsExactlyInAnyOrder(tuple("1001", true), tuple("1002", false), tuple("1003", false));
    }

    @Test
    void excludesActiveMedicineFromBothTotalUsersAndBuildingCards() {
        Round current = round(0);
        Building saerom = building("새롬관", ALL);
        Building irom = building("이롬관", ALL);
        Member first = member("1001", saerom);
        Member second = member("1002", irom);
        Member third = member("1003", saerom);
        Member fourth = member("1004", irom);
        apply(current, first, ALL);
        apply(current, second, REFRIGERATOR);
        apply(current, third, ALL);
        apply(current, fourth, FREEZER);
        payment(first, MEDICINE, PAID);
        payment(first, MEDICINE, PAID);
        payment(first, ON_SITE, PAID);
        payment(second, MEDICINE, PAID);
        payment(third, MEDICINE, REFUNDED);
        payment(third, ON_SITE, PAID);
        payment(fourth, BANK_TRANSFER, PAID);

        Member previous = member("1005", saerom);
        payment(previous, MEDICINE, PAID);
        apply(round(-1), previous, FREEZER);
        apply(round(1), member("1006", irom), REFRIGERATOR);
        payment(member("1007", irom), MEDICINE, PAID);
        em.flush();
        em.clear();

        assertThat(rounds.getDashboard(current.getId())).isEqualTo(new RoundDashboardResponse(
                2, 2, Map.of(saerom.getId(), Map.of(REFRIGERATOR, 1, FREEZER, 1),
                             irom.getId(), Map.of(FREEZER, 1))));
        // 약품은 대시보드에서만 제외되어 신청 화면의 실제 사용량에는 남는다.
        assertThat(rounds.getFridgeCountByBuilding(current.getId())).isEqualTo(Map.of(
                saerom.getId(), Map.of(REFRIGERATOR, 2, FREEZER, 2),
                irom.getId(), Map.of(REFRIGERATOR, 1, FREEZER, 1)));
    }

    @Test
    void additionalMedicineApplicationLeavesTotalAndBuildingCountsUnchanged() {
        Round current = round(0);
        Building saerom = building("새롬관", ALL);
        Building iroom = building("이룸관", ALL);
        Member regular = member("2001", iroom);
        payment(regular, BANK_TRANSFER, PAID);
        apply(current, regular, REFRIGERATOR);

        Member fridge = member("2002", saerom);
        payment(fridge, MEDICINE, PAID);
        apply(current, fridge, REFRIGERATOR);
        Member freezer = member("2003", iroom);
        payment(freezer, MEDICINE, PAID);
        apply(current, freezer, FREEZER);
        em.flush();
        var expected = Map.of(iroom.getId(), Map.of(REFRIGERATOR, 1));
        assertThat(rounds.getDashboard(current.getId())).isEqualTo(new RoundDashboardResponse(1, 2, expected));

        Member additional = member("2004", iroom);
        payment(additional, MEDICINE, PAID);
        apply(current, additional, REFRIGERATOR);
        em.flush();
        assertThat(rounds.getDashboard(current.getId())).isEqualTo(new RoundDashboardResponse(1, 3, expected));
    }

    @Test
    void changingPaymentTypeOrRefundingRecomputesBothTotalUsersAndCards() {
        Round current = round(0);
        Building building = building("통합관", COMBINED);
        Member member = member("1010", building);
        Payment payment = payment(member, BANK_TRANSFER, PAID);
        apply(current, member, COMBINED);
        apply(current, member, COMBINED);
        em.flush();

        var regular = new RoundDashboardResponse(1, 0, Map.of(building.getId(), Map.of(COMBINED, 1)));
        assertThat(rounds.getDashboard(current.getId())).isEqualTo(regular);

        payment.updatePayment(member.getStudentId(), 0, DATE, PAID, MEDICINE);
        em.flush();
        assertThat(rounds.getDashboard(current.getId())).isEqualTo(new RoundDashboardResponse(0, 1, Map.of()));

        payment.updatePayment(member.getStudentId(), 0, DATE, REFUNDED, MEDICINE);
        em.flush();
        assertThat(rounds.getDashboard(current.getId())).isEqualTo(regular);
    }

    @Test
    void distinguishesEmptyAndMissingRounds() {
        Long id = round(0).getId();
        em.flush();
        assertThat(rounds.getDashboard(id)).isEqualTo(new RoundDashboardResponse(0, 0, Map.of()));
        assertThatThrownBy(() -> rounds.getDashboard(-1L)).isInstanceOf(EntityException.class)
                .hasMessage(ErrorCode.RESOURCE_NOT_FOUND.getMessage());
    }

    private Round round(int offset) {
        LocalDate start = DATE.plusWeeks(offset);
        Round round = Round.builder().name(start.toString()).startDate(start).endDate(start.plusDays(6)).build();
        em.persist(round);
        return round;
    }

    private Building building(String name, FridgeType type) {
        Building building = Building.builder().name(name).type(type).build();
        em.persist(building);
        return building;
    }

    private Member member(String studentId, Building building) {
        Member member = Member.builder().studentId(studentId).name("관생").phone("010-0000-0000")
                .building(building).roomNumber("101").paymentStatus(PAID).build();
        em.persist(member);
        return member;
    }

    private Payment payment(Member member, PaymentType type, PaymentStatus status) {
        Payment payment = Payment.builder().studentId(member.getStudentId()).date(DATE)
                .amount(0).type(type).status(status).build();
        em.persist(payment);
        return payment;
    }

    private void apply(Round round, Member member, FridgeType type) {
        em.persist(FridgeApplication.builder().round(round).member(member).building(member.getBuilding())
                .type(type).appliedAt(round.getStartDate().atStartOfDay()).build());
    }
}

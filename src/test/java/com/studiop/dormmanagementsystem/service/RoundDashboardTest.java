package com.studiop.dormmanagementsystem.service;

import com.studiop.dormmanagementsystem.entity.Building;
import com.studiop.dormmanagementsystem.entity.FridgeApplication;
import com.studiop.dormmanagementsystem.entity.Member;
import com.studiop.dormmanagementsystem.entity.Payment;
import com.studiop.dormmanagementsystem.entity.Round;
import com.studiop.dormmanagementsystem.entity.dto.FridgeApplicationInfo;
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
    void fridgeManagementMarksMedicinePerApplication() {
        Round previous = round(-1);
        Round current = round(0);
        Building building = building("새롬관", ALL);
        Member switched = member("1001", building);
        Member regular = member("1002", building);
        applyMedicine(previous, switched, REFRIGERATOR);
        apply(current, switched, REFRIGERATOR);
        apply(current, regular, REFRIGERATOR);
        em.flush();
        em.clear();

        var responses = members.getAllMemberWithApplications();
        assertThat(responses)
                .filteredOn(response -> response.studentId().equals("1001"))
                .flatExtracting(MemberFridgeApplicationResponse::fridgeApplications)
                .extracting(FridgeApplicationInfo::roundId, FridgeApplicationInfo::medicine)
                .containsExactlyInAnyOrder(tuple(previous.getId(), true), tuple(current.getId(), false));
        assertThat(responses)
                .filteredOn(response -> response.studentId().equals("1002"))
                .flatExtracting(MemberFridgeApplicationResponse::fridgeApplications)
                .extracting(FridgeApplicationInfo::medicine)
                .containsExactly(false);
    }

    @Test
    void excludesMedicineApplicationsFromBothTotalUsersAndBuildingCards() {
        Round current = round(0);
        Building saerom = building("새롬관", ALL);
        Building irom = building("이롬관", ALL);
        applyMedicine(current, member("1001", saerom), ALL);
        applyMedicine(current, member("1002", irom), REFRIGERATOR);
        apply(current, member("1003", saerom), ALL);
        apply(current, member("1004", irom), FREEZER);

        // 다른 회차의 약품 신청과 약품 대상자 등록 여부는 이번 회차 집계에 영향을 주지 않는다.
        applyMedicine(round(-1), member("1005", saerom), FREEZER);
        Member registeredOnly = member("1006", irom);
        payment(registeredOnly, MEDICINE, PAID);
        apply(current, registeredOnly, REFRIGERATOR);
        em.flush();
        em.clear();

        assertThat(rounds.getDashboard(current.getId())).isEqualTo(new RoundDashboardResponse(
                3, 2, Map.of(saerom.getId(), Map.of(REFRIGERATOR, 1, FREEZER, 1),
                             irom.getId(), Map.of(REFRIGERATOR, 1, FREEZER, 1))));
        // 약품은 대시보드에서만 제외되어 신청 화면의 실제 사용량에는 남는다.
        assertThat(rounds.getFridgeCountByBuilding(current.getId())).isEqualTo(Map.of(
                saerom.getId(), Map.of(REFRIGERATOR, 2, FREEZER, 2),
                irom.getId(), Map.of(REFRIGERATOR, 2, FREEZER, 1)));
    }

    @Test
    void additionalMedicineApplicationLeavesTotalAndBuildingCountsUnchanged() {
        Round current = round(0);
        Building saerom = building("새롬관", ALL);
        Building iroom = building("이룸관", ALL);
        apply(current, member("2001", iroom), REFRIGERATOR);
        applyMedicine(current, member("2002", saerom), REFRIGERATOR);
        applyMedicine(current, member("2003", iroom), FREEZER);
        em.flush();
        var expected = Map.of(iroom.getId(), Map.of(REFRIGERATOR, 1));
        assertThat(rounds.getDashboard(current.getId())).isEqualTo(new RoundDashboardResponse(1, 2, expected));

        applyMedicine(current, member("2004", iroom), REFRIGERATOR);
        em.flush();
        assertThat(rounds.getDashboard(current.getId())).isEqualTo(new RoundDashboardResponse(1, 3, expected));
    }

    @Test
    void keepsPastRoundsWhenMedicineUserStartsPaying() {
        Round previous = round(-1);
        Round current = round(0);
        Building building = building("통합관", COMBINED);
        Member member = member("1010", building);
        Payment medicine = payment(member, MEDICINE, PAID);
        applyMedicine(previous, member, COMBINED);
        // 다음 회차부터 납부하고 일반으로 신청한다.
        payment(member, BANK_TRANSFER, PAID);
        apply(current, member, COMBINED);
        em.flush();

        var medicineOnly = new RoundDashboardResponse(0, 1, Map.of());
        var regular = new RoundDashboardResponse(1, 0, Map.of(building.getId(), Map.of(COMBINED, 1)));
        assertThat(rounds.getDashboard(previous.getId())).isEqualTo(medicineOnly);
        assertThat(rounds.getDashboard(current.getId())).isEqualTo(regular);

        // 납부 기록을 나중에 바꾸거나 환불해도 지난 회차의 집계는 바뀌지 않는다.
        medicine.updatePayment(member.getStudentId(), 0, DATE, REFUNDED, MEDICINE);
        em.flush();
        assertThat(rounds.getDashboard(previous.getId())).isEqualTo(medicineOnly);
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
        persistApplication(round, member, type, false);
    }

    private void applyMedicine(Round round, Member member, FridgeType type) {
        persistApplication(round, member, type, true);
    }

    private void persistApplication(Round round, Member member, FridgeType type, boolean medicine) {
        em.persist(FridgeApplication.builder().round(round).member(member).building(member.getBuilding())
                .type(type).medicine(medicine).appliedAt(round.getStartDate().atStartOfDay()).build());
    }
}

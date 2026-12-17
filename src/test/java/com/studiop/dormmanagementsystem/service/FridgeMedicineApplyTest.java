package com.studiop.dormmanagementsystem.service;

import com.studiop.dormmanagementsystem.entity.Building;
import com.studiop.dormmanagementsystem.entity.Round;
import com.studiop.dormmanagementsystem.entity.Survey;
import com.studiop.dormmanagementsystem.entity.dto.FridgeApplicationDto;
import com.studiop.dormmanagementsystem.entity.dto.FridgeApplyRequest;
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
        "spring.datasource.url=jdbc:h2:mem:fridge_medicine_test;MODE=MySQL;NON_KEYWORDS=MEMBER,ROUND",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({MemberService.class, FridgeService.class, RoundService.class})
class FridgeMedicineApplyTest {
    private static final String STUDENT = "202600002";
    private static final LocalDate DATE = LocalDate.of(2026, 3, 2);

    @Autowired EntityManager em;
    @Autowired FridgeService fridge;
    @MockitoBean SurveyService surveys;
    @MockitoBean PaymentService payments;
    private Long previousRoundId;
    private Long currentRoundId;

    @BeforeEach
    void setUp() {
        Building building = Building.builder().name("테스트관").type(FridgeType.ALL).build();
        em.persist(building);
        Round previous = Round.builder().name("1회차").startDate(DATE).endDate(DATE.plusDays(6)).build();
        Round current = Round.builder().name("2회차").startDate(DATE.plusWeeks(1)).endDate(DATE.plusWeeks(1).plusDays(6)).build();
        em.persist(previous);
        em.persist(current);
        previousRoundId = previous.getId();
        currentRoundId = current.getId();
        when(surveys.getSurveys(STUDENT)).thenReturn(List.of(Survey.builder()
                .name("관생").phoneNumber("010-0000-0000").building(building).roomNumber("101").agreed(true).build()));
        em.flush();
        em.clear();
    }

    private void givenPayments(PaymentStatus regular, boolean medicineEligible) {
        when(payments.getPaymentStatus(STUDENT)).thenReturn(regular);
        when(payments.isMedicineEligible(STUDENT)).thenReturn(medicineEligible);
    }

    @Test
    void medicineEligibleStudentAppliesForMedicineWithoutRegularPayment() {
        givenPayments(PaymentStatus.NONE, true);

        var info = fridge.getMemberInfo(STUDENT);
        assertThat(info.isPaid()).isEqualTo(PaymentStatus.NONE);
        assertThat(info.medicineEligible()).isTrue();

        fridge.apply(new FridgeApplyRequest(currentRoundId, STUDENT, "REFRIGERATOR", true));
        em.flush();
        em.clear();
        assertThat(fridge.getFridgeByMemberInfo(STUDENT))
                .extracting(FridgeApplicationDto::type, FridgeApplicationDto::medicine)
                .containsExactly(tuple(FridgeType.REFRIGERATOR, true));
    }

    @Test
    void rejectsMedicineApplicationFromStudentNotRegisteredAsMedicineUser() {
        givenPayments(PaymentStatus.PAID, false);

        assertThatThrownBy(() -> fridge.apply(new FridgeApplyRequest(currentRoundId, STUDENT, "REFRIGERATOR", true)))
                .isInstanceOf(EntityException.class)
                .hasMessage(ErrorCode.MEDICINE_APPLICATION_NOT_ELIGIBLE.getMessage());
    }

    @Test
    void rejectsRegularApplicationFromMedicineOnlyStudent() {
        givenPayments(PaymentStatus.NONE, true);

        assertThatThrownBy(() -> fridge.apply(new FridgeApplyRequest(currentRoundId, STUDENT, "REFRIGERATOR", false)))
                .isInstanceOf(EntityException.class)
                .hasMessage(ErrorCode.APPLICATION_CONDITION_NOT_MET.getMessage());
    }

    @Test
    void switchingToRegularKeepsPreviousMedicineApplication() {
        givenPayments(PaymentStatus.NONE, true);
        fridge.apply(new FridgeApplyRequest(previousRoundId, STUDENT, "REFRIGERATOR", true));

        // 다음 회차에 납부하고 일반으로 신청한다.
        givenPayments(PaymentStatus.PAID, true);
        fridge.apply(new FridgeApplyRequest(currentRoundId, STUDENT, "FREEZER", false));
        em.flush();
        em.clear();

        assertThat(fridge.getFridgeByMemberInfo(STUDENT))
                .extracting(application -> application.round().id(), FridgeApplicationDto::medicine)
                .containsExactlyInAnyOrder(tuple(previousRoundId, true), tuple(currentRoundId, false));
    }
}

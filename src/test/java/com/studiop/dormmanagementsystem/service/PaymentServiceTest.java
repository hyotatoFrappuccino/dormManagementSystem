package com.studiop.dormmanagementsystem.service;

import com.studiop.dormmanagementsystem.entity.Payment;
import com.studiop.dormmanagementsystem.entity.dto.PaymentDto;
import com.studiop.dormmanagementsystem.entity.dto.PaymentRequest;
import com.studiop.dormmanagementsystem.entity.dto.PaymentUpdateRequest;
import com.studiop.dormmanagementsystem.entity.enums.PaymentStatus;
import com.studiop.dormmanagementsystem.repository.PaymentRepository;
import jakarta.validation.Validation;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PaymentServiceTest {
    @ParameterizedTest
    @ValueSource(strings = {"BANK_TRANSFER", "ON_SITE", "MEDICINE"})
    void preservesPaymentTypeThroughRegistrationAndRefund(String type) {
        var repository = mock(PaymentRepository.class);
        var service = new PaymentService(repository, mock(BusinessService.class));
        var date = LocalDate.of(2026, 3, 2);
        var registration = new PaymentRequest("202600001", 7000, date, type);
        var refund = new PaymentUpdateRequest("202600001", 7000, date, "REFUNDED", type);
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var validator = factory.getValidator();
            assertThat(validator.validate(registration)).isEmpty();
            assertThat(validator.validate(refund)).isEmpty();
        }

        when(repository.save(any(Payment.class))).thenAnswer(call -> call.getArgument(0));
        Payment payment = service.addPayment(registration);
        when(repository.findById(1L)).thenReturn(Optional.of(payment));
        when(repository.findAllByStudentId("202600001")).thenReturn(List.of(payment));
        boolean medicine = type.equals("MEDICINE");
        assertThat(PaymentDto.fromEntity(payment).type().name()).isEqualTo(type);
        // 약품 대상자 등록은 일반 납부로 보지 않고, 약품 대상자 여부로만 판단한다.
        assertThat(service.getPaymentStatus("202600001")).isEqualTo(medicine ? PaymentStatus.NONE : PaymentStatus.PAID);
        assertThat(service.isMedicineEligible("202600001")).isEqualTo(medicine);

        service.updatePayment(1L, refund);
        assertThat(service.getDtoById(1L).type().name()).isEqualTo(type);
        assertThat(service.getPaymentStatus("202600001")).isEqualTo(medicine ? PaymentStatus.NONE : PaymentStatus.REFUNDED);
        assertThat(service.isMedicineEligible("202600001")).isFalse();
    }
}

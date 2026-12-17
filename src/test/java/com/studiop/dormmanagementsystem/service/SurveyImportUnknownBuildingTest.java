package com.studiop.dormmanagementsystem.service;

import com.studiop.dormmanagementsystem.entity.Building;
import com.studiop.dormmanagementsystem.entity.Survey;
import com.studiop.dormmanagementsystem.entity.dto.SurveyImportResult;
import com.studiop.dormmanagementsystem.entity.enums.FridgeType;
import com.studiop.dormmanagementsystem.repository.SurveyRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@DataJpaTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:survey_import_unknown_building_test;MODE=MySQL;NON_KEYWORDS=MEMBER,ROUND",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({SurveyTransactionService.class, AppConfigService.class, BuildingService.class})
class SurveyImportUnknownBuildingTest {
    private static final List<Object> HEADER = List.of("타임스탬프", "학번", "이름", "전화번호", "건물", "호실");

    @Autowired EntityManager em;
    @Autowired SurveyTransactionService surveyTransactionService;
    @Autowired SurveyRepository surveyRepository;
    @MockitoBean GoogleSheetsService googleSheetsService;

    @BeforeEach
    void setUp() {
        em.persist(Building.builder().name("현재관").type(FridgeType.ALL).build());
        em.flush();
    }

    @Test
    void 존재하지_않는_건물명을_적은_행은_저장하지_않고_건너뛴_행으로_알려준다() throws Exception {
        when(googleSheetsService.getSurveyResponses()).thenReturn(List.of(
                HEADER,
                List.<Object>of("2026. 9. 7 오후 3:00:00", "202600001", "홍길동", "01012345678", "현재관", "101호"),
                List.<Object>of("2026. 9. 7 오후 3:05:00", "202600002", "김철수", "01087654321", "없는관", "102호")));

        SurveyImportResult result = surveyTransactionService.updateSurvey();

        List<Survey> surveys = surveyRepository.findAll();
        assertThat(surveys).hasSize(1);
        assertThat(surveys.get(0).getStudentId()).isEqualTo("202600001");
        assertThat(surveys.get(0).getBuilding().getName()).isEqualTo("현재관");

        assertThat(result.savedCount()).isEqualTo(1);
        assertThat(result.skippedRows()).containsExactly(
                new SurveyImportResult.SkippedRow(3, "202600002", "김철수", "없는관"));
    }

    @Test
    void 모든_행의_건물명이_존재하면_건너뛴_행_없이_전부_저장한다() throws Exception {
        when(googleSheetsService.getSurveyResponses()).thenReturn(List.of(
                HEADER,
                List.<Object>of("2026. 9. 7 오후 3:00:00", "202600001", "홍길동", "01012345678", "현재관", "101호")));

        SurveyImportResult result = surveyTransactionService.updateSurvey();

        assertThat(surveyRepository.findAll()).hasSize(1);
        assertThat(result.savedCount()).isEqualTo(1);
        assertThat(result.skippedRows()).isEmpty();
    }

    @Test
    void 시트에_응답이_없으면_저장한_행과_건너뛴_행이_모두_없다() throws Exception {
        when(googleSheetsService.getSurveyResponses()).thenReturn(List.of(HEADER));

        SurveyImportResult result = surveyTransactionService.updateSurvey();

        assertThat(surveyRepository.findAll()).isEmpty();
        assertThat(result.savedCount()).isZero();
        assertThat(result.skippedRows()).isEmpty();
    }
}

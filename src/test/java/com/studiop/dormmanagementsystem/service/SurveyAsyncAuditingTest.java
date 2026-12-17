package com.studiop.dormmanagementsystem.service;

import com.studiop.dormmanagementsystem.config.AsyncConfig;
import com.studiop.dormmanagementsystem.entity.AppConfig;
import com.studiop.dormmanagementsystem.entity.Building;
import com.studiop.dormmanagementsystem.entity.Survey;
import com.studiop.dormmanagementsystem.entity.enums.AppConfigKey;
import com.studiop.dormmanagementsystem.entity.enums.FridgeType;
import com.studiop.dormmanagementsystem.repository.AppConfigRepository;
import com.studiop.dormmanagementsystem.repository.BuildingRepository;
import com.studiop.dormmanagementsystem.repository.SurveyRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.autoconfigure.task.TaskExecutionAutoConfiguration;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@DataJpaTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:survey_async_auditing_test;MODE=MySQL;NON_KEYWORDS=MEMBER,ROUND",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ImportAutoConfiguration(TaskExecutionAutoConfiguration.class)
@Import({AsyncConfig.class, SurveyService.class, SurveyTransactionService.class, AppConfigService.class})
@Transactional(propagation = Propagation.NOT_SUPPORTED) // 비동기 스레드가 커밋한 데이터를 테스트에서 조회
class SurveyAsyncAuditingTest {

    @Autowired SurveyService surveyService;
    @Autowired SurveyRepository surveyRepository;
    @Autowired AppConfigRepository appConfigRepository;
    @Autowired BuildingRepository buildingRepository;
    @MockitoBean GoogleSheetsService googleSheetsService;
    @MockitoBean BuildingService buildingService;

    @AfterEach
    void tearDown() {
        surveyRepository.deleteAll();
        appConfigRepository.deleteAll();
        buildingRepository.deleteAll();
    }

    @Test
    @WithMockUser(username = "admin1")
    void 비동기로_서약서를_불러와도_요청한_관리자가_감사_필드에_기록된다() throws Exception {
        Thread testThread = Thread.currentThread();
        AtomicReference<Thread> workerThread = new AtomicReference<>();
        Building building = buildingRepository.save(Building.builder().name("현재관").type(FridgeType.ALL).build());
        when(googleSheetsService.getSurveyResponses()).thenAnswer(invocation -> {
            workerThread.set(Thread.currentThread());
            return List.of(
                    List.<Object>of("타임스탬프", "학번", "이름", "전화번호", "건물", "호실"),
                    List.<Object>of("2026. 9. 7 오후 3:00:00", "202600001", "홍길동", "01012345678", "현재관", "101호"));
        });
        when(buildingService.getAllBuildingsEntity()).thenReturn(List.of(building));

        surveyService.updateSurveyFromGoogleSheets().get();

        assertThat(workerThread.get()).isNotNull().isNotSameAs(testThread);
        List<Survey> surveys = surveyRepository.findAll();
        assertThat(surveys).hasSize(1);
        assertThat(surveys.get(0).getCreatedBy()).isEqualTo("admin1");
        AppConfig lastFetchedTime = appConfigRepository.findByConfigKey(AppConfigKey.LAST_FETCHED_TIME).orElseThrow();
        assertThat(lastFetchedTime.getCreatedBy()).isEqualTo("admin1");
        assertThat(lastFetchedTime.getLastModifiedBy()).isEqualTo("admin1");
    }
}

package com.studiop.dormmanagementsystem.entity.dto;

import java.util.List;

public record SurveyImportResult(int savedCount, List<SkippedRow> skippedRows) {

    public static SurveyImportResult empty() {
        return new SurveyImportResult(0, List.of());
    }

    public record SkippedRow(int rowNumber, String studentId, String name, String buildingName) {
    }
}

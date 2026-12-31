package com.onlineexam.platform.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class StudentResultHistoryItemResponse {
    private Long examAttemptId;
    private Long examId;
    private String examName;
    private String subjectName;
    private BigDecimal score;
    private LocalDateTime submittedAt;
    private LocalDateTime examEndTime;
    private boolean resultAvailable;
}

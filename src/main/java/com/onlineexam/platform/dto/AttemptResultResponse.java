package com.onlineexam.platform.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AttemptResultResponse {
    private Long examAttemptId;
    private Long examId;
    private String examName;
    private BigDecimal score;
    private LocalDateTime startedAt;
    private LocalDateTime submittedAt;
    private List<AttemptQuestionResponse> questions;
    private Set<Long> correctChoiceIds;
}
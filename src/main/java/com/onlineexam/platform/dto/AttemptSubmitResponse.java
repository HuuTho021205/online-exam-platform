package com.onlineexam.platform.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@NoArgsConstructor
@AllArgsConstructor
@Data
public class AttemptSubmitResponse {
    private Long examAttemptId;
    private BigDecimal score;
    private LocalDateTime submittedAt;
}

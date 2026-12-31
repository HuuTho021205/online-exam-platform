package com.onlineexam.platform.dto;

import com.onlineexam.platform.entity.ExamAttemptStatus;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ExamResultRowResponse {
    private Long studentId;
    private String fullName;
    private String className;
    private ExamAttemptStatus attemptStatus; // null = chưa thi
    private BigDecimal score;
    private LocalDateTime submittedAt;
}
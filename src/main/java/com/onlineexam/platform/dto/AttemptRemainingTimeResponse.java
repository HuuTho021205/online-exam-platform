package com.onlineexam.platform.dto;

import com.onlineexam.platform.entity.ExamAttemptStatus;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@NoArgsConstructor
@AllArgsConstructor
@Data
public class AttemptRemainingTimeResponse {
    private long remainingSeconds;
    private ExamAttemptStatus status;
}

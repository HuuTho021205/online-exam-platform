package com.onlineexam.platform.dto;

import com.onlineexam.platform.entity.ExamAttemptStatus;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@NoArgsConstructor
@AllArgsConstructor
@Data
public class ExamAttemptResponse {
    private Long examAttemptId;
    private Long examId;
    private String examName;
    private LocalDateTime startedAt;
    private LocalDateTime deadlineAt;
    private long remainingSeconds;
    private ExamAttemptStatus examAttemptStatus;
    private List<AttemptQuestionResponse> attemptQuestionResponse = new ArrayList<>();
}

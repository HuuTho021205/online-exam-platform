package com.onlineexam.platform.service;

import com.onlineexam.platform.dto.AttemptRemainingTimeResponse;
import com.onlineexam.platform.dto.ExamAttemptResponse;

public interface ExamAttemptService {
    Long startOrResumeAttempt(Long examId, Long studentId);
    ExamAttemptResponse getExamAttempt(Long examAttemptId, Long studentId);
    AttemptRemainingTimeResponse getRemainingTime(Long examAttemptId, Long studentId);
}

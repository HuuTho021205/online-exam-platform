package com.onlineexam.platform.service;

import com.onlineexam.platform.dto.*;

import java.util.List;

public interface ExamAttemptService {
    Long startOrResumeAttempt(Long examId, Long studentId);
    ExamAttemptResponse getExamAttempt(Long examAttemptId, Long studentId);
    AttemptRemainingTimeResponse getRemainingTime(Long examAttemptId, Long studentId);
    AttemptAnswerResponse saveAnswer(Long examAttemptId, Long studentId, AttemptAnswerRequest request);
    AttemptSubmitResponse submitAttempt(Long attemptId, Long studentId);
    AttemptResultResponse getAttemptResult(Long attemptId, Long studentId);
    AttemptSubmitResponse getSubmittedAttempt(Long attemptId, Long studentId);
    List<StudentResultHistoryItemResponse> getResultHistory(Long studentId);
}

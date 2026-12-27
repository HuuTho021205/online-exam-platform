package com.onlineexam.platform.service;

public interface ExamAttemptService {
    Long startOrResumeAttempt(Long examId, Long studentId);
}

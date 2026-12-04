package com.onlineexam.platform.service;

import com.onlineexam.platform.dto.ExamRequest;

public interface ExamService {
    Long createExam(ExamRequest examRequest, Long lecturerId);
    void updateExam(Long examId,ExamRequest examRequest, Long lecturerId);
    void deleteExam(Long examId, Long lecturerId);
    ExamRequest getExamById(Long examId, Long lecturerId);
}

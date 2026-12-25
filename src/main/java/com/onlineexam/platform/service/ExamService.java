package com.onlineexam.platform.service;

import com.onlineexam.platform.dto.ExamDetailResponse;
import com.onlineexam.platform.dto.ExamRequest;
import com.onlineexam.platform.dto.ExamResponse;
import com.onlineexam.platform.dto.StudentExamListResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface ExamService {
    Page<ExamResponse> getAllExam(Pageable pageable, long lecturerId);
    ExamDetailResponse getExamDetailById(Long examId, Long lecturerId);
    Long createExam(ExamRequest examRequest, Long lecturerId);
    void updateExam(Long examId,ExamRequest examRequest, Long lecturerId);
    void deleteExam(Long examId, Long lecturerId);
    ExamRequest getExamById(Long examId, Long lecturerId);
    StudentExamListResponse getExamsForStudent(Long studentId);
}

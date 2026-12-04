package com.onlineexam.platform.service.implement;

import com.onlineexam.platform.dto.ExamRequest;
import com.onlineexam.platform.service.ExamService;
import org.springframework.stereotype.Service;

@Service
public class ExamServiceImpl implements ExamService {
    @Override
    public Long createExam(ExamRequest examRequest, Long lecturerId) {
        return 0L;
    }

    @Override
    public void updateExam(Long examId, ExamRequest examRequest, Long lecturerId) {

    }

    @Override
    public void deleteExam(Long examId, Long lecturerId) {

    }

    @Override
    public ExamRequest getExamById(Long examId, Long lecturerId) {
        return null;
    }
}

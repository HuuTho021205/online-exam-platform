package com.onlineexam.platform.service.implement;

import com.onlineexam.platform.entity.ExamAttempt;
import com.onlineexam.platform.entity.ExamAttemptStatus;
import com.onlineexam.platform.repository.ExamAttemptRepository;
import com.onlineexam.platform.repository.ExamRepository;
import com.onlineexam.platform.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Component
@RequiredArgsConstructor
public class ExamAttemptCreator {
    private final ExamAttemptRepository examAttemptRepository;
    private final ExamRepository examRepository;
    private final UserRepository userRepository;

    @Transactional
    public Long create(Long examId, Long studentId, LocalDateTime startedAt, LocalDateTime deadlineAt) {
        ExamAttempt newExamAttempt = new ExamAttempt();
        newExamAttempt.setExam(examRepository.getReferenceById(examId));
        newExamAttempt.setStudent(userRepository.getReferenceById(studentId));
        newExamAttempt.setStatus(ExamAttemptStatus.IN_PROGRESS);
        newExamAttempt.setStartedAt(startedAt);
        newExamAttempt.setDeadlineAt(deadlineAt);
        newExamAttempt.setScore(null);
        newExamAttempt.setSubmittedAt(null);
        return examAttemptRepository.saveAndFlush(newExamAttempt).getExamAttemptId();
    }
}

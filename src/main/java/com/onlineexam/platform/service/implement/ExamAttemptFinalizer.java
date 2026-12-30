package com.onlineexam.platform.service.implement;

import com.onlineexam.platform.dto.AttemptSubmitResponse;
import com.onlineexam.platform.entity.ExamAttempt;
import com.onlineexam.platform.entity.ExamAttemptStatus;
import com.onlineexam.platform.exception.ResourceNotFoundException;
import com.onlineexam.platform.repository.AttemptAnswerRepository;
import com.onlineexam.platform.repository.ExamAttemptRepository;
import com.onlineexam.platform.repository.ExamQuestionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDateTime;

@Component
@RequiredArgsConstructor
public class ExamAttemptFinalizer {
    private final ExamAttemptRepository examAttemptRepository;
    private final ExamQuestionRepository examQuestionRepository;
    private final AttemptAnswerRepository attemptAnswerRepository;
    private final Clock clock;

    @Transactional
    public AttemptSubmitResponse finalizeAttempt(Long examAttemptId, Long studentId) {
        ExamAttempt examAttempt = examAttemptRepository.findForUpdate(examAttemptId, studentId)
                .orElseThrow(() -> new ResourceNotFoundException("ExamAttempt", "examAttemptId", examAttemptId));

        if (examAttempt.getStatus() == ExamAttemptStatus.SUBMITTED) {
            return new AttemptSubmitResponse(
                    examAttempt.getExamAttemptId(),
                    examAttempt.getScore(),
                    examAttempt.getSubmittedAt()
            );
        }

        LocalDateTime now = LocalDateTime.now(clock);
        LocalDateTime submittedAt = now.isBefore(examAttempt.getDeadlineAt())
                ? now
                : examAttempt.getDeadlineAt();

        int totalQuestions = examQuestionRepository.countByExam_ExamId(examAttempt.getExam().getExamId());
        BigDecimal score;
        if (totalQuestions == 0) {
            score = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        } else {
            long correctCount = attemptAnswerRepository.countCorrectAnswers(examAttemptId);
            score = BigDecimal.valueOf(correctCount)
                    .multiply(BigDecimal.TEN)
                    .divide(BigDecimal.valueOf(totalQuestions), 2, RoundingMode.HALF_UP);
        }

        examAttempt.setStatus(ExamAttemptStatus.SUBMITTED);
        examAttempt.setSubmittedAt(submittedAt);
        examAttempt.setScore(score);

        return new AttemptSubmitResponse(
                examAttempt.getExamAttemptId(),
                examAttempt.getScore(),
                examAttempt.getSubmittedAt()
        );
    }
}
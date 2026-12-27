package com.onlineexam.platform.repository;

import com.onlineexam.platform.entity.AttemptAnswer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AttemptAnswerRepository extends JpaRepository<AttemptAnswer, Long> {
    List<AttemptAnswer> findByExamAttempt_ExamAttemptId(Long examAttemptId);

    Optional<AttemptAnswer> findByExamAttempt_ExamAttemptIdAndQuestion_QuestionId(
            Long examAttemptId, Long questionId);
}

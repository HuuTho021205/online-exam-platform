package com.onlineexam.platform.repository;

import com.onlineexam.platform.entity.AttemptAnswer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface AttemptAnswerRepository extends JpaRepository<AttemptAnswer, Long> {
    List<AttemptAnswer> findByExamAttempt_ExamAttemptId(Long examAttemptId);

    Optional<AttemptAnswer> findByExamAttempt_ExamAttemptIdAndQuestion_QuestionId(
            Long examAttemptId, Long questionId);
    @Query("""
    SELECT COUNT(DISTINCT aa.question.questionId)
    FROM AttemptAnswer aa
    JOIN aa.examAttempt ea
    JOIN aa.choice c
    WHERE ea.examAttemptId = :examAttemptId
      AND c.isCorrect = true
      AND c.question.questionId = aa.question.questionId
      AND EXISTS (
          SELECT eq.examQuestionId
          FROM ExamQuestion eq
          WHERE eq.exam.examId = ea.exam.examId
            AND eq.question.questionId = aa.question.questionId
      )
""")
    long countCorrectAnswers(@Param("examAttemptId") Long examAttemptId);
}

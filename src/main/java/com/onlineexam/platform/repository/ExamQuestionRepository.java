package com.onlineexam.platform.repository;

import com.onlineexam.platform.entity.ExamQuestion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ExamQuestionRepository extends JpaRepository<ExamQuestion, Long> {
    boolean existsByQuestion_QuestionId(Long questionId);
    @Query("""
    SELECT eq.exam.examId, COUNT(eq)
    FROM ExamQuestion eq
    WHERE eq.exam.examId IN :examIds
    GROUP BY eq.exam.examId
    """)
    List<Object[]> countQuestionsByExamIds(@Param("examIds") List<Long> examIds);
    @Query("""
    SELECT eq
    FROM ExamQuestion eq
    JOIN FETCH eq.question
    WHERE eq.exam.examId = :examId
    ORDER BY eq.questionOrder ASC
    """)
    List<ExamQuestion> findByExamIdWithQuestion(@Param("examId") Long examId);

    int countByExam_ExamId(Long examExamId);
    void deleteByExam_ExamId(Long examExamId);
    List<ExamQuestion> findByExam_ExamIdOrderByQuestionOrderAsc(Long examId);
    boolean existsByExam_ExamIdAndQuestion_QuestionId(Long examId, Long questionId);
}

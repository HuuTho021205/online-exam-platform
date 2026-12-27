package com.onlineexam.platform.repository;

import com.onlineexam.platform.entity.ExamAttempt;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface ExamAttemptRepository extends JpaRepository<ExamAttempt, Long> {
    @Query("""
            SELECT COUNT(ea) > 0
            FROM ExamAttempt ea
            JOIN ExamQuestion eq ON ea.exam.examId = eq.exam.examId
            WHERE eq.question.questionId = :questionId
            """)
    boolean existsAttemptByQuestionId(@Param("questionId") Long questionId);
    boolean existsByExam_ExamId(Long examId);
    @Query("""
    SELECT DISTINCT ea.exam.examId
    FROM ExamAttempt ea
    WHERE ea.exam.examId IN :examIds
    """)
    Set<Long> findAttemptedExamIds(@Param("examIds") List<Long> examIds);

    @Query("""
            SELECT ea.exam.examId, ea.status
            FROM ExamAttempt ea
            WHERE ea.student.userId = :studentId
              AND ea.exam.examId IN :examIds
            """)
    List<Object[]> findAttemptStatusesByStudent(
            @Param("studentId") Long studentId,
            @Param("examIds") List<Long> examIds);
    Optional<ExamAttempt> findByExam_ExamIdAndStudent_UserId(Long examId, Long studentId);
    Optional<ExamAttempt> findByExamAttemptIdAndStudent_UserId(Long examAttemptId, Long studentId);
}

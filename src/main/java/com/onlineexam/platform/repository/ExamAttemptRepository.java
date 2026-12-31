package com.onlineexam.platform.repository;

import com.onlineexam.platform.entity.ExamAttempt;
import com.onlineexam.platform.entity.ExamAttemptStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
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

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
    SELECT ea
    FROM ExamAttempt ea
    WHERE ea.examAttemptId = :examAttemptId
      AND ea.student.userId = :studentId
""")
    Optional<ExamAttempt> findForUpdate(
            @Param("examAttemptId") Long examAttemptId,
            @Param("studentId") Long studentId
    );

    @Query("""
    SELECT ea.examAttemptId
    FROM ExamAttempt ea
    WHERE ea.student.userId = :studentId
      AND ea.status = :status
      AND ea.deadlineAt <= :now
    ORDER BY ea.examAttemptId ASC
""")
    List<Long> findExpiredAttemptIds(
            @Param("studentId") Long studentId,
            @Param("status") ExamAttemptStatus status,
            @Param("now") LocalDateTime now
    );

    @Query("""
    SELECT ea
    FROM ExamAttempt ea
    JOIN FETCH ea.exam e
    LEFT JOIN FETCH e.subject
    WHERE ea.student.userId = :studentId
      AND ea.status = :status
    ORDER BY ea.submittedAt DESC, ea.examAttemptId DESC
""")
    List<ExamAttempt> findSubmittedAttemptsByStudent(
            @Param("studentId") Long studentId,
            @Param("status") ExamAttemptStatus status
    );

    @Query("""
    SELECT ea
    FROM ExamAttempt ea
    JOIN FETCH ea.student
    WHERE ea.exam.examId = :examId
""")
    List<ExamAttempt> findByExamIdWithStudent(@Param("examId") Long examId);

    @Query("""
    SELECT ea
    FROM ExamAttempt ea
    JOIN FETCH ea.student
    WHERE ea.exam.examId = :examId
      AND ea.status = :status
      AND ea.deadlineAt <= :now
    ORDER BY ea.examAttemptId ASC
""")
    List<ExamAttempt> findExpiredByExamId(
            @Param("examId") Long examId,
            @Param("status") ExamAttemptStatus status,
            @Param("now") LocalDateTime now
    );
}

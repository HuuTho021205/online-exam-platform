package com.onlineexam.platform.repository;

import com.onlineexam.platform.entity.Exam;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface ExamRepository extends JpaRepository<Exam, Long> {
    long countBySubject_SubjectId(Long subjectId);
    @Query(
            value = """
            SELECT e
            FROM Exam e
            JOIN FETCH e.subject
            WHERE e.lecturer.userId = :lecturerId
            ORDER BY e.startTime DESC, e.examId DESC
            """,
            countQuery = """
            SELECT COUNT(e)
            FROM Exam e
            WHERE e.lecturer.userId = :lecturerId
            """
    )
    Page<Exam> findByLecturerId(@Param("lecturerId") Long lecturerId, Pageable pageable);
    @Query("""
    SELECT e.examId, c.className
    FROM Exam e
    JOIN e.classes c
    WHERE e.examId IN :examIds
    ORDER BY c.className ASC
    """)
    List<Object[]> findClassNamesByExamIds(@Param("examIds") List<Long> examIds);
    @Query("""
    SELECT DISTINCT e
    FROM Exam e
    JOIN FETCH e.subject
    LEFT JOIN FETCH e.classes
    WHERE e.examId = :examId
        and e.lecturer.userId = :lecturerId
    """)
    Optional<Exam> findDetailById(@Param("examId") Long examId, @Param("lecturerId") Long lecturerId);
    @Query("""
    SELECT e
    FROM Exam e
    JOIN FETCH e.subject
    JOIN e.classes c
    WHERE c.classroomId = :classroomId
    ORDER BY e.startTime DESC, e.examId DESC
    """)
    List<Exam> findByClassroomId(@Param("classroomId") Long classroomId);
    @Query("""
    SELECT COUNT(e) > 0
    FROM Exam e
    JOIN e.classes c
    WHERE e.examId = :examId
      AND c.classroomId = :classroomId
      AND e.startTime <= :now
      AND :now < e.endTime
    """)
    boolean canStudentEnterExam(
            @Param("examId") Long examId,
            @Param("classroomId") Long classroomId,
            @Param("now") LocalDateTime now);
    boolean existsByExamIdAndLecturer_UserId(Long examId, Long lecturerId);
    boolean existsByExamIdAndClasses_ClassroomId(Long examId, Long classroomId);
    Optional<Exam> findByExamIdAndLecturer_UserId(Long examId, Long lecturerUserId);
}

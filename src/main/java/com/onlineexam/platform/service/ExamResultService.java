package com.onlineexam.platform.service;

import com.onlineexam.platform.dto.ExamResultRowResponse;
import com.onlineexam.platform.dto.ExamResultsResponse;
import com.onlineexam.platform.dto.ExamTimeStatus;
import com.onlineexam.platform.entity.Classroom;
import com.onlineexam.platform.entity.Exam;
import com.onlineexam.platform.entity.ExamAttempt;
import com.onlineexam.platform.entity.ExamAttemptStatus;
import com.onlineexam.platform.entity.User;
import com.onlineexam.platform.entity.UserRole;
import com.onlineexam.platform.exception.ResourceNotFoundException;
import com.onlineexam.platform.repository.ExamAttemptRepository;
import com.onlineexam.platform.repository.ExamRepository;
import com.onlineexam.platform.repository.UserRepository;
import com.onlineexam.platform.service.implement.ExamAttemptFinalizer;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ExamResultService {

    private static final BigDecimal FIVE = new BigDecimal("5.0");
    private static final BigDecimal SIX_POINT_FIVE = new BigDecimal("6.5");
    private static final BigDecimal EIGHT = new BigDecimal("8.0");

    private static final String BUCKET_BELOW_FIVE = "< 5.0";
    private static final String BUCKET_FIVE_TO_SIX_FIVE = "5.0 – < 6.5";
    private static final String BUCKET_SIX_FIVE_TO_EIGHT = "6.5 – < 8.0";
    private static final String BUCKET_EIGHT_TO_TEN = "8.0 – 10.0";

    private final ExamRepository examRepository;
    private final UserRepository userRepository;
    private final ExamAttemptRepository examAttemptRepository;
    private final ExamAttemptFinalizer examAttemptFinalizer;
    private final Clock clock;

    @Transactional
    public ExamResultsResponse getExamResults(Long examId, Long lecturerId) {
        Exam exam = examRepository.findDetailById(examId, lecturerId)
                .orElseThrow(() -> new ResourceNotFoundException("Exam", "examId", examId));

        LocalDateTime now = LocalDateTime.now(clock);

        List<ExamAttempt> expiredAttempts = examAttemptRepository.findExpiredByExamId(
                examId, ExamAttemptStatus.IN_PROGRESS, now);
        for (ExamAttempt attempt : expiredAttempts) {
            examAttemptFinalizer.finalizeAttempt(
                    attempt.getExamAttemptId(),
                    attempt.getStudent().getUserId());
        }

        ExamResultsResponse response = new ExamResultsResponse();
        response.setExamId(exam.getExamId());
        response.setExamName(exam.getExamName());
        response.setSubjectName(exam.getSubject().getSubjectName());
        response.setStartTime(exam.getStartTime());
        response.setEndTime(exam.getEndTime());
        response.setStatus(ExamTimeStatus.resolve(exam.getStartTime(), exam.getEndTime(), now));
        response.setClassroomNames(exam.getClasses().stream()
                .map(Classroom::getClassName)
                .toList());

        List<Long> classroomIds = exam.getClasses().stream()
                .map(Classroom::getClassroomId)
                .toList();

        List<ExamResultRowResponse> rows = classroomIds.isEmpty()
                ? List.of()
                : buildRows(classroomIds, examId);

        response.setStudents(rows);
        fillStatistics(response, rows);
        return response;
    }

    private List<ExamResultRowResponse> buildRows(List<Long> classroomIds, Long examId) {
        List<User> students = userRepository.findStudentsByClassroomIds(
                classroomIds, UserRole.STUDENT);
        Map<Long, ExamAttempt> attemptByStudentId = mapAttemptsByStudent(
                examAttemptRepository.findByExamIdWithStudent(examId));

        return students.stream()
                .map(student -> {
                    ExamAttempt attempt = attemptByStudentId.get(student.getUserId());
                    return new ExamResultRowResponse(
                            student.getUserId(),
                            student.getFullName(),
                            student.getClassroom() != null
                                    ? student.getClassroom().getClassName()
                                    : null,
                            attempt != null ? attempt.getStatus() : null,
                            attempt != null ? attempt.getScore() : null,
                            attempt != null ? attempt.getSubmittedAt() : null);
                })
                .toList();
    }

    private Map<Long, ExamAttempt> mapAttemptsByStudent(List<ExamAttempt> attempts) {
        Map<Long, ExamAttempt> result = new HashMap<>();
        for (ExamAttempt attempt : attempts) {
            if (attempt.getStudent() == null || attempt.getStudent().getUserId() == null) {
                continue;
            }
            result.merge(attempt.getStudent().getUserId(), attempt, this::preferAttempt);
        }
        return result;
    }

    private ExamAttempt preferAttempt(ExamAttempt current, ExamAttempt candidate) {
        boolean currentSubmitted = current.getStatus() == ExamAttemptStatus.SUBMITTED;
        boolean candidateSubmitted = candidate.getStatus() == ExamAttemptStatus.SUBMITTED;
        if (currentSubmitted != candidateSubmitted) {
            return candidateSubmitted ? candidate : current;
        }

        LocalDateTime currentSubmittedAt = current.getSubmittedAt();
        LocalDateTime candidateSubmittedAt = candidate.getSubmittedAt();
        if (currentSubmittedAt != null && candidateSubmittedAt != null) {
            int submittedAtComparison = candidateSubmittedAt.compareTo(currentSubmittedAt);
            if (submittedAtComparison != 0) {
                return submittedAtComparison > 0 ? candidate : current;
            }
        } else if (currentSubmittedAt != null) {
            return current;
        } else if (candidateSubmittedAt != null) {
            return candidate;
        }

        long currentId = current.getExamAttemptId() == null ? Long.MIN_VALUE : current.getExamAttemptId();
        long candidateId = candidate.getExamAttemptId() == null ? Long.MIN_VALUE : candidate.getExamAttemptId();
        return candidateId >= currentId ? candidate : current;
    }

    private void fillStatistics(ExamResultsResponse response, List<ExamResultRowResponse> rows) {
        response.setTotalStudents(rows.size());

        List<ExamResultRowResponse> submittedRows = rows.stream()
                .filter(row -> row.getAttemptStatus() == ExamAttemptStatus.SUBMITTED)
                .toList();
        response.setSubmittedCount(submittedRows.size());

        Map<String, Long> distribution = new LinkedHashMap<>();
        distribution.put(BUCKET_BELOW_FIVE, 0L);
        distribution.put(BUCKET_FIVE_TO_SIX_FIVE, 0L);
        distribution.put(BUCKET_SIX_FIVE_TO_EIGHT, 0L);
        distribution.put(BUCKET_EIGHT_TO_TEN, 0L);

        List<ExamResultRowResponse> scoredRows = submittedRows.stream()
                .filter(row -> row.getScore() != null)
                .toList();

        if (scoredRows.isEmpty()) {
            response.setAverageScore(null);
            response.setHighestScore(null);
            response.setLowestScore(null);
            response.setScoreDistribution(distribution);
            return;
        }

        BigDecimal sum = BigDecimal.ZERO;
        BigDecimal highest = null;
        BigDecimal lowest = null;

        for (ExamResultRowResponse row : scoredRows) {
            BigDecimal score = row.getScore();
            sum = sum.add(score);

            if (highest == null || score.compareTo(highest) > 0) {
                highest = score;
            }
            if (lowest == null || score.compareTo(lowest) < 0) {
                lowest = score;
            }

            distribution.merge(resolveBucket(score), 1L, Long::sum);
        }

        response.setAverageScore(
                sum.divide(BigDecimal.valueOf(scoredRows.size()), 2, RoundingMode.HALF_UP));
        response.setHighestScore(highest.setScale(2, RoundingMode.HALF_UP));
        response.setLowestScore(lowest.setScale(2, RoundingMode.HALF_UP));
        response.setScoreDistribution(distribution);
    }

    private String resolveBucket(BigDecimal score) {
        if (score.compareTo(FIVE) < 0) {
            return BUCKET_BELOW_FIVE;
        }
        if (score.compareTo(SIX_POINT_FIVE) < 0) {
            return BUCKET_FIVE_TO_SIX_FIVE;
        }
        if (score.compareTo(EIGHT) < 0) {
            return BUCKET_SIX_FIVE_TO_EIGHT;
        }
        return BUCKET_EIGHT_TO_TEN;
    }
}

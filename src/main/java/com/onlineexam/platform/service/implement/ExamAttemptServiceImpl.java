package com.onlineexam.platform.service.implement;

import com.onlineexam.platform.dto.*;
import com.onlineexam.platform.entity.*;
import com.onlineexam.platform.exception.ApiException;
import com.onlineexam.platform.exception.BusinessRuleException;
import com.onlineexam.platform.exception.ResourceNotFoundException;
import com.onlineexam.platform.repository.*;
import com.onlineexam.platform.service.ExamAttemptService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ExamAttemptServiceImpl implements ExamAttemptService {
    private final UserRepository userRepository;
    private final ExamRepository examRepository;
    private final ExamAttemptRepository examAttemptRepository;
    private final ExamQuestionRepository examQuestionRepository;
    private final ChoiceRepository choiceRepository;
    private final AttemptAnswerRepository attemptAnswerRepository;
    private final AttemptAnswerWriter attemptAnswerWriter;
    private final ExamAttemptCreator examAttemptCreator;
    private final ExamAttemptFinalizer examAttemptFinalizer;
    private final Clock clock;

    @Override
    public Long startOrResumeAttempt(Long examId, Long studentId) {
        Exam exam = examRepository.findById(examId)
                .orElseThrow(() -> new ResourceNotFoundException("Exam", "examId", examId));
        User student = userRepository.findWithClassroomByUserId(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Student", "studentId", studentId));
        Classroom classroom = student.getClassroom();
        if (classroom == null) {
            throw new BusinessRuleException("Student have not class", "Sinh viên chưa có lớp");
        }
        if (!examRepository.existsByExamIdAndClasses_ClassroomId(exam.getExamId(), classroom.getClassroomId())) {
            throw new BusinessRuleException("Exam not for this class", "Kì thi không dành cho sinh viên thuộc lớp " + classroom.getClassName());
        }
        Optional<ExamAttempt> existingAttempt = examAttemptRepository.findByExam_ExamIdAndStudent_UserId(examId, studentId);
        if (existingAttempt.isPresent()) {
            return resolveExistingAttempt(existingAttempt.get());
        }
        LocalDateTime now = LocalDateTime.now(clock);
        if (now.isBefore(exam.getStartTime())) {
            throw new BusinessRuleException("Exam not start yet", "Kì thi chưa bắt đầu");
        } else if (!now.isBefore(exam.getEndTime())) {
            throw new BusinessRuleException("Exam already ended", "Kì thi đã kết thúc");
        }
        LocalDateTime endByDuration = now.plusMinutes(exam.getDurationMinutes());
        LocalDateTime deadlineAt = endByDuration.isBefore(exam.getEndTime()) ? endByDuration : exam.getEndTime();
        if (Duration.between(now, deadlineAt).toSeconds() < 60) {
            throw new BusinessRuleException("Time is under 1 minute, cannot enter exam", "Thời gian còn lại dưới 1 phút, không thể vào thi");
        }
        try {
            return examAttemptCreator.create(examId, studentId, now, deadlineAt);
        } catch (DataIntegrityViolationException ex) {
            return examAttemptRepository.findByExam_ExamIdAndStudent_UserId(examId, studentId)
                    .map(this::resolveExistingAttempt)
                    .orElseThrow(() -> ex);
        }
    }

    private Long resolveExistingAttempt(ExamAttempt examAttempt) {
        if (examAttempt.getStatus() == ExamAttemptStatus.IN_PROGRESS) {
            return examAttempt.getExamAttemptId();
        }
        throw new BusinessRuleException("You have already submitted for this exam", "Bạn đã nộp bài cho kì thi này");
    }

    @Transactional
    @Override
    public ExamAttemptResponse getExamAttempt(Long examAttemptId, Long studentId) {
        ExamAttempt examAttempt = examAttemptRepository.findByExamAttemptIdAndStudent_UserId(examAttemptId, studentId)
                .orElseThrow(() -> new ResourceNotFoundException("ExamAttempt", "ExamAttemptId", examAttemptId));
        ExamAttemptStatus status = autoSubmitIfExpired(examAttempt, studentId, LocalDateTime.now(clock));
        List<ExamQuestion> examQuestions = examQuestionRepository.findByExam_ExamIdOrderByQuestionOrderAsc(examAttempt.getExam().getExamId());
        List<Long> questionIds = examQuestions.stream()
                .map(eq -> eq.getQuestion().getQuestionId())
                .toList();
        Map<Long, List<Choice>> choicesMap = choiceRepository.findByQuestion_QuestionIdInOrderByChoiceIdAsc(questionIds)
                .stream()
                .collect(Collectors.groupingBy(choice -> choice.getQuestion().getQuestionId()));
        Map<Long, Long> attemptChoices = attemptAnswerRepository.findByExamAttempt_ExamAttemptId(examAttemptId)
                .stream()
                .filter(aa -> aa.getChoice() != null)
                .collect(Collectors.toMap(
                        aa -> aa.getQuestion().getQuestionId(),
                        aa -> aa.getChoice().getChoiceId()
                ));

        List<AttemptQuestionResponse> questionResponses =
                buildShuffledQuestions(examAttemptId, examQuestions, choicesMap, attemptChoices);

        return buildExamAttemptResponse(examAttempt, questionResponses, status);
    }

    @Override
    public AttemptRemainingTimeResponse getRemainingTime(Long examAttemptId, Long studentId) {
        ExamAttempt examAttempt = examAttemptRepository.findByExamAttemptIdAndStudent_UserId(examAttemptId, studentId)
                .orElseThrow(() -> new ResourceNotFoundException("ExamAttempt", "ExamAttemptId", examAttemptId));
        ExamAttemptStatus status = autoSubmitIfExpired(examAttempt, studentId, LocalDateTime.now(clock));
        return new AttemptRemainingTimeResponse(
                calculateRemainingSeconds(examAttempt, status),
                status);
    }

    @Override
    public AttemptAnswerResponse saveAnswer(Long examAttemptId, Long studentId, AttemptAnswerRequest request) {
        if (request == null || request.getQuestionId() == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", "Thiếu mã câu hỏi");
        }
        Long questionId = request.getQuestionId();
        ExamAttempt examAttempt = examAttemptRepository.findByExamAttemptIdAndStudent_UserId(examAttemptId, studentId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND, "ATTEMPT_NOT_FOUND", "Không tìm thấy lượt làm bài"));

        if (examAttempt.getStatus() != ExamAttemptStatus.IN_PROGRESS) {
            throw new ApiException(
                    HttpStatus.CONFLICT, "ATTEMPT_NOT_IN_PROGRESS", "Lượt làm bài không còn ở trạng thái đang làm");
        }
        LocalDateTime now = LocalDateTime.now(clock);
        if (examAttempt.getDeadlineAt() == null || !now.isBefore(examAttempt.getDeadlineAt())) {
            throw new ApiException(HttpStatus.CONFLICT, "ATTEMPT_EXPIRED", "Thời gian làm bài đã kết thúc");
        }
        Long examId = examAttempt.getExam().getExamId();
        if (!examQuestionRepository.existsByExam_ExamIdAndQuestion_QuestionId(examId, questionId)) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST, "QUESTION_NOT_IN_EXAM", "Câu hỏi không thuộc đề thi của lượt làm bài");
        }

        Long choiceId = request.getChoiceId();
        if (choiceId == null) {
            attemptAnswerWriter.delete(examAttemptId, questionId);
            return new AttemptAnswerResponse(questionId, null);
        }
        if (!choiceRepository.existsByChoiceIdAndQuestion_QuestionId(choiceId, questionId)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "CHOICE_NOT_IN_QUESTION", "Đáp án không thuộc câu hỏi");
        }
        try {
            attemptAnswerWriter.upsert(examAttemptId, questionId, choiceId);
        } catch (DataIntegrityViolationException ex) {
            attemptAnswerWriter.upsert(examAttemptId, questionId, choiceId);
        }
        return new AttemptAnswerResponse(questionId, choiceId);
    }

    @Override
    public AttemptSubmitResponse submitAttempt(Long attemptId, Long studentId) {
        return examAttemptFinalizer.finalizeAttempt(attemptId, studentId);
    }

    @Override
    @Transactional(readOnly = true)
    public AttemptSubmitResponse getSubmittedAttempt(Long attemptId, Long studentId) {
        ExamAttempt examAttempt = examAttemptRepository.findByExamAttemptIdAndStudent_UserId(attemptId, studentId)
                .orElseThrow(() -> new ResourceNotFoundException("ExamAttempt", "examAttemptId", attemptId));
        if (examAttempt.getStatus() != ExamAttemptStatus.SUBMITTED) {
            throw new BusinessRuleException("Attempt is not submitted yet", "Lượt làm bài chưa được nộp");
        }
        return new AttemptSubmitResponse(
                examAttempt.getExamAttemptId(),
                examAttempt.getScore(),
                examAttempt.getSubmittedAt()
        );
    }

    @Override
    @Transactional
    public List<StudentResultHistoryItemResponse> getResultHistory(Long studentId) {
        LocalDateTime now = LocalDateTime.now(clock);
        List<Long> expiredAttemptIds = examAttemptRepository.findExpiredAttemptIds(
                studentId, ExamAttemptStatus.IN_PROGRESS, now);
        for (Long attemptId : expiredAttemptIds) {
            examAttemptFinalizer.finalizeAttempt(attemptId, studentId);
        }
        return examAttemptRepository.findSubmittedAttemptsByStudent(studentId, ExamAttemptStatus.SUBMITTED)
                .stream()
                .map(attempt -> toResultHistoryItem(attempt, now))
                .toList();
    }

    private StudentResultHistoryItemResponse toResultHistoryItem(ExamAttempt attempt, LocalDateTime now) {
        Exam exam = attempt.getExam();
        LocalDateTime examEndTime = exam != null ? exam.getEndTime() : null;
        boolean resultAvailable = examEndTime != null && !now.isBefore(examEndTime);
        return new StudentResultHistoryItemResponse(
                attempt.getExamAttemptId(),
                exam != null ? exam.getExamId() : null,
                exam != null ? exam.getExamName() : null,
                exam != null && exam.getSubject() != null ? exam.getSubject().getSubjectName() : null,
                attempt.getScore(),
                attempt.getSubmittedAt(),
                examEndTime,
                resultAvailable
        );
    }

    @Override
    @Transactional
    public AttemptResultResponse getAttemptResult(Long attemptId, Long studentId) {
        ExamAttempt examAttempt = examAttemptRepository.findByExamAttemptIdAndStudent_UserId(attemptId, studentId)
                .orElseThrow(() -> new ResourceNotFoundException("ExamAttempt", "examAttemptId", attemptId));
        LocalDateTime now = LocalDateTime.now(clock);
        ExamAttemptStatus status = autoSubmitIfExpired(examAttempt, studentId, now);
        if (status != ExamAttemptStatus.SUBMITTED) {
            throw new BusinessRuleException("Attempt is not submitted yet", "Lượt làm bài chưa được nộp");
        }
        LocalDateTime examEndTime = examAttempt.getExam().getEndTime();
        if (examEndTime != null && now.isBefore(examEndTime)) {
            throw new BusinessRuleException(
                    "Attempt result is not available before exam ends",
                    "Kết quả chỉ được xem sau khi kỳ thi kết thúc");
        }

        List<ExamQuestion> examQuestions = examQuestionRepository
                .findByExam_ExamIdOrderByQuestionOrderAsc(examAttempt.getExam().getExamId());
        List<Long> questionIds = examQuestions.stream()
                .map(eq -> eq.getQuestion().getQuestionId())
                .toList();
        List<Choice> allChoices = questionIds.isEmpty()
                ? List.of()
                : choiceRepository.findByQuestion_QuestionIdInOrderByChoiceIdAsc(questionIds);
        Map<Long, List<Choice>> choicesMap = allChoices.stream()
                .collect(Collectors.groupingBy(choice -> choice.getQuestion().getQuestionId()));
        Set<Long> correctChoiceIds = allChoices.stream()
                .filter(Choice::isCorrect)
                .map(Choice::getChoiceId)
                .collect(Collectors.toSet());
        Map<Long, Long> attemptChoices = attemptAnswerRepository.findByExamAttempt_ExamAttemptId(attemptId)
                .stream()
                .filter(aa -> aa.getChoice() != null)
                .collect(Collectors.toMap(
                        aa -> aa.getQuestion().getQuestionId(),
                        aa -> aa.getChoice().getChoiceId()
                ));

        List<AttemptQuestionResponse> questionResponses =
                buildShuffledQuestions(attemptId, examQuestions, choicesMap, attemptChoices);

        return new AttemptResultResponse(
                examAttempt.getExamAttemptId(),
                examAttempt.getExam().getExamId(),
                examAttempt.getExam().getExamName(),
                examAttempt.getScore(),
                examAttempt.getStartedAt(),
                examAttempt.getSubmittedAt(),
                questionResponses,
                correctChoiceIds);
    }

    private List<AttemptQuestionResponse> buildShuffledQuestions(
            Long examAttemptId,
            List<ExamQuestion> examQuestions,
            Map<Long, List<Choice>> choicesMap,
            Map<Long, Long> attemptChoices
    ) {
        List<ExamQuestion> shuffledQuestions = new ArrayList<>(examQuestions);
        Random random = new Random(examAttemptId);
        Collections.shuffle(shuffledQuestions, random);
        List<AttemptQuestionResponse> questionResponses = new ArrayList<>(shuffledQuestions.size());
        for (int i = 0; i < shuffledQuestions.size(); i++) {
            Question question = shuffledQuestions.get(i).getQuestion();
            Long questionId = question.getQuestionId();
            List<Choice> questionChoices = new ArrayList<>(choicesMap.getOrDefault(questionId, List.of()));
            Collections.shuffle(questionChoices, random);
            List<AttemptChoiceResponse> choiceResponses = questionChoices.stream()
                    .map(c -> new AttemptChoiceResponse(c.getChoiceId(), c.getContent()))
                    .toList();

            AttemptQuestionResponse attemptQuestionResponse = new AttemptQuestionResponse();
            attemptQuestionResponse.setQuestionId(questionId);
            attemptQuestionResponse.setDisplayOrder(i + 1);
            attemptQuestionResponse.setContent(question.getContent());
            attemptQuestionResponse.setSelectedChoiceId(attemptChoices.get(questionId));
            attemptQuestionResponse.setChoices(choiceResponses);

            questionResponses.add(attemptQuestionResponse);
        }
        return questionResponses;
    }

    private ExamAttemptStatus autoSubmitIfExpired(ExamAttempt examAttempt, Long studentId, LocalDateTime now) {
        if (examAttempt.getStatus() != ExamAttemptStatus.IN_PROGRESS) {
            return examAttempt.getStatus();
        }
        LocalDateTime deadlineAt = examAttempt.getDeadlineAt();
        if (deadlineAt == null || now.isBefore(deadlineAt)) {
            return examAttempt.getStatus();
        }
        examAttemptFinalizer.finalizeAttempt(examAttempt.getExamAttemptId(), studentId);
        return ExamAttemptStatus.SUBMITTED;
    }

    private long calculateRemainingSeconds(ExamAttempt examAttempt, ExamAttemptStatus status) {
        if (status == ExamAttemptStatus.SUBMITTED) {
            return 0L;
        }
        LocalDateTime deadlineAt = examAttempt.getDeadlineAt();
        if (deadlineAt == null) {
            return 0L;
        }
        long remainingSeconds = Duration.between(LocalDateTime.now(clock), deadlineAt).toSeconds();
        return Math.max(0L, remainingSeconds);
    }

    private ExamAttemptResponse buildExamAttemptResponse(
            ExamAttempt examAttempt,
            List<AttemptQuestionResponse> questionResponses,
            ExamAttemptStatus status
    ) {
        ExamAttemptResponse response = new ExamAttemptResponse();
        response.setExamAttemptId(examAttempt.getExamAttemptId());
        response.setExamId(examAttempt.getExam().getExamId());
        response.setExamName(examAttempt.getExam().getExamName());
        response.setStartedAt(examAttempt.getStartedAt());
        response.setDeadlineAt(examAttempt.getDeadlineAt());
        response.setRemainingSeconds(calculateRemainingSeconds(examAttempt, status));
        response.setExamAttemptStatus(status);
        response.setAttemptQuestionResponse(questionResponses);
        return response;
    }
}
package com.onlineexam.platform.service.implement;

import com.onlineexam.platform.dto.*;
import com.onlineexam.platform.entity.*;
import com.onlineexam.platform.exception.BusinessRuleException;
import com.onlineexam.platform.exception.ResourceNotFoundException;
import com.onlineexam.platform.repository.*;
import com.onlineexam.platform.service.ExamService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ExamServiceImpl implements ExamService {

    private static final int MAX_EXAM_NAME_LENGTH = 150;

    private final UserRepository userRepository;
    private final ExamRepository examRepository;
    private final ClassroomRepository classroomRepository;
    private final SubjectRepository subjectRepository;
    private final QuestionRepository questionRepository;
    private final ExamQuestionRepository examQuestionRepository;
    private final ExamAttemptFinalizer examAttemptFinalizer;
    private final Clock clock;
    private final ExamAttemptRepository examAttemptRepository;

    private record ValidatedExamInput(
            String examName,
            int requestedCount,
            Subject subject,
            List<Classroom> classrooms
    ) {}

    @Override
    @Transactional(readOnly = true)
    public Page<ExamResponse> getAllExam(Pageable pageable, long lecturerId) {
        Page<Exam> exams = examRepository.findByLecturerId(lecturerId, pageable);
        List<Long> examIds = exams.stream().map(Exam::getExamId).toList();
        if (examIds.isEmpty())
            return Page.empty();
        List<Object[]> classrooms = examRepository.findClassNamesByExamIds(examIds);
        List<Object[]> questions = examQuestionRepository.countQuestionsByExamIds(examIds);
        Set<Long> attemptedExamIds = examAttemptRepository.findAttemptedExamIds(examIds);
        Map<Long, List<String>> classNamesByExamId = new HashMap<>();
        for (Object[] row : classrooms) {
            long examId = ((Number) row[0]).longValue();
            String className = (String) row[1];
            classNamesByExamId
                    .computeIfAbsent(examId, k -> new ArrayList<>())
                    .add(className);
        }

        Map<Long, Integer> questionCountByExamId = new HashMap<>();
        for (Object[] row : questions) {
            long examId = ((Number) row[0]).longValue();
            long count = ((Number) row[1]).longValue();
            questionCountByExamId.put(examId, (int) count);
        }
        LocalDateTime now = LocalDateTime.now(clock);
        return exams.map(exam -> {
            long id = exam.getExamId();
            ExamResponse response = new ExamResponse();
            response.setExamId(id);
            response.setExamName(exam.getExamName());
            response.setSubjectName(exam.getSubject().getSubjectName());
            response.setStartTime(exam.getStartTime());
            response.setEndTime(exam.getEndTime());
            response.setDurationMinutes(exam.getDurationMinutes());
            response.setClassroomNames(classNamesByExamId.getOrDefault(id, List.of()));
            response.setQuestionCount(questionCountByExamId.getOrDefault(id, 0));
            response.setStatus(ExamTimeStatus.resolve(exam.getStartTime(), exam.getEndTime(), now));
            response.setHasAttempts(attemptedExamIds.contains(id));
            return response;
        });
    }

    @Override
    @Transactional
    public StudentExamListResponse getExamsForStudent(Long studentId) {
        User student = userRepository.findWithClassroomByUserId(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "userId", studentId));
        Classroom classroom = student.getClassroom();
        if (classroom == null) {
            return new StudentExamListResponse(null, List.of(), 0, 0, 0, 0, 0);
        }

        List<Exam> exams = examRepository.findByClassroomId(classroom.getClassroomId());
        if (exams.isEmpty()) {
            return new StudentExamListResponse(classroom.getClassName(), List.of(), 0, 0, 0, 0, 0);
        }

        LocalDateTime now = LocalDateTime.now(clock);
        List<Long> expiredAttemptIds = examAttemptRepository.findExpiredAttemptIds(
                studentId, ExamAttemptStatus.IN_PROGRESS, now);
        for (Long attemptId : expiredAttemptIds) {
            examAttemptFinalizer.finalizeAttempt(attemptId, studentId);
        }

        List<Long> examIds = exams.stream().map(Exam::getExamId).toList();
        Map<Long, ExamAttemptStatus> attemptStatusesByExamId = new HashMap<>();
        for (Object[] row : examAttemptRepository.findAttemptStatusesByStudent(studentId, examIds)) {
            long examId = ((Number) row[0]).longValue();
            attemptStatusesByExamId.put(examId, (ExamAttemptStatus) row[1]);
        }

        List<StudentExamResponse> responses = exams.stream()
                .map(exam -> new StudentExamResponse(
                        exam.getExamId(),
                        exam.getExamName(),
                        exam.getSubject().getSubjectName(),
                        exam.getStartTime(),
                        exam.getEndTime(),
                        exam.getDurationMinutes(),
                        ExamTimeStatus.resolve(exam.getStartTime(), exam.getEndTime(), now),
                        attemptStatusesByExamId.get(exam.getExamId())))
                .toList();

        int ongoingCount = (int) responses.stream()
                .filter(response -> response.getStatus() == ExamTimeStatus.ON_GOING)
                .count();
        int upcomingCount = (int) responses.stream()
                .filter(response -> response.getStatus() == ExamTimeStatus.UP_COMING)
                .count();
        int endedCount = (int) responses.stream()
                .filter(response -> response.getStatus() == ExamTimeStatus.ENDED)
                .count();
        int submittedCount = (int) responses.stream()
                .filter(response -> response.getAttemptStatus() == ExamAttemptStatus.SUBMITTED)
                .count();
        int enterableCount = (int) responses.stream()
                .filter(StudentExamResponse::canEnter)
                .count();

        return new StudentExamListResponse(
                classroom.getClassName(),
                responses,
                ongoingCount,
                upcomingCount,
                endedCount,
                submittedCount,
                enterableCount);
    }

    @Override
    @Transactional(readOnly = true)
    public ExamDetailResponse getExamDetailById(Long examId, Long lecturerId) {
        Exam exam = examRepository.findDetailById(examId, lecturerId)
                .orElseThrow(() -> new ResourceNotFoundException("Exam", "examId", examId));
        List<ExamQuestion> examQuestions = examQuestionRepository.findByExamIdWithQuestion(exam.getExamId());
        List<ExamQuestionResponse> questionResponses = examQuestions.stream()
                .map(q -> new ExamQuestionResponse(
                        q.getQuestionOrder(),
                        q.getQuestion().getQuestionId(),
                        q.getQuestion().getContent()
                )).toList();
        List<String> classroomNames = exam.getClasses().stream().map(Classroom::getClassName).toList();
        LocalDateTime now = LocalDateTime.now(clock);
        ExamDetailResponse examDetailResponse = new ExamDetailResponse();
        examDetailResponse.setExamId(exam.getExamId());
        examDetailResponse.setExamName(exam.getExamName());
        examDetailResponse.setClassroomNames(classroomNames);
        examDetailResponse.setSubjectName(exam.getSubject().getSubjectName());
        examDetailResponse.setDurationMinutes(exam.getDurationMinutes());
        examDetailResponse.setStartTime(exam.getStartTime());
        examDetailResponse.setEndTime(exam.getEndTime());
        examDetailResponse.setQuestionCount(questionResponses.size());
        examDetailResponse.setStatus(ExamTimeStatus.resolve(exam.getStartTime(), exam.getEndTime(), now));
        examDetailResponse.setHasAttempts(examAttemptRepository.existsByExam_ExamId(exam.getExamId()));
        examDetailResponse.setQuestionOrders(questionResponses);
        return examDetailResponse;
    }

    @Override
    @Transactional
    public Long createExam(ExamRequest examRequest, Long lecturerId) {
        ValidatedExamInput input = validateAndPrepareExamInput(examRequest);
        User lecturer = userRepository.findById(lecturerId)
                .orElseThrow(() -> new ResourceNotFoundException("Lecturer", "lecturerId", lecturerId));
        Exam exam = new Exam();
        exam.setExamName(input.examName);
        exam.setLecturer(lecturer);
        exam.setSubject(input.subject);
        exam.setClasses(input.classrooms);
        exam.setStartTime(examRequest.getStartTime());
        exam.setEndTime(examRequest.getEndTime());
        exam.setDurationMinutes(examRequest.getDurationMinutes());
        Exam savedExam = examRepository.save(exam);
        generateAndSaveExamQuestions(savedExam, input.subject().getSubjectId(), input.requestedCount());
        return savedExam.getExamId();
    }

    private ValidatedExamInput validateAndPrepareExamInput(ExamRequest examRequest) {
        String examName = examRequest.getExamName() == null ? "" : examRequest.getExamName().trim();
        if (examName.isEmpty()) {
            throw new BusinessRuleException("Exam name is required", "Tên kỳ thi không được để trống");
        }
        if (examName.length() > MAX_EXAM_NAME_LENGTH) {
            throw new BusinessRuleException("Exam name is too long: " + examName.length(),
                    "Tên kỳ thi không được vượt quá " + MAX_EXAM_NAME_LENGTH + " ký tự");
        }

        Integer requestedCount = examRequest.getQuestionCount();
        if (requestedCount == null || requestedCount < 1) {
            throw new BusinessRuleException("Question count must be at least 1",
                    "Số lượng câu hỏi phải từ 1 trở lên");
        }
        validateExamSchedule(examRequest.getStartTime(), examRequest.getEndTime(), examRequest.getDurationMinutes());
        Subject subject = subjectRepository.findById(examRequest.getSubjectId())
                .orElseThrow(() -> new ResourceNotFoundException("Subject", "subjectId", examRequest.getSubjectId()));
        List<Classroom> classrooms = validateAndGetClassrooms(examRequest.getClassroomIds());

        long availableCount = questionRepository.countBySubject_SubjectId(subject.getSubjectId());
        if (availableCount == 0) {
            throw new BusinessRuleException("Subject has no question: subjectId=" + subject.getSubjectId(),
                    "Môn học chưa có câu hỏi nào");
        }
        if (availableCount < requestedCount) {
            throw new BusinessRuleException(
                    "Not enough questions: available=" + availableCount + ", requested=" + requestedCount,
                    "Môn học chỉ có " + availableCount + " câu hỏi, không đủ để tạo đề " + requestedCount + " câu");
        }
        return new ValidatedExamInput(examName, requestedCount, subject, classrooms);
    }

    private void generateAndSaveExamQuestions(Exam exam, Long subjectId, int requestedCount) {
        List<Question> selected = questionRepository.randomQuestion(requestedCount, subjectId);
        if (selected.size() != requestedCount) {
            throw new BusinessRuleException(
                    "Random question size mismatch: expected=" + requestedCount + ", actual=" + selected.size(),
                    "Không thể tạo đủ số câu hỏi cho đề thi, vui lòng thử lại");
        }
        List<ExamQuestion> examQuestions = new ArrayList<>(selected.size());
        for (int i = 0; i < selected.size(); i++) {
            ExamQuestion examQuestion = new ExamQuestion();
            examQuestion.setExam(exam);
            examQuestion.setQuestion(selected.get(i));
            examQuestion.setQuestionOrder(i + 1);
            examQuestions.add(examQuestion);
        }
        examQuestionRepository.saveAll(examQuestions);
    }

    @Override
    @Transactional
    public void updateExam(Long examId, ExamRequest examRequest, Long lecturerId) {
        Exam exam = examRepository.findByExamIdAndLecturer_UserId(examId, lecturerId)
                .orElseThrow(() -> new ResourceNotFoundException("Exam", "examId", examId));
        if (examAttemptRepository.existsByExam_ExamId(examId)) {
            throw new BusinessRuleException(
                    "Exam already has attempts: examId=" + examId,
                    "Kỳ thi đã có lượt làm bài của sinh viên, không thể chỉnh sửa");
        }
        ValidatedExamInput input = validateAndPrepareExamInput(examRequest);
        long currentQuestionCount = examQuestionRepository.countByExam_ExamId(examId);
        boolean subjectChanged = !input.subject().getSubjectId().equals(exam.getSubject().getSubjectId());
        boolean countChanged = input.requestedCount() != currentQuestionCount;
        boolean needRegenerate = subjectChanged || countChanged;
        exam.setExamName(input.examName());
        exam.setSubject(input.subject());
        exam.setStartTime(examRequest.getStartTime());
        exam.setEndTime(examRequest.getEndTime());
        exam.setDurationMinutes(examRequest.getDurationMinutes());
        if (exam.getClasses() == null) {
            exam.setClasses(new ArrayList<>(input.classrooms()));
        } else {
            exam.getClasses().clear();
            exam.getClasses().addAll(input.classrooms());
        }
        if (needRegenerate) {
            examQuestionRepository.deleteByExam_ExamId(examId);
            examQuestionRepository.flush();
            generateAndSaveExamQuestions(exam, input.subject().getSubjectId(), input.requestedCount());
        }
    }

    @Override
    @Transactional
    public void deleteExam(Long examId, Long lecturerId) {
        Exam exam = examRepository.findByExamIdAndLecturer_UserId(examId, lecturerId)
                .orElseThrow(() -> new ResourceNotFoundException("Exam", "examId", examId));
        if (examAttemptRepository.existsByExam_ExamId(examId)) {
            throw new BusinessRuleException("Exam already has attempts: examId=" + examId,
                    "Kỳ thi đã có lượt làm bài của sinh viên, không thể xóa");
        }
        examRepository.delete(exam);
    }

    @Override
    @Transactional(readOnly = true)
    public ExamRequest getExamById(Long examId, Long lecturerId) {
        Exam exam = examRepository.findDetailById(examId, lecturerId)
                .orElseThrow(() -> new ResourceNotFoundException("Exam", "examId", examId));
        List<Long> classroomIds = exam.getClasses().stream()
                .map(Classroom::getClassroomId).toList();
        ExamRequest examRequest = new ExamRequest();
        examRequest.setExamName(exam.getExamName());
        examRequest.setClassroomIds(classroomIds);
        examRequest.setSubjectId(exam.getSubject().getSubjectId());
        examRequest.setDurationMinutes(exam.getDurationMinutes());
        examRequest.setStartTime(exam.getStartTime());
        examRequest.setEndTime(exam.getEndTime());
        examRequest.setQuestionCount(examQuestionRepository.countByExam_ExamId(examId));
        examRequest.setHasAttempts(examAttemptRepository.existsByExam_ExamId(examId));
        return examRequest;
    }

    private List<Classroom> validateAndGetClassrooms(List<Long> rawClassroomIds) {
        if (rawClassroomIds == null || rawClassroomIds.isEmpty()) {
            throw new BusinessRuleException("Classroom is required", "Vui lòng chọn ít nhất một lớp học");
        }

        Set<Long> uniqueClassroomIds = new LinkedHashSet<>(rawClassroomIds);
        List<Classroom> classrooms = classroomRepository.findAllById(uniqueClassroomIds);

        if (classrooms.size() < uniqueClassroomIds.size()) {
            Set<Long> foundIds = classrooms.stream()
                    .map(Classroom::getClassroomId)
                    .collect(Collectors.toSet());

            Long missingId = uniqueClassroomIds.stream()
                    .filter(id -> !foundIds.contains(id))
                    .findFirst()
                    .orElseThrow();

            throw new ResourceNotFoundException("Classroom", "classroomId", missingId);
        }

        return classrooms;
    }

    private void validateExamSchedule(LocalDateTime startTime, LocalDateTime endTime, Integer durationMinutes) {
        if (startTime == null || endTime == null) {
            throw new BusinessRuleException("Start time and end time are required",
                    "Vui lòng nhập thời gian bắt đầu và thời gian kết thúc");
        }
        if (durationMinutes == null || durationMinutes < 1) {
            throw new BusinessRuleException("Duration must be at least 1 minute",
                    "Thời lượng làm bài phải từ 1 phút trở lên");
        }
        if (!endTime.isAfter(startTime)) {
            throw new BusinessRuleException("End time must be after start time",
                    "Thời gian bắt đầu phải trước thời gian kết thúc");
        }
        if (!startTime.isAfter(LocalDateTime.now(clock))) {
            throw new BusinessRuleException("Start time must be after current time",
                    "Thời gian bắt đầu phải sau thời gian hiện tại");
        }

        long openMinutes = Duration.between(startTime, endTime).toMinutes();
        if (durationMinutes > openMinutes) {
            throw new BusinessRuleException("Duration exceeds open window: duration=" + durationMinutes
                    + ", open=" + openMinutes,
                    "Thời lượng làm bài không được vượt quá khoảng thời gian mở thi (" + openMinutes + " phút)");
        }
    }
}
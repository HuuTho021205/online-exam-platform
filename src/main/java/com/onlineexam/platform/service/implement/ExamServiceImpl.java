package com.onlineexam.platform.service.implement;

import com.onlineexam.platform.dto.ExamRequest;
import com.onlineexam.platform.entity.Classroom;
import com.onlineexam.platform.entity.Exam;
import com.onlineexam.platform.entity.ExamQuestion;
import com.onlineexam.platform.entity.Question;
import com.onlineexam.platform.entity.Subject;
import com.onlineexam.platform.entity.User;
import com.onlineexam.platform.exception.BusinessRuleException;
import com.onlineexam.platform.exception.ResourceNotFoundException;
import com.onlineexam.platform.repository.ClassroomRepository;
import com.onlineexam.platform.repository.ExamQuestionRepository;
import com.onlineexam.platform.repository.ExamRepository;
import com.onlineexam.platform.repository.QuestionRepository;
import com.onlineexam.platform.repository.SubjectRepository;
import com.onlineexam.platform.repository.UserRepository;
import com.onlineexam.platform.service.ExamService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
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
    private final Clock clock;

    @Override
    @Transactional
    public Long createExam(ExamRequest examRequest, Long lecturerId) {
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
        User lecturer = userRepository.findById(lecturerId)
                .orElseThrow(() -> new ResourceNotFoundException("Lecturer", "lecturerId", lecturerId));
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
        Exam exam = new Exam();
        exam.setExamName(examName);
        exam.setLecturer(lecturer);
        exam.setSubject(subject);
        exam.setClasses(classrooms);
        exam.setStartTime(examRequest.getStartTime());
        exam.setEndTime(examRequest.getEndTime());
        exam.setDurationMinutes(examRequest.getDurationMinutes());
        Exam savedExam = examRepository.save(exam);
        List<Question> selected = questionRepository.randomQuestion(requestedCount, subject.getSubjectId());
        if (selected.size() != requestedCount) {
            throw new BusinessRuleException(
                    "Random question size mismatch: expected=" + requestedCount + ", actual=" + selected.size(),
                    "Không thể tạo đủ số câu hỏi cho đề thi, vui lòng thử lại");
        }
        List<ExamQuestion> examQuestions = new ArrayList<>(selected.size());
        for (int i = 0; i < selected.size(); i++) {
            ExamQuestion examQuestion = new ExamQuestion();
            examQuestion.setExam(savedExam);
            examQuestion.setQuestion(selected.get(i));
            examQuestion.setQuestionOrder(i + 1);
            examQuestions.add(examQuestion);
        }
        examQuestionRepository.saveAll(examQuestions);
        return savedExam.getExamId();
    }

    @Override
    public void updateExam(Long examId, ExamRequest examRequest, Long lecturerId) {
        // TODO task 6.3
    }

    @Override
    public void deleteExam(Long examId, Long lecturerId) {
        // TODO task 6.3
    }

    @Override
    public ExamRequest getExamById(Long examId, Long lecturerId) {
        // TODO task 6.3
        return null;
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
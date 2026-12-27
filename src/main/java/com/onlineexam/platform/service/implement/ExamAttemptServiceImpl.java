package com.onlineexam.platform.service.implement;

import com.onlineexam.platform.entity.*;
import com.onlineexam.platform.exception.BusinessRuleException;
import com.onlineexam.platform.exception.ResourceNotFoundException;
import com.onlineexam.platform.repository.ExamAttemptRepository;
import com.onlineexam.platform.repository.ExamRepository;
import com.onlineexam.platform.repository.UserRepository;
import com.onlineexam.platform.service.ExamAttemptService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class ExamAttemptServiceImpl implements ExamAttemptService {
    private final UserRepository userRepository;
    private final ExamRepository examRepository;
    private final ExamAttemptRepository examAttemptRepository;
    private final ExamAttemptCreator examAttemptCreator;
    private final Clock clock;

    @Override
    public Long startOrResumeAttempt(Long examId, Long studentId) {
        Exam exam = examRepository.findById(examId)
                .orElseThrow(()-> new ResourceNotFoundException("Exam", "examId",examId));
        User student = userRepository.findWithClassroomByUserId(studentId)
                .orElseThrow(()-> new ResourceNotFoundException("Student", "studentId",studentId));
        Classroom classroom = student.getClassroom();
        if(classroom == null){
            throw new BusinessRuleException("Student have not class","Sinh viên chưa có lớp");
        }
        if(!examRepository.existsByExamIdAndClasses_ClassroomId(exam.getExamId(), classroom.getClassroomId())){
            throw new BusinessRuleException("Exam not for this class","Kì thi không dành cho sinh viên thuộc lớp " + classroom.getClassName());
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
        if (Duration.between(now, deadlineAt).toSeconds() < 60){
            throw new BusinessRuleException("Time is under 1 minute, cannot enter exam","Thời gian còn lại dưới 1 phút, không thể vào thi");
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
}

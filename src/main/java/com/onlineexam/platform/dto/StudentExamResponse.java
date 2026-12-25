package com.onlineexam.platform.dto;

import com.onlineexam.platform.entity.ExamAttemptStatus;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class StudentExamResponse {
    private Long examId;
    private String examName;
    private String subjectName;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private Integer durationMinutes;
    private ExamTimeStatus status;
    private ExamAttemptStatus attemptStatus;

    public boolean canEnter() {
        return status == ExamTimeStatus.ON_GOING && attemptStatus != ExamAttemptStatus.SUBMITTED;
    }
}
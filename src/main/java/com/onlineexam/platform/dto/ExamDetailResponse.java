package com.onlineexam.platform.dto;

import com.onlineexam.platform.entity.ExamTimeStatus;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ExamDetailResponse {
    private Long examId;
    private String examName;
    private String subjectName;
    private Integer questionCount;
    private Integer durationMinutes;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private List<String> classroomNames;
    private ExamTimeStatus status;
    private boolean hasAttempts;
    private List<ExamQuestionResponse> questionOrders;
}

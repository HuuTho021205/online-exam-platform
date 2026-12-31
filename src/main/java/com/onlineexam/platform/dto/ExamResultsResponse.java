package com.onlineexam.platform.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ExamResultsResponse {
    // Thông tin kỳ thi
    private Long examId;
    private String examName;
    private String subjectName;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private ExamTimeStatus status;
    private List<String> classroomNames;

    // Bảng sinh viên
    private List<ExamResultRowResponse> students;
}
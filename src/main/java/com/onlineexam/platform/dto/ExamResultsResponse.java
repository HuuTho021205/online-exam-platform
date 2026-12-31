package com.onlineexam.platform.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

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

    // Thống kê
    private int totalStudents;
    private int submittedCount;
    private BigDecimal averageScore;
    private BigDecimal highestScore;
    private BigDecimal lowestScore;
    private Map<String, Long> scoreDistribution;
}
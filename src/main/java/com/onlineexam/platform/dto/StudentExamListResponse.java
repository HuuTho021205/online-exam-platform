package com.onlineexam.platform.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class StudentExamListResponse {
    private String classroomName;
    private List<StudentExamResponse> exams;
    private int ongoingCount;
    private int upcomingCount;
    private int endedCount;
    private int submittedCount;
    private int enterableCount;
}
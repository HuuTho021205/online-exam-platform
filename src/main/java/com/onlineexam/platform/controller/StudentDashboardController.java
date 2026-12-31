package com.onlineexam.platform.controller;

import com.onlineexam.platform.dto.ExamTimeStatus;
import com.onlineexam.platform.dto.StudentExamListResponse;
import com.onlineexam.platform.dto.StudentExamResponse;
import com.onlineexam.platform.dto.StudentResultHistoryItemResponse;
import com.onlineexam.platform.security.CustomUserDetails;
import com.onlineexam.platform.service.ExamAttemptService;
import com.onlineexam.platform.service.ExamService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import java.util.Comparator;
import java.util.List;

@Controller
@RequestMapping("/student")
@RequiredArgsConstructor
public class StudentDashboardController {

    private static final int MAX_UPCOMING_EXAMS = 3;

    private final ExamService examService;
    private final ExamAttemptService examAttemptService;

    @GetMapping("/dashboard")
    public String dashboard(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            Model model) {
        StudentExamListResponse overview =
                examService.getExamsForStudent(currentUser.getId());
        List<StudentExamResponse> upcomingExams = overview.getExams().stream()
                .filter(exam -> exam.getStatus() == ExamTimeStatus.UP_COMING)
                .sorted(Comparator.comparing(
                        StudentExamResponse::getStartTime,
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .limit(MAX_UPCOMING_EXAMS)
                .toList();
        List<StudentResultHistoryItemResponse> history =
                examAttemptService.getResultHistory(currentUser.getId());

        model.addAttribute("examOverview", overview);
        model.addAttribute("upcomingExams", upcomingExams);
        model.addAttribute("latestResult", history.isEmpty() ? null : history.get(0));
        return "student/dashboard";
    }
}

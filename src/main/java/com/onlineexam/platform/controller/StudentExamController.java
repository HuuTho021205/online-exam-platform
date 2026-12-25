package com.onlineexam.platform.controller;

import com.onlineexam.platform.dto.StudentExamListResponse;
import com.onlineexam.platform.security.CustomUserDetails;
import com.onlineexam.platform.service.ExamService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
@RequestMapping("/student/exams")
@RequiredArgsConstructor
public class StudentExamController {
    private final ExamService examService;

    @GetMapping
    public String list(Model model, @AuthenticationPrincipal CustomUserDetails currentUser) {
        StudentExamListResponse response = examService.getExamsForStudent(currentUser.getId());
        model.addAttribute("classroomName", response.getClassroomName());
        model.addAttribute("exams", response.getExams());
        model.addAttribute("ongoingCount", response.getOngoingCount());
        model.addAttribute("upcomingCount", response.getUpcomingCount());
        model.addAttribute("endedCount", response.getEndedCount());
        model.addAttribute("submittedCount", response.getSubmittedCount());
        model.addAttribute("enterableCount", response.getEnterableCount());
        return "student/exams/list";
    }
}
package com.onlineexam.platform.controller;

import com.onlineexam.platform.dto.StudentResultHistoryItemResponse;
import com.onlineexam.platform.security.CustomUserDetails;
import com.onlineexam.platform.service.ExamAttemptService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import java.util.List;

@Controller
@RequestMapping("/student/results")
@RequiredArgsConstructor
public class StudentResultController {
    private final ExamAttemptService examAttemptService;

    @GetMapping
    public String list(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            Model model) {
        List<StudentResultHistoryItemResponse> results =
                examAttemptService.getResultHistory(currentUser.getId());
        model.addAttribute("results", results);
        return "student/results/list";
    }
}

package com.onlineexam.platform.controller;

import com.onlineexam.platform.dto.ExamResponse;
import com.onlineexam.platform.security.CustomUserDetails;
import com.onlineexam.platform.service.ExamService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
@RequestMapping("/lecturer")
@RequiredArgsConstructor
public class LecturerDashboardController {

    private static final int RECENT_EXAM_LIMIT = 5;

    private final ExamService examService;

    @GetMapping("/dashboard")
    public String dashboard(
            @AuthenticationPrincipal CustomUserDetails currentUser,
            Model model) {
        Page<ExamResponse> examPage =
                examService.getAllExam(PageRequest.of(0, RECENT_EXAM_LIMIT), currentUser.getId());

        model.addAttribute("examPage", examPage);
        model.addAttribute("recentExams", examPage.getContent());
        model.addAttribute("totalExams", examPage.getTotalElements());
        return "lecturer/dashboard";
    }
}

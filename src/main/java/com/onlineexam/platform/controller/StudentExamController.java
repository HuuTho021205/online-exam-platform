package com.onlineexam.platform.controller;

import com.onlineexam.platform.dto.StudentExamListResponse;
import com.onlineexam.platform.exception.BusinessRuleException;
import com.onlineexam.platform.security.CustomUserDetails;
import com.onlineexam.platform.service.ExamAttemptService;
import com.onlineexam.platform.service.ExamService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/student/exams")
@RequiredArgsConstructor
public class StudentExamController {
    private final ExamService examService;
    private final ExamAttemptService examAttemptService;
    private static final String LIST_VIEW = "student/exams/list";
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
        return LIST_VIEW;
    }

    @PostMapping("/{examId}/attempts")
    public String startOrResumeAttempt(@PathVariable Long examId,
                                       @AuthenticationPrincipal CustomUserDetails currentUser,
                                       RedirectAttributes redirectAttributes) {
        try {
            Long examAttemptId = examAttemptService.startOrResumeAttempt(examId, currentUser.getId());
            return "redirect:/student/attempts/" + examAttemptId;
        } catch (BusinessRuleException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getErrorMessage());
            return "redirect:/student/exams";
        }
    }
}
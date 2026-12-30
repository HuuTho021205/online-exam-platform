package com.onlineexam.platform.controller;

import com.onlineexam.platform.dto.AttemptRemainingTimeResponse;
import com.onlineexam.platform.dto.AttemptResultResponse;
import com.onlineexam.platform.dto.AttemptSubmitResponse;
import com.onlineexam.platform.dto.ExamAttemptResponse;
import com.onlineexam.platform.entity.ExamAttemptStatus;
import com.onlineexam.platform.security.CustomUserDetails;
import com.onlineexam.platform.service.ExamAttemptService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
@RequiredArgsConstructor
@RequestMapping("/student/attempts")
public class StudentExamAttemptController {
    private final ExamAttemptService examAttemptService;

    @GetMapping("/{attemptId}")
    public String getAttempt(@PathVariable Long attemptId, @AuthenticationPrincipal CustomUserDetails currentUser,
                             Model model) {
        ExamAttemptResponse examAttempt = examAttemptService.getExamAttempt(attemptId, currentUser.getId());
        if (examAttempt.getExamAttemptStatus() == ExamAttemptStatus.SUBMITTED) {
            return "redirect:/student/attempts/" + attemptId + "/submitted";
        }
        model.addAttribute("examAttempt", examAttempt);
        return "student/attempts/take-exam";
    }

    @GetMapping(value = "/{attemptId}/countdown", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public ResponseEntity<AttemptRemainingTimeResponse> getCountdown(
            @PathVariable Long attemptId,
            @AuthenticationPrincipal CustomUserDetails currentUser) {
        AttemptRemainingTimeResponse response =
                examAttemptService.getRemainingTime(attemptId, currentUser.getId());
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(response);
    }

    @PostMapping("/{attemptId}/submit")
    public String submit(
            @PathVariable Long attemptId,
            @AuthenticationPrincipal CustomUserDetails currentUser) {
        examAttemptService.submitAttempt(attemptId, currentUser.getId());
        return "redirect:/student/attempts/" + attemptId + "/submitted";
    }

    @GetMapping("/{attemptId}/submitted")
    public String submittedSuccess(
            @PathVariable Long attemptId,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            Model model) {
        AttemptSubmitResponse result = examAttemptService.getSubmittedAttempt(attemptId, currentUser.getId());
        model.addAttribute("result", result);
        return "student/attempts/submit-success";
    }

    @GetMapping("/{attemptId}/result")
    public String result(
            @PathVariable Long attemptId,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            Model model) {
        AttemptResultResponse result = examAttemptService.getAttemptResult(attemptId, currentUser.getId());
        model.addAttribute("result", result);
        return "student/attempts/result";
    }
}

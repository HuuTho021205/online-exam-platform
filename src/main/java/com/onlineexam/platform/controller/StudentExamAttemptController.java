package com.onlineexam.platform.controller;

import com.onlineexam.platform.dto.AttemptRemainingTimeResponse;
import com.onlineexam.platform.dto.ExamAttemptResponse;
import com.onlineexam.platform.security.CustomUserDetails;
import com.onlineexam.platform.service.ExamAttemptService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseBody;

@Controller
@RequiredArgsConstructor
@RequestMapping("/student/attempts")
public class StudentExamAttemptController {
    private final ExamAttemptService examAttemptService;

    @GetMapping("/{attemptId}")
    public String getAttempt(@PathVariable Long attemptId, @AuthenticationPrincipal CustomUserDetails currentUser,
                             Model model) {
        ExamAttemptResponse examAttempt = examAttemptService.getExamAttempt(attemptId, currentUser.getId());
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
}

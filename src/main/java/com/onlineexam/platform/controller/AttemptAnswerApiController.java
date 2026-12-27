package com.onlineexam.platform.controller;

import com.onlineexam.platform.dto.AttemptAnswerRequest;
import com.onlineexam.platform.dto.AttemptAnswerResponse;
import com.onlineexam.platform.security.CustomUserDetails;
import com.onlineexam.platform.service.ExamAttemptService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/attempts")
@RequiredArgsConstructor
public class AttemptAnswerApiController {
    private final ExamAttemptService examAttemptService;

    @PostMapping("/{attemptId}/answers")
    public ResponseEntity<AttemptAnswerResponse> saveAnswer(
            @PathVariable Long attemptId,
            @AuthenticationPrincipal CustomUserDetails currentUser,
            @Valid @RequestBody AttemptAnswerRequest request) {
        AttemptAnswerResponse response =
                examAttemptService.saveAnswer(attemptId, currentUser.getId(), request);
        return ResponseEntity.ok(response);
    }
}

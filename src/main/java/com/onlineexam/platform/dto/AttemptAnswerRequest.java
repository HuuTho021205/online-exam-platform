package com.onlineexam.platform.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@NoArgsConstructor
@AllArgsConstructor
@Data
public class AttemptAnswerRequest {
    @NotNull(message = "Thiếu mã câu hỏi")
    private Long questionId;
    private Long choiceId;
}

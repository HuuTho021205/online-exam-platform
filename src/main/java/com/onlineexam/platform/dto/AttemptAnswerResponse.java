package com.onlineexam.platform.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@NoArgsConstructor
@AllArgsConstructor
@Data
public class AttemptAnswerResponse {
    private Long questionId;
    private Long choiceId;
}

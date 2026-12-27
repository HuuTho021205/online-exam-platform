package com.onlineexam.platform.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@NoArgsConstructor
@AllArgsConstructor
@Data
public class AttemptQuestionResponse {
    private Long questionId;
    private Integer displayOrder;
    private String content;
    private Long selectedChoiceId;
    private List<AttemptChoiceResponse> choices = new ArrayList<>();
}

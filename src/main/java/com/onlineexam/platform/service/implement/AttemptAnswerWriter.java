package com.onlineexam.platform.service.implement;

import com.onlineexam.platform.entity.AttemptAnswer;
import com.onlineexam.platform.repository.AttemptAnswerRepository;
import com.onlineexam.platform.repository.ChoiceRepository;
import com.onlineexam.platform.repository.ExamAttemptRepository;
import com.onlineexam.platform.repository.QuestionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class AttemptAnswerWriter {
    private final AttemptAnswerRepository attemptAnswerRepository;
    private final ExamAttemptRepository examAttemptRepository;
    private final QuestionRepository questionRepository;
    private final ChoiceRepository choiceRepository;

    @Transactional
    public void upsert(Long examAttemptId, Long questionId, Long choiceId) {
        AttemptAnswer answer = attemptAnswerRepository
                .findByExamAttempt_ExamAttemptIdAndQuestion_QuestionId(examAttemptId, questionId)
                .orElseGet(() -> {
                    AttemptAnswer created = new AttemptAnswer();
                    created.setExamAttempt(examAttemptRepository.getReferenceById(examAttemptId));
                    created.setQuestion(questionRepository.getReferenceById(questionId));
                    return created;
                });
        answer.setChoice(choiceRepository.getReferenceById(choiceId));
        attemptAnswerRepository.saveAndFlush(answer);
    }

    @Transactional
    public void delete(Long examAttemptId, Long questionId) {
        attemptAnswerRepository.findByExamAttempt_ExamAttemptIdAndQuestion_QuestionId(examAttemptId, questionId)
                .ifPresent(answer -> {
                    attemptAnswerRepository.delete(answer);
                    attemptAnswerRepository.flush();
                });
    }
}

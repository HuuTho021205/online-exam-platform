package com.onlineexam.platform.controller;

import com.onlineexam.platform.config.AppConstant;
import com.onlineexam.platform.dto.QuestionRequest;
import com.onlineexam.platform.dto.QuestionResponse;
import com.onlineexam.platform.exception.BusinessRuleException;
import com.onlineexam.platform.service.QuestionService;
import com.onlineexam.platform.service.SubjectService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Slf4j
@Controller
@RequestMapping("/lecturer/questions")
@RequiredArgsConstructor
public class LecturerQuestionController {

    private final QuestionService questionService;
    private final SubjectService subjectService;

    private static final String LIST_VIEW = "lecturer/questions/list";
    private static final String FORM_VIEW = "lecturer/questions/form";
    private static final String LIST_REDIRECT = "redirect:/lecturer/questions";

    @GetMapping
    public String list(Model model,
                       @RequestParam(required = false) String search,
                       @RequestParam(required = false) Long subjectId,
                       @RequestParam(defaultValue = AppConstant.PAGE_NUMBER) int page,
                       @RequestParam(defaultValue = AppConstant.PAGE_SIZE) int size) {
        Pageable pageable = PageRequest.of(page, size);
        Page<QuestionResponse> questionPage = questionService.getAllQuestion(search, pageable, subjectId);

        model.addAttribute("questionPage", questionPage);
        model.addAttribute("questions", questionPage.getContent());
        model.addAttribute("subjectId", subjectId);
        model.addAttribute("subjects", subjectService.getAllSubjects());
        model.addAttribute("startIndex", questionPage.getNumber() * questionPage.getSize());
        model.addAttribute("search", search);
        return LIST_VIEW;
    }

    @GetMapping("/new")
    public String showCreateForm(Model model) {
        model.addAttribute("questionRequest", new QuestionRequest());
        prepareForm(model, "Thêm câu hỏi", "/lecturer/questions");
        return FORM_VIEW;
    }

    @PostMapping
    public String createQuestion(Model model,
                                 @Valid @ModelAttribute("questionRequest") QuestionRequest form,
                                 BindingResult bindingResult,
                                 RedirectAttributes redirectAttributes) {
        if (!bindingResult.hasErrors()) {
            try {
                questionService.createQuestion(form);
                redirectAttributes.addFlashAttribute("successMessage", "Câu hỏi đã được tạo thành công");
                return LIST_REDIRECT;
            } catch (BusinessRuleException ex) {
                log.warn("Create question rejected: {}", ex.getMessage());
                bindingResult.reject("question.rule", ex.getErrorMessage());
            }
        }
        prepareForm(model, "Thêm câu hỏi", "/lecturer/questions");
        return FORM_VIEW;
    }

    @GetMapping("/{id}/edit")
    public String showEditForm(Model model, @PathVariable Long id) {
        QuestionRequest form = questionService.getQuestionById(id);
        model.addAttribute("questionRequest", form);
        String pageTitle = form.isHasAttempts() ? "Chi tiết câu hỏi (Chỉ xem)" : "Chỉnh sửa câu hỏi";
        prepareForm(model, pageTitle, "/lecturer/questions/" + id);
        return FORM_VIEW;
    }

    @PostMapping("/{id}")
    public String updateQuestion(Model model,
                                 @PathVariable Long id,
                                 @Valid @ModelAttribute("questionRequest") QuestionRequest form,
                                 BindingResult bindingResult,
                                 RedirectAttributes redirectAttributes) {
        QuestionRequest currentStatus = questionService.getQuestionById(id);
        form.setInExam(currentStatus.isInExam());
        form.setHasAttempts(currentStatus.isHasAttempts());
        if (!bindingResult.hasErrors()) {
            try {
                questionService.updateQuestion(id, form);
                redirectAttributes.addFlashAttribute("successMessage", "Câu hỏi đã được cập nhật thành công");
                return LIST_REDIRECT;
            } catch (BusinessRuleException ex) {
                log.warn("Update question rejected: {}", ex.getMessage());
                bindingResult.reject("question.rule", ex.getErrorMessage());
            }
        }
        String pageTitle = form.isHasAttempts() ? "Chi tiết câu hỏi (Chỉ xem)" : "Chỉnh sửa câu hỏi";
        prepareForm(model, pageTitle, "/lecturer/questions/" + id);
        return FORM_VIEW;
    }

    @PostMapping("/{id}/delete")
    public String deleteQuestion(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        try {
            questionService.deleteQuestion(id);
            redirectAttributes.addFlashAttribute("successMessage", "Xóa câu hỏi thành công");
        } catch (BusinessRuleException ex) {
            log.warn("Delete question rejected: {}", ex.getMessage());
            redirectAttributes.addFlashAttribute("errorMessage", ex.getErrorMessage());
        }
        return LIST_REDIRECT;
    }

    private void prepareForm(Model model, String pageTitle, String actionForm) {
        model.addAttribute("pageTitle", pageTitle);
        model.addAttribute("actionForm", actionForm);
        model.addAttribute("subjects", subjectService.getAllSubjects());
    }
}
package com.onlineexam.platform.controller;

import com.onlineexam.platform.config.AppConstant;
import com.onlineexam.platform.dto.ExamDetailResponse;
import com.onlineexam.platform.dto.ExamRequest;
import com.onlineexam.platform.dto.ExamResponse;
import com.onlineexam.platform.dto.ExamResultsResponse;
import com.onlineexam.platform.exception.BusinessRuleException;
import com.onlineexam.platform.security.CustomUserDetails;
import com.onlineexam.platform.service.ClassroomService;
import com.onlineexam.platform.service.ExamResultService;
import com.onlineexam.platform.service.ExamService;
import com.onlineexam.platform.service.SubjectService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Slf4j
@Controller
@RequestMapping("/lecturer/exams")
@RequiredArgsConstructor
public class LecturerExamController {

    private final ExamService examService;
    private final SubjectService subjectService;
    private final ClassroomService classroomService;
    private final ExamResultService examResultService;

    private static final String LIST_VIEW = "lecturer/exams/list";
    private static final String FORM_VIEW = "lecturer/exams/form";
    private static final String DETAIL_VIEW = "lecturer/exams/detail";
    private static final String RESULTS_VIEW = "lecturer/exams/results";
    private static final String LIST_REDIRECT = "redirect:/lecturer/exams";

    @GetMapping
    public String list(Model model,
                       @AuthenticationPrincipal CustomUserDetails currentUser,
                       @RequestParam(defaultValue = AppConstant.PAGE_NUMBER) int page,
                       @RequestParam(defaultValue = AppConstant.PAGE_SIZE) int size) {
        Pageable pageable = PageRequest.of(page, size);
        Page<ExamResponse> examPage = examService.getAllExam(pageable, currentUser.getId());

        model.addAttribute("examPage", examPage);
        model.addAttribute("exams", examPage.getContent());
        model.addAttribute("startIndex", examPage.getNumber() * examPage.getSize());
        return LIST_VIEW;
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable Long id,
                         @AuthenticationPrincipal CustomUserDetails currentUser,
                         Model model) {
        ExamDetailResponse exam = examService.getExamDetailById(id, currentUser.getId());
        model.addAttribute("exam", exam);
        return DETAIL_VIEW;
    }

    @GetMapping("/{id}/results")
    public String results(@PathVariable Long id,
                          @AuthenticationPrincipal CustomUserDetails currentUser,
                          Model model) {
        ExamResultsResponse result = examResultService.getExamResults(id, currentUser.getId());
        model.addAttribute("exam", result);
        return RESULTS_VIEW;
    }

    @GetMapping("/new")
    public String showCreateForm(Model model) {
        model.addAttribute("examRequest", new ExamRequest());
        prepareForm(model, "Tạo kỳ thi mới", "/lecturer/exams");
        return FORM_VIEW;
    }

    @PostMapping
    public String createExam(@AuthenticationPrincipal CustomUserDetails currentUser,
                             @Valid @ModelAttribute("examRequest") ExamRequest form,
                             BindingResult bindingResult,
                             Model model,
                             RedirectAttributes redirectAttributes) {
        if (!bindingResult.hasErrors()) {
            try {
                Long createdId = examService.createExam(form, currentUser.getId());
                redirectAttributes.addFlashAttribute("successMessage", "Tạo kỳ thi thành công");
                return "redirect:/lecturer/exams/" + createdId;
            } catch (BusinessRuleException ex) {
                log.warn("Create exam rejected: {}", ex.getMessage());
                mapBusinessRuleToBindingResult(ex, bindingResult);
            }
        }
        prepareForm(model, "Tạo kỳ thi mới", "/lecturer/exams");
        return FORM_VIEW;
    }

    @GetMapping("/{id}/edit")
    public String showEditForm(@PathVariable Long id,
                               @AuthenticationPrincipal CustomUserDetails currentUser,
                               Model model) {
        ExamRequest form = examService.getExamById(id, currentUser.getId());
        model.addAttribute("examRequest", form);
        String pageTitle = form.isHasAttempts() ? "Thông tin kỳ thi (Chỉ xem)" : "Chỉnh sửa kỳ thi";
        prepareForm(model, pageTitle, "/lecturer/exams/" + id);
        return FORM_VIEW;
    }

    @PostMapping("/{id}")
    public String updateExam(@PathVariable Long id,
                             @AuthenticationPrincipal CustomUserDetails currentUser,
                             @Valid @ModelAttribute("examRequest") ExamRequest form,
                             BindingResult bindingResult,
                             Model model,
                             RedirectAttributes redirectAttributes) {
        ExamRequest currentStatus = examService.getExamById(id, currentUser.getId());
        form.setHasAttempts(currentStatus.isHasAttempts());

        if (!bindingResult.hasErrors()) {
            try {
                examService.updateExam(id, form, currentUser.getId());
                redirectAttributes.addFlashAttribute("successMessage", "Cập nhật kỳ thi thành công");
                return LIST_REDIRECT;
            } catch (BusinessRuleException ex) {
                log.warn("Update exam rejected: {}", ex.getMessage());
                mapBusinessRuleToBindingResult(ex, bindingResult);
            }
        }
        String pageTitle = form.isHasAttempts() ? "Thông tin kỳ thi (Chỉ xem)" : "Chỉnh sửa kỳ thi";
        prepareForm(model, pageTitle, "/lecturer/exams/" + id);
        return FORM_VIEW;
    }

    @PostMapping("/{id}/delete")
    public String deleteExam(@PathVariable Long id,
                             @AuthenticationPrincipal CustomUserDetails currentUser,
                             RedirectAttributes redirectAttributes) {
        try {
            examService.deleteExam(id, currentUser.getId());
            redirectAttributes.addFlashAttribute("successMessage", "Xóa kỳ thi thành công");
        } catch (BusinessRuleException ex) {
            log.warn("Delete exam rejected: {}", ex.getMessage());
            redirectAttributes.addFlashAttribute("errorMessage", ex.getErrorMessage());
        }
        return LIST_REDIRECT;
    }

    private void prepareForm(Model model, String pageTitle, String actionForm) {
        model.addAttribute("pageTitle", pageTitle);
        model.addAttribute("actionForm", actionForm);
        model.addAttribute("subjects", subjectService.getAllSubjects());
        model.addAttribute("classrooms", classroomService.getAllClassrooms());
    }

    private void mapBusinessRuleToBindingResult(BusinessRuleException ex, BindingResult bindingResult) {
        String internalMsg = ex.getMessage() == null ? "" : ex.getMessage();
        String userMsg = ex.getErrorMessage();

        if (internalMsg.startsWith("Exam name")) {
            bindingResult.rejectValue("examName", "exam.rule", userMsg);
        } else if (internalMsg.startsWith("Question count")
                || internalMsg.startsWith("Subject has no question")
                || internalMsg.startsWith("Not enough questions")
                || internalMsg.startsWith("Random question")) {
            bindingResult.rejectValue("questionCount", "exam.rule", userMsg);
        } else if (internalMsg.startsWith("Start time")) {
            bindingResult.rejectValue("startTime", "exam.rule", userMsg);
        } else if (internalMsg.startsWith("End time")) {
            bindingResult.rejectValue("endTime", "exam.rule", userMsg);
        } else if (internalMsg.startsWith("Duration")) {
            bindingResult.rejectValue("durationMinutes", "exam.rule", userMsg);
        } else if (internalMsg.startsWith("Classroom")) {
            bindingResult.rejectValue("classroomIds", "exam.rule", userMsg);
        } else {
            bindingResult.reject("exam.rule", userMsg);
        }
    }
}
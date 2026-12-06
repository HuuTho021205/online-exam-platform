package com.onlineexam.platform.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ExamRequest {

    @NotBlank(message = "Tên kỳ thi không được để trống!")
    @Size(max = 150, message = "Tên kỳ thi không được vượt quá 150 ký tự!")
    private String examName;

    @NotNull(message = "Môn học không được để trống!")
    private Long subjectId;

    @NotNull(message = "Số lượng câu hỏi không được để trống!")
    @Min(value = 1, message = "Số lượng câu hỏi phải từ 1 trở lên!")
    @Max(value = 100, message = "Số lượng câu hỏi không được vượt quá 100!")
    private Integer questionCount;

    @NotNull(message = "Thời lượng thi không được để trống!")
    @Min(value = 1, message = "Thời lượng thi phải từ 1 phút trở lên!")
    @Max(value = 600, message = "Thời lượng thi không được vượt quá 600 phút!")
    private Integer durationMinutes;

    @NotNull(message = "Thời gian bắt đầu không được để trống!")
    @DateTimeFormat(pattern = "yyyy-MM-dd'T'HH:mm")
    private LocalDateTime startTime;

    @NotNull(message = "Thời gian kết thúc không được để trống!")
    @DateTimeFormat(pattern = "yyyy-MM-dd'T'HH:mm")
    private LocalDateTime endTime;

    @NotEmpty(message = "Vui lòng chọn ít nhất một lớp học!")
    private List<Long> classroomIds = new ArrayList<>();

    private boolean hasAttempts = false;
}
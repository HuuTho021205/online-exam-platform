package com.onlineexam.platform.dto;

import java.time.LocalDateTime;

public enum ExamTimeStatus {
    UP_COMING,
    ON_GOING,
    ENDED;
    public static ExamTimeStatus resolve(LocalDateTime startTime, LocalDateTime endTime, LocalDateTime now) {
        if (startTime == null || endTime == null || now == null) {
            throw new IllegalArgumentException("Start time, end time, and current time cannot be null");
        }
        if (now.isBefore(startTime)) {
            return UP_COMING;
        }
        if (now.isBefore(endTime)) {
            return ON_GOING;
        }
        return ENDED;
    }
}

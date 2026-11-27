package dev.clowiance.buyer.util;

import lombok.experimental.UtilityClass;

import java.time.Duration;

@UtilityClass
public class TimeFormat {

    // 1ч 5м, 45м, 30с
    public String format(Duration duration) {
        long seconds = Math.max(0, duration.getSeconds());
        long days = seconds / 86_400;
        long hours = seconds % 86_400 / 3600;
        long minutes = seconds % 3600 / 60;
        long rest = seconds % 60;
        StringBuilder out = new StringBuilder();
        if (days > 0) {
            out.append(days).append("д ");
        }
        if (hours > 0) {
            out.append(hours).append("ч ");
        }
        if (minutes > 0 && days == 0) {
            out.append(minutes).append("м ");
        }
        if (out.isEmpty() || (days == 0 && hours == 0 && minutes == 0)) {
            out.append(rest).append("с");
        }
        return out.toString().trim();
    }

    // 08:24:22 для обратного отсчета
    public String clock(Duration duration) {
        long seconds = Math.max(0, duration.getSeconds());
        return String.format("%02d:%02d:%02d", seconds / 3600, seconds % 3600 / 60, seconds % 60);
    }
}

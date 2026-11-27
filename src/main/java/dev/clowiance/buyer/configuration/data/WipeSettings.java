package dev.clowiance.buyer.configuration.data;

import java.time.ZoneId;

public record WipeSettings(
    String start,
    int shopDelayHours,
    ZoneId zone
) {
}

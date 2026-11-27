package dev.clowiance.buyer.shop;

import dev.clowiance.buyer.model.profile.BuyerProfile;


import java.time.Duration;

// временный процентный бонус к цене продажи
public final class BoosterManager {

    // тот же процент продлевает время, другой заменяет действующий
    public void activate(BuyerProfile profile, int percent, int minutes) {
        long now = System.currentTimeMillis();
        long duration = Duration.ofMinutes(minutes).toMillis();
        synchronized (profile) {
            boolean sameActive = profile.activeBoosterPercent(now) == percent;
            long base = sameActive ? profile.getBoosterUntil() : now;
            profile.setBooster(percent, base + duration);
        }
    }
}

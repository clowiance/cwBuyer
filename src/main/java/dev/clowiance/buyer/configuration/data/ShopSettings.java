package dev.clowiance.buyer.configuration.data;

import java.util.List;

public record ShopSettings(
    int repricesPerDay,
    double priceVariance,
    int priceRounding,
    double purchaseGrowth,
    long refreshCost,
    double refreshGrowth,
    List<Integer> rotatingUnlockLevels
) {
}

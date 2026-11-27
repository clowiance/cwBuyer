package dev.clowiance.buyer.configuration.data;

public record SaleSettings(
    double pointsExponent,
    double baseMultiplier,
    double maxMultiplier,
    long pointsPerStep,
    double step,
    double stingerStep,
    String stingerPermission,
    double saturation,
    double pressurePerItem,
    double halfLifeHours,
    double minCoefficient
) {
}

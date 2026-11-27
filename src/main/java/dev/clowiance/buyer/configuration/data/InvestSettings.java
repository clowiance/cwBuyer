package dev.clowiance.buyer.configuration.data;

public record InvestSettings(
    int maxLevel,
    int pointsPerLevel,
    double startPrice,
    double priceGrowth,
    double boostPerLevel,
    boolean reveal
) {
}

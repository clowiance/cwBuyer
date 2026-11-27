package dev.clowiance.buyer.configuration.data;

public record AutoSellSettings(
    int tickInterval,
    int sellIntervalTicks,
    int tooltipIntervalTicks
) {
}

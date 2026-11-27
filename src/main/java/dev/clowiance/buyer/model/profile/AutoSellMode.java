package dev.clowiance.buyer.model.profile;

// включено, включено до выхода, выключено
public enum AutoSellMode {
    ON, SESSION, OFF;

    public boolean active() {
        return this != OFF;
    }

    public static AutoSellMode parse(String raw) {
        try {
            return valueOf(raw.toUpperCase());
        } catch (IllegalArgumentException | NullPointerException e) {
            return OFF;
        }
    }
}

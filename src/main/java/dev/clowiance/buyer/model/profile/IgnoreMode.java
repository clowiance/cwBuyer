package dev.clowiance.buyer.model.profile;

// порядок совпадает с порядком строк в меню настроек
public enum IgnoreMode {
    NONE, HOTBAR, HAND;

    public static IgnoreMode parse(String raw) {
        try {
            return valueOf(raw.toUpperCase());
        } catch (IllegalArgumentException | NullPointerException e) {
            return NONE;
        }
    }
}

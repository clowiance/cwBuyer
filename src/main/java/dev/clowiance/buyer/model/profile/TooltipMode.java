package dev.clowiance.buyer.model.profile;

// где показывать подсказку цены: везде, только в меню скупщика, нигде
public enum TooltipMode {
    EVERYWHERE, MENU_ONLY, NEVER;

    public static TooltipMode parse(String raw) {
        try {
            return valueOf(raw.toUpperCase());
        } catch (IllegalArgumentException | NullPointerException e) {
            return EVERYWHERE;
        }
    }
}

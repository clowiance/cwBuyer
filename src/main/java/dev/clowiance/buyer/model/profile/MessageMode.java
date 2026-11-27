package dev.clowiance.buyer.model.profile;

// сообщение при авто-продаже: со звуком, без звука, выключено
public enum MessageMode {
    SOUND, SILENT, OFF;

    public static MessageMode parse(String raw) {
        try {
            return valueOf(raw.toUpperCase());
        } catch (IllegalArgumentException | NullPointerException e) {
            return SOUND;
        }
    }
}

package dev.clowiance.buyer.util;

import lombok.experimental.UtilityClass;
import org.bukkit.event.inventory.InventoryClickEvent;

@UtilityClass
public class Cycle {

    // лкм листает вниз по списку, пкм вверх, список замкнут в кольцо
    public <E extends Enum<E>> E step(E current, boolean forward) {
        E[] values = current.getDeclaringClass().getEnumConstants();
        int shift = forward ? 1 : values.length - 1;
        return values[(current.ordinal() + shift) % values.length];
    }

    public <E extends Enum<E>> E step(E current, InventoryClickEvent event) {
        return step(current, !event.isRightClick());
    }
}

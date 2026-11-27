package dev.clowiance.buyer.model.profile;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

// накопленное давление продаж по одному предмету у одного игрока
@Getter
@Setter
@AllArgsConstructor
public final class PressureEntry {

    private double value;
    private long updatedAt;
}

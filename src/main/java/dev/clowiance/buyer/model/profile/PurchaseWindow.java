package dev.clowiance.buyer.model.profile;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

// сколько раз игрок купил товар в текущем окне цен, при смене окна счетчик начинается заново
@Getter
@Setter
@AllArgsConstructor
public final class PurchaseWindow {

    private long key;
    private int count;
}

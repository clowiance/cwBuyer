package dev.clowiance.buyer.model.sale;

import java.util.List;

public record SaleQuote(List<SaleLine> lines, double coins, long points, int items) {

    public static final SaleQuote EMPTY = new SaleQuote(List.of(), 0, 0, 0);

    public boolean isEmpty() {
        return items == 0;
    }
}

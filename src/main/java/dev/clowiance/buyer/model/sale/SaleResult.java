package dev.clowiance.buyer.model.sale;

public record SaleResult(SaleQuote quote, double multiplierBefore, double multiplierAfter) {

    public boolean multiplierGrew() {
        return multiplierAfter > multiplierBefore + 1e-9;
    }
}

package dev.clowiance.buyer.sale;

import lombok.experimental.UtilityClass;

// давление растет с каждым проданным предметом и затухает со временем
// коэффициент цены = saturation / (saturation + давление), но не ниже минимума
@UtilityClass
public class PressureMath {

    public double decay(double stored, long updatedAt, long now, double halfLifeHours) {
        if (stored <= 0 || now <= updatedAt) {
            return Math.max(0, stored);
        }
        double hours = (now - updatedAt) / 3_600_000.0;
        return stored * Math.pow(0.5, hours / halfLifeHours);
    }

    public double coefficient(double pressure, double saturation, double min) {
        return Math.max(min, saturation / (saturation + Math.max(0, pressure)));
    }

    // сумма коэффициентов по n проданным подряд предметам, интеграл без цикла по штукам
    public double integrate(double p0, double n, double perItem, double saturation, double min) {
        if (n <= 0) {
            return 0;
        }
        double floorPressure = saturation * (1.0 / min - 1.0);
        if (p0 >= floorPressure) {
            return n * min;
        }
        double unitsToFloor = (floorPressure - p0) / perItem;
        double scale = saturation / perItem;
        if (n <= unitsToFloor) {
            return scale * Math.log((saturation + p0 + perItem * n) / (saturation + p0));
        }
        return scale * Math.log((saturation + floorPressure) / (saturation + p0)) + (n - unitsToFloor) * min;
    }
}

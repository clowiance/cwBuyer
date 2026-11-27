package dev.clowiance.buyer;

import dev.clowiance.buyer.sale.PressureMath;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PressureMathTest {

    private static final double SATURATION = 4096;
    private static final double MIN = 0.25;

    @Test
    void pressureHalvesEveryHalfLife() {
        double decayed = PressureMath.decay(1000, 0, 6 * 3_600_000L, 6);
        assertEquals(500, decayed, 1e-6);
    }

    @Test
    void coefficientDropsWithPressureAndRespectsFloor() {
        assertEquals(1.0, PressureMath.coefficient(0, SATURATION, MIN), 1e-9);
        assertEquals(0.5, PressureMath.coefficient(SATURATION, SATURATION, MIN), 1e-9);
        assertEquals(MIN, PressureMath.coefficient(1_000_000, SATURATION, MIN), 1e-9);
    }

    @Test
    void integralMatchesBruteForceSum() {
        double p0 = 300;
        int n = 5000;
        double expected = 0;
        for (int i = 0; i < n; i++) {
            expected += PressureMath.coefficient(p0 + i, SATURATION, MIN);
        }
        double actual = PressureMath.integrate(p0, n, 1.0, SATURATION, MIN);
        // интеграл приближает сумму, допускаем расхождение в доли процента
        assertEquals(expected, actual, expected * 0.002);
    }

    @Test
    void integralBeyondFloorIsLinear() {
        double actual = PressureMath.integrate(1_000_000, 100, 1.0, SATURATION, MIN);
        assertEquals(100 * MIN, actual, 1e-9);
    }

    @Test
    void sellingInOneBatchNeverBeatsSellingOneByOne() {
        double oneBatch = PressureMath.integrate(0, 10_000, 1.0, SATURATION, MIN);
        assertTrue(oneBatch < 10_000, "массовая продажа не должна идти по полной цене");
        assertTrue(oneBatch > 10_000 * MIN);
    }
}

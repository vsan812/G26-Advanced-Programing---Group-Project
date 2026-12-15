// AI-ASSISTED: Claude Code, 2026-12-15
package my.edu.taylors.ap.scenario.mine;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Counter kaya jars: price x quantity, K4 rounding to 5 sen, 0-10 per bill. */
class CounterSaleTest {

    static final String QUILLMARK = "generated";

    @Test
    void oneAndTwoJarsAtTheRealPrice() {
        assertEquals(1500, CounterSale.KAYA_JAR_PRICE_SEN);
        CounterSale.Jars one = CounterSale.kayaJars(1);
        assertEquals(1500, one.subtotalSen());
        assertEquals(0, one.roundingSen());
        assertEquals(1500, one.totalSen());
        CounterSale.Jars two = CounterSale.kayaJars(2);
        assertEquals(3000, two.subtotalSen());
        assertEquals(3000, two.totalSen());
        assertEquals(0, CounterSale.kayaJars(0).totalSen());
    }

    @Test
    void anOddUnitPriceIsRoundedByK4() {
        CounterSale.Jars up = CounterSale.price(1, 1199);         // ends in 9: rounds up to RM12.00
        assertEquals(1, up.roundingSen());
        assertEquals(1200, up.totalSen());
        CounterSale.Jars down = CounterSale.price(3, 1199);       // 3597 ends in 7: rounds down to 3595
        assertEquals(-2, down.roundingSen());
        assertEquals(3595, down.totalSen());
        assertEquals(down.subtotalSen() + down.roundingSen(), down.totalSen());
    }

    @Test
    void quantityMustBeZeroToTen() {
        assertDoesNotThrow(() -> CounterSale.kayaJars(CounterSale.MAX_JARS_PER_BILL));
        assertThrows(IllegalArgumentException.class, () -> CounterSale.kayaJars(-1));
        assertThrows(IllegalArgumentException.class, () -> CounterSale.kayaJars(CounterSale.MAX_JARS_PER_BILL + 1));
    }
}

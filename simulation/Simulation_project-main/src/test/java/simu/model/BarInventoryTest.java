package simu.model;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.function.DoubleSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BarInventoryTest {

    private static DoubleSupplier numbers(double... values) {
        int[] index = {0};
        return () -> values[Math.min(index[0]++, values.length - 1)];
    }

    private static BarInventory bar(DoubleSupplier random, int limit, int amount, double substitute,
                                    BarProduct... products) {
        return new BarInventory(List.of(products), random, limit, amount, 30.0, substitute);
    }

    @Test
    void chooseProductUsesDemandWeightsAndCountsDemand() {
        BarProduct beer = new BarProduct("beer", 10, 75);
        BarProduct water = new BarProduct("water", 10, 25);
        BarInventory bar = bar(numbers(0.0, 0.74, 0.76, 0.99), 0, 0, 0, beer, water);

        assertSame(beer, bar.chooseProduct());
        assertSame(beer, bar.chooseProduct());
        assertSame(water, bar.chooseProduct());
        assertSame(water, bar.chooseProduct());

        assertEquals(2, beer.getDemand());
        assertEquals(2, water.getDemand());
        assertEquals(4, bar.getTotalDemand());
    }

    @Test
    void productWithZeroWeightIsNeverChosen() {
        BarProduct beer = new BarProduct("beer", 10, 0);
        BarProduct water = new BarProduct("water", 10, 5);
        BarInventory bar = bar(numbers(0.0, 0.5, 0.999), 0, 0, 0, beer, water);

        for (int i = 0; i < 3; i++) {
            assertSame(water, bar.chooseProduct());
        }
        assertEquals(0, beer.getDemand());
    }

    @Test
    void sellingTakesOneFromStock() {
        BarProduct beer = new BarProduct("beer", 2, 1);
        BarInventory bar = bar(numbers(0.0), 0, 0, 0, beer);

        assertSame(beer, bar.serve(beer, 5.0));

        assertEquals(1, beer.getStock());
        assertEquals(1, beer.getSold());
        assertEquals(0, beer.getUnmet());
    }

    @Test
    void outOfStockWithoutSubstituteIsALostSale() {
        BarProduct beer = new BarProduct("beer", 1, 1);
        BarProduct water = new BarProduct("water", 5, 1);
        BarInventory bar = bar(numbers(0.5), 0, 0, 0.0, beer, water);

        assertSame(beer, bar.serve(beer, 10.0));
        assertNull(bar.serve(beer, 12.0));

        assertEquals(1, beer.getSold());
        assertEquals(1, beer.getUnmet());
        assertEquals(1, beer.getLost());
        assertEquals(5, water.getStock());
        assertEquals(10.0, beer.getFirstStockout(), 1e-9);
        assertEquals(5.0, beer.getOutOfStockTime(15.0), 1e-9);
    }

    @Test
    void outOfStockWithSubstituteSellsAnotherProduct() {
        BarProduct beer = new BarProduct("beer", 0, 1);
        BarProduct water = new BarProduct("water", 5, 1);
        BarInventory bar = bar(numbers(0.0), 0, 0, 1.0, beer, water);

        BarProduct sold = bar.serve(beer, 3.0);

        assertSame(water, sold);
        assertEquals(1, beer.getUnmet());
        assertEquals(0, beer.getLost());
        assertEquals(1, water.getSold());
        assertEquals(1, water.getSubstituteSales());
        assertEquals(4, water.getStock());
    }

    @Test
    void noSubstituteWhenEverythingIsOut() {
        BarProduct beer = new BarProduct("beer", 0, 1);
        BarProduct water = new BarProduct("water", 0, 1);
        BarInventory bar = bar(numbers(0.0), 0, 0, 1.0, beer, water);

        assertNull(bar.serve(beer, 1.0));
        assertEquals(1, beer.getLost());
        assertEquals(0, water.getSold());
    }

    @Test
    void startingWithNoStockCountsAsOutOfStockFromTimeZero() {
        BarProduct beer = new BarProduct("beer", 0, 1);

        assertEquals(0.0, beer.getFirstStockout(), 1e-9);
        assertEquals(7.0, beer.getOutOfStockTime(7.0), 1e-9);
    }

    @Test
    void orderIsMadeOnceWhenStockIsLowAndDeliveryAddsStock() {
        BarProduct beer = new BarProduct("beer", 3, 1);
        BarInventory bar = bar(numbers(0.0), 1, 10, 0, beer);

        assertFalse(bar.needsOrder(beer));
        bar.serve(beer, 1.0);
        assertFalse(bar.needsOrder(beer));
        bar.serve(beer, 2.0);
        assertTrue(bar.needsOrder(beer));

        bar.makeOrder(beer);
        assertFalse(bar.needsOrder(beer));

        bar.serve(beer, 3.0);
        bar.deliver(beer, 33.0);

        assertEquals(10, beer.getStock());
        assertEquals(1, beer.getDeliveries());
        assertFalse(beer.isOrderPending());
        assertEquals(30.0, beer.getOutOfStockTime(40.0), 1e-9);
    }

    @Test
    void noOrdersWhenRestockAmountIsZero() {
        BarProduct beer = new BarProduct("beer", 0, 1);
        BarInventory bar = bar(numbers(0.0), 5, 0, 0, beer);

        assertFalse(bar.needsOrder(beer));
    }

    @Test
    void wrongSettingsAreRejected() {
        BarProduct beer = new BarProduct("beer", 1, 1);
        BarProduct noDemand = new BarProduct("water", 1, 0);

        assertThrows(IllegalArgumentException.class, () -> bar(numbers(0.0), 0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> bar(numbers(0.0), 0, 0, 0, noDemand));
        assertThrows(IllegalArgumentException.class, () -> bar(numbers(0.0), 0, 0, 0, beer, new BarProduct("beer", 1, 1)));
        assertThrows(IllegalArgumentException.class, () -> bar(numbers(0.0), 0, 0, 1.5, beer));
        assertThrows(IllegalArgumentException.class, () -> new BarProduct("beer", -1, 1));
    }

    @Test
    void reportShowsProductsTotalAndFillRate() {
        BarProduct beer = new BarProduct("beer", 5, 1);
        BarInventory bar = bar(numbers(0.0), 0, 0, 0, beer);
        bar.chooseProduct();
        bar.serve(beer, 1.0);

        String report = bar.report(60.0);

        assertTrue(report.contains("beer"));
        assertTrue(report.contains("Total"));
        assertTrue(report.contains("Fill rate: 100.0 %"));
    }
}

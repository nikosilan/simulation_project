package simu.model;

import controller.IControllerMtoV;
import org.junit.jupiter.api.Test;
import simu.framework.Trace;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MyEngineBarInventoryTest {

    private static class CapturingController implements IControllerMtoV {
        final List<SimulationSnapshot> snapshots = new ArrayList<>();

        @Override
        public void showEndTime(double time) {}

        @Override
        public void visualiseCustomer() {}

        @Override
        public void updateView(SimulationSnapshot snapshot) {
            snapshots.add(snapshot);
        }

    }

    @Test
    void stockAndSalesBalanceAfterAFullRun() throws Exception {
        Trace.setTraceLevel(Trace.Level.ERR);
        CapturingController controller = new CapturingController();
        MyEngine engine = new MyEngine(controller, FestivalConfig.load(), 600.0, 400, 2, 2, 3);
        engine.setSimulationTime(600.0);
        engine.setDelay(0);

        engine.run();

        BarInventory bar = engine.getBarInventory();
        int unmet = 0;
        int lost = 0;
        int substitutes = 0;
        for (BarProduct product : bar.getProducts()) {
            assertEquals(product.getStartStock() + product.getDeliveries() * bar.getOrderAmount() - product.getSold(),
                    product.getStock(), product.getName());
            assertTrue(product.getStock() >= 0);
            unmet += product.getUnmet();
            lost += product.getLost();
            substitutes += product.getSubstituteSales();
        }

        assertEquals(unmet, lost + substitutes);
        assertTrue(bar.getTotalDemand() >= bar.getTotalSold() + bar.getTotalLost());
        assertTrue(bar.getTotalDemand() > 0);
        assertNotNull(controller.snapshots.get(controller.snapshots.size() - 1).barSummary());
    }

    @Test
    void liveSnapshotsShowEveryVisitorInExactlyOnePlace() throws Exception {
        Trace.setTraceLevel(Trace.Level.ERR);
        CapturingController controller = new CapturingController();
        MyEngine engine = new MyEngine(controller, FestivalConfig.load(), 300.0, 200, 2, 3, 3);
        engine.setSimulationTime(300.0);
        engine.setDelay(0);

        engine.run();

        assertTrue(controller.snapshots.size() > 1);
        double previousTime = 0;
        for (SimulationSnapshot snapshot : controller.snapshots) {
            Set<Integer> ids = new HashSet<>();
            for (SimulationSnapshot.VisitorDot visitor : snapshot.visitors()) {
                assertTrue(ids.add(visitor.id()), "visitor " + visitor.id() + " appears twice");
            }
            assertEquals(snapshot.arrived() - snapshot.turnedAway() - snapshot.exited(), snapshot.visitors().size());
            assertTrue(snapshot.time() >= previousTime);
            previousTime = snapshot.time();
        }

        SimulationSnapshot last = controller.snapshots.get(controller.snapshots.size() - 1);
        List<BarProduct> products = engine.getBarInventory().getProducts();
        assertEquals(products.size(), last.products().size());
        for (int i = 0; i < products.size(); i++) {
            assertEquals(products.get(i).getStock(), last.products().get(i).stock());
            assertEquals(products.get(i).getDemand(), last.products().get(i).demand());
            assertEquals(products.get(i).getSold(), last.products().get(i).sold());
        }
        assertEquals(engine.getBarInventory().summary(), last.barSummary());
    }
}

package simu.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.DoubleSupplier;

// Keeps track of the bar's products and their stock
public class BarInventory {
    private final List<BarProduct> products;
    private final DoubleSupplier random;
    private final int orderLimit;
    private final int orderAmount;           // 0 = no restocking
    private final double deliveryTime;
    private final double substituteChance;

    public BarInventory(List<BarProduct> products, DoubleSupplier random, int orderLimit,
                        int orderAmount, double deliveryTime, double substituteChance) {
        if (products == null || products.isEmpty()) {
            throw new IllegalArgumentException("The bar needs at least one product.");
        }
        int totalWeight = 0;
        List<String> names = new ArrayList<>();
        for (BarProduct product : products) {
            totalWeight += product.getDemandWeight();
            if (names.contains(product.getName())) {
                throw new IllegalArgumentException("Same product twice: " + product.getName());
            }
            names.add(product.getName());
        }
        if (totalWeight <= 0) {
            throw new IllegalArgumentException("At least one product needs a demand weight above zero.");
        }
        if (orderLimit < 0 || orderAmount < 0 || deliveryTime <= 0) {
            throw new IllegalArgumentException("Invalid restock settings.");
        }
        if (substituteChance < 0 || substituteChance > 1) {
            throw new IllegalArgumentException("Substitute chance must be between 0 and 1.");
        }
        this.products = products;
        this.random = random;
        this.orderLimit = orderLimit;
        this.orderAmount = orderAmount;
        this.deliveryTime = deliveryTime;
        this.substituteChance = substituteChance;
    }

    public static BarInventory fromConfig(FestivalConfig config, DoubleSupplier random) {
        List<BarProduct> products = new ArrayList<>();
        for (String name : config.getStringList("bar.products")) {
            products.add(new BarProduct(
                    name,
                    config.getNonNegativeInt("bar.product." + name + ".stock"),
                    config.getNonNegativeInt("bar.product." + name + ".demandWeight")));
        }
        return new BarInventory(
                products,
                random,
                config.getNonNegativeInt("bar.restock.threshold"),
                config.getNonNegativeInt("bar.restock.amount"),
                config.getPositiveDouble("bar.restock.delay"),
                config.getProbability("bar.substitution.probability"));
    }

    public BarProduct chooseProduct() {
        int totalWeight = 0;
        for (BarProduct product : products) {
            totalWeight += product.getDemandWeight();
        }

        double number = random.getAsDouble() * totalWeight;
        BarProduct chosen = null;
        for (BarProduct product : products) {
            if (product.getDemandWeight() == 0) {
                continue;
            }
            chosen = product;
            number -= product.getDemandWeight();
            if (number < 0) {
                break;
            }
        }

        chosen.addDemand();
        return chosen;
    }

    // returns the product that was sold, null if nothing was sold
    public BarProduct serve(BarProduct wanted, double now) {
        if (wanted.getStock() > 0) {
            wanted.sellOne(now);
            return wanted;
        }

        wanted.addUnmet();

        if (random.getAsDouble() < substituteChance) {
            BarProduct other = chooseOther(wanted);
            if (other != null) {
                other.sellOne(now);
                other.addSubstituteSale();
                return other;
            }
        }

        wanted.addLost();
        return null;
    }

    private BarProduct chooseOther(BarProduct wanted) {
        int totalWeight = 0;
        for (BarProduct product : products) {
            if (product != wanted && product.getStock() > 0) {
                totalWeight += product.getDemandWeight();
            }
        }

        if (totalWeight == 0) {
            for (BarProduct product : products) {
                if (product != wanted && product.getStock() > 0) {
                    return product;
                }
            }
            return null;
        }

        double number = random.getAsDouble() * totalWeight;
        BarProduct chosen = null;
        for (BarProduct product : products) {
            if (product == wanted || product.getStock() == 0 || product.getDemandWeight() == 0) {
                continue;
            }
            chosen = product;
            number -= product.getDemandWeight();
            if (number < 0) {
                break;
            }
        }
        return chosen;
    }

    public boolean needsOrder(BarProduct product) {
        return orderAmount > 0 && !product.isOrderPending() && product.getStock() <= orderLimit;
    }

    public void makeOrder(BarProduct product) {
        product.setOrderPending(true);
    }

    public void deliver(BarProduct product, double now) {
        product.addStock(orderAmount, now);
    }

    public int getOrderAmount() {
        return orderAmount;
    }

    public double getDeliveryTime() {
        return deliveryTime;
    }

    public List<BarProduct> getProducts() {
        return products;
    }

    public int getTotalDemand() {
        int total = 0;
        for (BarProduct product : products) {
            total += product.getDemand();
        }
        return total;
    }

    public int getTotalSold() {
        int total = 0;
        for (BarProduct product : products) {
            total += product.getSold();
        }
        return total;
    }

    public int getTotalLost() {
        int total = 0;
        for (BarProduct product : products) {
            total += product.getLost();
        }
        return total;
    }

    public List<SimulationSnapshot.ProductInfo> getInfo(double now) {
        List<SimulationSnapshot.ProductInfo> info = new ArrayList<>();
        for (BarProduct product : products) {
            info.add(new SimulationSnapshot.ProductInfo(product.getName(), product.getStock(),
                    product.getStartStock(), product.getDemand(), product.getSold(), product.getUnmet(),
                    product.getLost(), product.getSubstituteSales(), product.getOutOfStockTime(now),
                    product.getFirstStockout(), product.getDeliveries(), product.isOrderPending()));
        }
        return info;
    }

    public String summary() {
        int demand = 0, sold = 0, unmet = 0, lost = 0, substituted = 0, left = 0, deliveries = 0;
        BarProduct mostWanted = null;
        for (BarProduct product : products) {
            demand += product.getDemand();
            sold += product.getSold();
            unmet += product.getUnmet();
            lost += product.getLost();
            substituted += product.getSubstituteSales();
            left += product.getStock();
            deliveries += product.getDeliveries();
            if (mostWanted == null || product.getDemand() > mostWanted.getDemand()) {
                mostWanted = product;
            }
        }

        StringBuilder text = new StringBuilder();
        text.append("Total: demand " + demand + ", sold " + sold + ", unmet " + unmet + ", lost " + lost
                + ", subst " + substituted + ", left " + left + ", deliveries " + deliveries + "\n");

        int served = sold + lost;
        if (served > 0) {
            text.append(String.format(Locale.ROOT, "Fill rate: %.1f %% of served visitors got a drink\n",
                    100.0 * sold / served));
        }
        if (demand > 0) {
            text.append(String.format(Locale.ROOT, "Most wanted: %s (%.1f %% of demand)\n",
                    mostWanted.getName(), 100.0 * mostWanted.getDemand() / demand));
        }
        text.append("Waiting for a drink: " + (demand - served) + "\n");
        return text.toString();
    }

    public String report(double now) {
        StringBuilder text = new StringBuilder();
        text.append(String.format(Locale.ROOT, "Bar inventory and demand (%.0f min)\n", now));
        text.append(String.format("%-10s %6s %5s %5s %5s %5s %6s %8s %9s %5s\n",
                "Product", "Demand", "Sold", "Unmet", "Lost", "Subst", "Left", "OOS min", "First out", "Deliv"));

        for (BarProduct product : products) {
            String stock = String.valueOf(product.getStock());
            if (product.isOrderPending()) {
                stock += "*";
            }
            String firstOut = "-";
            if (product.getFirstStockout() >= 0) {
                firstOut = String.format(Locale.ROOT, "%.0f", product.getFirstStockout());
            }

            text.append(String.format(Locale.ROOT, "%-10s %6d %5d %5d %5d %5d %6s %8.1f %9s %5d\n",
                    product.getName(), product.getDemand(), product.getSold(), product.getUnmet(),
                    product.getLost(), product.getSubstituteSales(), stock,
                    product.getOutOfStockTime(now), firstOut, product.getDeliveries()));
        }

        text.append(summary());
        text.append("Unmet = wanted product out of stock, Lost = left without a drink,\n");
        text.append("Subst = sold to someone who wanted another drink, Left = stock left\n");
        text.append("(* = restock order on its way), OOS min = minutes out of stock,\n");
        text.append("First out = time of the first stockout, Deliv = restock deliveries\n");
        return text.toString();
    }
}

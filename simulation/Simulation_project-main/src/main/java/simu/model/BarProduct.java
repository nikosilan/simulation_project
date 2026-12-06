package simu.model;

// A product in the bar, for example beer
public class BarProduct {
    private final String name;
    private final int startStock;
    private final int demandWeight;

    private int stock;
    private int demand;
    private int sold;
    private int substituteSales;
    private int unmet;
    private int lost;
    private int deliveries;
    private boolean orderPending;

    private double outOfStockSince = -1;  // -1 = in stock
    private double outOfStockTime;
    private double firstStockout = -1;    // -1 = has not run out

    public BarProduct(String name, int startStock, int demandWeight) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Product name cannot be empty.");
        }
        if (startStock < 0 || demandWeight < 0) {
            throw new IllegalArgumentException("Stock and demand weight of " + name + " cannot be negative.");
        }
        this.name = name;
        this.startStock = startStock;
        this.demandWeight = demandWeight;
        this.stock = startStock;

        if (startStock == 0) {
            outOfStockSince = 0;
            firstStockout = 0;
        }
    }

    public String getName() { return name; }
    public int getStartStock() { return startStock; }
    public int getDemandWeight() { return demandWeight; }
    public int getStock() { return stock; }
    public int getDemand() { return demand; }
    public int getSold() { return sold; }
    public int getSubstituteSales() { return substituteSales; }
    public int getUnmet() { return unmet; }
    public int getLost() { return lost; }
    public int getDeliveries() { return deliveries; }
    public boolean isOrderPending() { return orderPending; }

    public double getFirstStockout() { return firstStockout; }

    public double getOutOfStockTime(double now) {
        if (outOfStockSince >= 0) {
            return outOfStockTime + (now - outOfStockSince);
        }
        return outOfStockTime;
    }

    void addDemand() {
        demand++;
    }

    void sellOne(double now) {
        if (stock == 0) {
            throw new IllegalStateException(name + " is out of stock.");
        }
        stock--;
        sold++;
        if (stock == 0) {
            outOfStockSince = now;
            if (firstStockout < 0) {
                firstStockout = now;
            }
        }
    }

    void addSubstituteSale() { substituteSales++; }
    void addUnmet() { unmet++; }
    void addLost() { lost++; }
    void setOrderPending(boolean pending) { orderPending = pending; }

    void addStock(int amount, double now) {
        orderPending = false;
        stock += amount;
        deliveries++;
        if (outOfStockSince >= 0 && stock > 0) {
            outOfStockTime += now - outOfStockSince;
            outOfStockSince = -1;
        }
    }
}

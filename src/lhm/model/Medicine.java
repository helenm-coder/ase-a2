package lhm.model;

import java.math.BigDecimal;

import lhm.util.Constraints;
import lhm.util.Money;

/** Medicine or tablets. Cost = unit price x quantity of packs. */
public class Medicine extends Service {

    private final String tabletType;
    private final String dosage;
    private final int quantity;
    private final BigDecimal unitPrice;

    public Medicine(String description, String tabletType, String dosage, int quantity, BigDecimal unitPrice) {
        super(description);
        Constraints.inv("BR4", quantity > 0, "Medicine quantity must be positive");
        this.tabletType = tabletType;
        this.dosage = dosage;
        this.quantity = quantity;
        this.unitPrice = nonNegative(unitPrice, "Unit price");
    }

    public String getTabletType() {
        return tabletType;
    }

    public String getDosage() {
        return dosage;
    }

    @Override
    public ServiceType getType() {
        return ServiceType.MEDICINE;
    }

    @Override
    public BigDecimal getCost() {
        return Money.round(unitPrice.multiply(BigDecimal.valueOf(quantity)));
    }
}

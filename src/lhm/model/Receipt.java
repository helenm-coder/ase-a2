package lhm.model;

import java.math.BigDecimal;
import java.time.LocalDate;

import lhm.util.Constraints;
import lhm.util.Money;

/** Proof that a bill has been paid in full. Issued only after a successful payment. */
public final class Receipt {

    private final String receiptNo;
    private final LocalDate date;
    private final BigDecimal amount;

    public Receipt(String receiptNo, LocalDate date, BigDecimal amount) {
        Constraints.inv("BR12", receiptNo != null && !receiptNo.isBlank(), "A receipt must have a number");
        Constraints.inv("BR12", date != null, "A receipt must have a date");
        Constraints.inv("BR12", amount != null && amount.signum() > 0, "A receipt amount must be positive");
        this.receiptNo = receiptNo;
        this.date = date;
        this.amount = Money.round(amount);
    }

    public String getReceiptNo() {
        return receiptNo;
    }

    public LocalDate getDate() {
        return date;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    @Override
    public String toString() {
        return "Receipt[" + receiptNo + ", " + date + ", " + amount + "]";
    }
}

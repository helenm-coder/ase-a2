package lhm.model;

/** State of a bill: OPEN until settled (PAID) or a payment attempt has failed (FAILED). */
public enum BillStatus {
    OPEN,
    PAID,
    FAILED
}

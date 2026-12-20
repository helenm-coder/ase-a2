package lhm.payment;

/**
 * Outcome of a payment attempt.
 * APPROVED: money will be received. REJECTED: the insurer or card issuer said no.
 * FAILED: a technical problem (for example the insurer system is unreachable).
 */
public enum PaymentStatus {
    APPROVED,
    REJECTED,
    FAILED
}

package lhm.payment;

import lhm.model.Bill;

/**
 * The Implementor interface of the Bridge pattern: how a bill is paid.
 *
 * <p>After the A1 review this interface is deliberately slim. A1 also listed
 * verifyCover and applySurcharge here, but a direct client payment has no cover
 * to verify, so those operations now live on {@link InsurerPayment} only.
 *
 * <p>OCL contract:
 * <pre>
 * context PaymentProvider::pay(bill: Bill): PaymentResult
 *   pre:  bill.status = BillStatus::OPEN and bill.subtotal > 0
 *   post: result.status = PaymentStatus::APPROVED implies
 *         result.insurerShare + result.clientShare = bill.subtotal + result.surcharge
 * </pre>
 */
public interface PaymentProvider {

    PaymentResult pay(Bill bill);
}

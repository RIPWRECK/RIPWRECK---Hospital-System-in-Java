package hospital.model;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * One line on a bill.
 *
 * @param type line type
 *
 * @param description description snapshot
 *
 * @param quantity positive quantity
 *
 * @param unitPrice unit price snapshot
 *
 * @param lineTotal computed line total
 */
public record BillLine(BillItemType type, String description, int quantity,
                       BigDecimal unitPrice, BigDecimal lineTotal) {

    /**
     * Creates a line and computes its total.
     *
     * @param type line type
     * @param description description snapshot
     * @param quantity positive quantity
     * @param unitPrice unit price
     * @return the line
     */
    public static BillLine of(BillItemType type, String description, int quantity, BigDecimal unitPrice) {
        BigDecimal total = unitPrice.multiply(BigDecimal.valueOf(quantity))
                .setScale(2, RoundingMode.HALF_UP);
        return new BillLine(type, description, quantity, unitPrice, total);
    }
}

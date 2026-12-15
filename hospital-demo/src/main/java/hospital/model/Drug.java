package hospital.model;

import java.math.BigDecimal;

/**
 * A pharmacy catalogue item.
 *
 * @param drugId drug identifier
 *
 * @param name drug name
 *
 * @param unit dispensing unit
 *
 * @param unitPrice catalogue unit price
 *
 * @param stockQuantity available stock
 */
public record Drug(int drugId, String name, String unit, BigDecimal unitPrice, int stockQuantity) {
}

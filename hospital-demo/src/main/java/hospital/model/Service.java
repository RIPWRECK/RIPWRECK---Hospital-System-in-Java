package hospital.model;

import java.math.BigDecimal;

/**
 * A service catalogue item.
 *
 * @param serviceId service identifier
 *
 * @param code unique service code
 *
 * @param name service name
 *
 * @param category service category
 *
 * @param subCategory optional subcategory
 *
 * @param price catalogue price
 */
public record Service(int serviceId, String code, String name, ServiceCategory category,
                      String subCategory, BigDecimal price) {
}

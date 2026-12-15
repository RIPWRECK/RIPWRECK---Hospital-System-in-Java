package hospital.model;

import java.math.BigDecimal;

/**
 * A service performed during a visit.
 *
 * @param visitServiceId performed-service identifier
 *
 * @param visitId visit identifier
 *
 * @param serviceId service identifier
 *
 * @param serviceCode read-model service code
 *
 * @param serviceName read-model service name
 *
 * @param performedBy staff identifier
 *
 * @param performedByName read-model staff name
 *
 * @param quantity performed quantity
 *
 * @param unitPriceCharged snapshotted unit price
 */
public record VisitService(int visitServiceId, int visitId, int serviceId, String serviceCode,
                           String serviceName, int performedBy, String performedByName,
                           int quantity, BigDecimal unitPriceCharged) {
}

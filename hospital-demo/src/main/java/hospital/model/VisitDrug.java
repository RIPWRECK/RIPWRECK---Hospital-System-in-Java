package hospital.model;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * A drug dispensed during a visit.
 *
 * @param visitDrugId dispense line identifier
 *
 * @param visitId visit identifier
 *
 * @param drugId drug identifier
 *
 * @param drugName read-model drug name
 *
 * @param unit dispensing unit
 *
 * @param quantity dispensed quantity
 *
 * @param unitPriceCharged snapshotted unit price
 *
 * @param dispensedOn dispense date
 */
public record VisitDrug(int visitDrugId, int visitId, int drugId, String drugName, String unit,
                        int quantity, BigDecimal unitPriceCharged, LocalDate dispensedOn) {
}

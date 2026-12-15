package hospital.service;

import hospital.dao.CatalogueDao;
import hospital.dao.ChargeDao;
import hospital.dao.VisitDao;
import hospital.db.Database;
import hospital.error.AppException;
import hospital.error.NotFoundException;
import hospital.error.ValidationException;
import hospital.model.Drug;
import hospital.model.Visit;
import hospital.model.VisitDrug;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

/** Drug dispensing with atomic stock changes. */
public final class PharmacyService {

    private final Database database;
    private final VisitDao visits;
    private final CatalogueDao catalogue;
    private final ChargeDao charges;

    /**
     * Creates a pharmacy service.
     *
     * @param database database
     * @param visits visit DAO
     * @param catalogue catalogue DAO
     * @param charges charge DAO
     */
    public PharmacyService(Database database, VisitDao visits, CatalogueDao catalogue,
                           ChargeDao charges) {
        this.database = database;
        this.visits = visits;
        this.catalogue = catalogue;
        this.charges = charges;
    }

    /**
     * Dispenses a drug to an open, unbilled visit. The drug row is locked, stock is checked and
     * decremented, the unit price is snapshotted, and the visit charge is inserted in one
     * transaction. An insufficient stock request leaves stock unchanged.
     *
     * @param visitId visit identifier
     * @param drugId drug identifier
     * @param quantity quantity
     * @param dispensedOn dispense date
     */
    public void dispense(int visitId, int drugId, int quantity, LocalDate dispensedOn) {
        if (quantity <= 0) {
            throw new ValidationException("Quantity must be greater than zero");
        }
        LocalDate date = dispensedOn == null ? LocalDate.now() : dispensedOn;
        try {
            database.transaction(connection -> {
                Visit visit = visits.lock(connection, visitId)
                        .orElseThrow(() -> new NotFoundException("Visit not found"));
                if (!visit.isOpen() || visit.isBilled()) {
                    throw new ValidationException("The visit is closed and cannot be changed");
                }
                Drug drug = catalogue.lockDrug(connection, drugId)
                        .orElseThrow(() -> new ValidationException("Drug not found"));
                if (drug.stockQuantity() < quantity) {
                    throw new ValidationException("Insufficient stock for " + drug.name());
                }
                if (!catalogue.decrementStock(connection, drugId, quantity)) {
                    throw new ValidationException("Insufficient stock for " + drug.name());
                }
                charges.insertDrug(connection, visitId, drugId, quantity, drug.unitPrice(), date);
                return null;
            });
        } catch (SQLException ex) {
            throw failure("Could not dispense drug", ex);
        }
    }

    /**
     * Lists a visit's dispensed drugs.
     *
     * @param visitId visit identifier
     * @return dispensed drugs
     */
    public List<VisitDrug> dispensed(int visitId) {
        try {
            return database.read(connection -> charges.drugs(connection, visitId));
        } catch (SQLException ex) {
            throw failure("Could not load dispensed drugs", ex);
        }
    }

    /**
     * Lists the drug catalogue.
     *
     * @return drugs
     */
    public List<Drug> catalogue() {
        try {
            return database.read(catalogue::drugs);
        } catch (SQLException ex) {
            throw failure("Could not load drugs", ex);
        }
    }

    private static AppException failure(String message, SQLException ex) {
        return new AppException(500, message, ex);
    }
}

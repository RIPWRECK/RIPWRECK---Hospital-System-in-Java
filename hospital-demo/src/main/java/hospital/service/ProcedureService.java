package hospital.service;

import hospital.dao.CatalogueDao;
import hospital.dao.ChargeDao;
import hospital.dao.StaffDao;
import hospital.dao.VisitDao;
import hospital.db.Database;
import hospital.error.AppException;
import hospital.error.NotFoundException;
import hospital.error.ValidationException;
import hospital.model.HealthcareWorker;
import hospital.model.Service;
import hospital.model.Visit;
import hospital.model.VisitService;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

/** Recording services performed during visits. */
public final class ProcedureService {

    private final Database database;
    private final VisitDao visits;
    private final CatalogueDao catalogue;
    private final ChargeDao charges;
    private final StaffDao staff;

    /**
     * Creates a procedure service.
     *
     * @param database database
     * @param visits visit DAO
     * @param catalogue catalogue DAO
     * @param charges charge DAO
     * @param staff staff DAO
     */
    public ProcedureService(Database database, VisitDao visits, CatalogueDao catalogue,
                            ChargeDao charges, StaffDao staff) {
        this.database = database;
        this.visits = visits;
        this.catalogue = catalogue;
        this.charges = charges;
        this.staff = staff;
    }

    /**
     * Records a service against an open, unbilled visit. The unit price is snapshotted from the
     * catalogue and any staff member may perform the service.
     *
     * @param visitId visit identifier
     * @param serviceId service identifier
     * @param performedBy staff identifier
     * @param quantity quantity
     */
    public void record(int visitId, int serviceId, int performedBy, int quantity) {
        if (quantity <= 0) {
            throw new ValidationException("Quantity must be greater than zero");
        }
        try {
            database.transaction(connection -> {
                Visit visit = visits.lock(connection, visitId)
                        .orElseThrow(() -> new NotFoundException("Visit not found"));
                if (!visit.isOpen() || visit.isBilled()) {
                    throw new ValidationException("The visit is closed and cannot be changed");
                }
                Service service = catalogue.service(connection, serviceId)
                        .orElseThrow(() -> new ValidationException("Service not found"));
                staff.find(connection, performedBy)
                        .orElseThrow(() -> new ValidationException("Staff member not found"));
                charges.insertService(connection, visitId, serviceId, performedBy, quantity,
                        service.price());
                return null;
            });
        } catch (SQLException ex) {
            throw failure("Could not record service", ex);
        }
    }

    /**
     * Lists a visit's performed services.
     *
     * @param visitId visit identifier
     * @return performed services
     */
    public List<VisitService> performed(int visitId) {
        try {
            return database.read(connection -> charges.services(connection, visitId));
        } catch (SQLException ex) {
            throw failure("Could not load performed services", ex);
        }
    }

    /**
     * Lists the service catalogue.
     *
     * @return services
     */
    public List<Service> catalogue() {
        try {
            return database.read(catalogue::services);
        } catch (SQLException ex) {
            throw failure("Could not load services", ex);
        }
    }

    /**
     * Lists staff available to perform services.
     *
     * @return staff
     */
    public List<HealthcareWorker> staff() {
        try {
            return database.read(staff::all);
        } catch (SQLException ex) {
            throw failure("Could not load staff", ex);
        }
    }

    private static AppException failure(String message, SQLException ex) {
        return new AppException(500, message, ex);
    }
}

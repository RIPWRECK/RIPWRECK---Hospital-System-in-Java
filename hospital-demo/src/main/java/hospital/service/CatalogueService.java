package hospital.service;

import hospital.dao.CatalogueDao;
import hospital.dao.WardDao;
import hospital.db.Database;
import hospital.error.AppException;
import hospital.error.NotFoundException;
import hospital.error.ValidationException;
import hospital.model.Bed;
import hospital.model.BedRate;
import hospital.model.ComfortTier;
import hospital.model.Drug;
import hospital.model.Service;
import hospital.model.ServiceCategory;
import hospital.model.SeverityTier;
import hospital.model.Specialty;
import hospital.model.Ward;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Catalogue and billing-setting editing. */
public final class CatalogueService {

    private static final Set<String> SETTINGS = Set.of(
            "EMERGENCY_SURCHARGE_PERCENT", "INSURANCE_COVERAGE_PERCENT");

    private final Database database;
    private final CatalogueDao catalogue;
    private final WardDao wards;

    /**
     * Creates a catalogue service.
     *
     * @param database database
     * @param catalogue catalogue DAO
     * @param wards ward DAO
     */
    public CatalogueService(Database database, CatalogueDao catalogue, WardDao wards) {
        this.database = database;
        this.catalogue = catalogue;
        this.wards = wards;
    }

    /**
     * Lists drugs.
     *
     * @return drugs
     */
    public List<Drug> drugs() {
        try {
            return database.read(catalogue::drugs);
        } catch (SQLException ex) {
            throw failure("Could not load drugs", ex);
        }
    }

    /**
     * Finds a drug.
     *
     * @param drugId identifier
     * @return drug, if present
     */
    public Optional<Drug> drug(int drugId) {
        try {
            return database.read(connection -> catalogue.drug(connection, drugId));
        } catch (SQLException ex) {
            throw failure("Could not load drug", ex);
        }
    }

    /**
     * Adds a drug.
     *
     * @param name name
     * @param unit unit
     * @param unitPrice unit price
     * @param stockQuantity opening stock
     */
    public void addDrug(String name, String unit, BigDecimal unitPrice, int stockQuantity) {
        Drug drug = new Drug(0, text(name, "Drug name"), text(unit, "Unit"),
                money(unitPrice, "Unit price"), nonNegative(stockQuantity, "Stock"));
        try {
            database.transaction(connection -> {
                catalogue.insertDrug(connection, drug);
                return null;
            });
        } catch (SQLException ex) {
            throw failure("Could not add drug; the name may already exist", ex);
        }
    }

    /**
     * Updates a drug.
     *
     * @param drugId identifier
     * @param name name
     * @param unit unit
     * @param unitPrice unit price
     * @param stockQuantity stock
     */
    public void updateDrug(int drugId, String name, String unit, BigDecimal unitPrice,
                           int stockQuantity) {
        Drug drug = new Drug(drugId, text(name, "Drug name"), text(unit, "Unit"),
                money(unitPrice, "Unit price"), nonNegative(stockQuantity, "Stock"));
        try {
            database.transaction(connection -> {
                catalogue.drug(connection, drugId)
                        .orElseThrow(() -> new NotFoundException("Drug not found"));
                catalogue.updateDrug(connection, drug);
                return null;
            });
        } catch (SQLException ex) {
            throw failure("Could not update drug", ex);
        }
    }

    /**
     * Lists services.
     *
     * @return services
     */
    public List<Service> services() {
        try {
            return database.read(catalogue::services);
        } catch (SQLException ex) {
            throw failure("Could not load services", ex);
        }
    }

    /**
     * Finds a service.
     *
     * @param serviceId identifier
     * @return service, if present
     */
    public Optional<Service> service(int serviceId) {
        try {
            return database.read(connection -> catalogue.service(connection, serviceId));
        } catch (SQLException ex) {
            throw failure("Could not load service", ex);
        }
    }

    /**
     * Adds a service.
     *
     * @param code unique code
     * @param name name
     * @param category category
     * @param subCategory optional subcategory
     * @param price price
     */
    public void addService(String code, String name, ServiceCategory category, String subCategory,
                           BigDecimal price) {
        Service service = new Service(0, text(code, "Code"), text(name, "Service name"),
                required(category, "Category"), optional(subCategory), money(price, "Price"));
        try {
            database.transaction(connection -> {
                catalogue.insertService(connection, service);
                return null;
            });
        } catch (SQLException ex) {
            throw failure("Could not add service; the code may already exist", ex);
        }
    }

    /**
     * Updates a service.
     *
     * @param serviceId identifier
     * @param code code
     * @param name name
     * @param category category
     * @param subCategory optional subcategory
     * @param price price
     */
    public void updateService(int serviceId, String code, String name, ServiceCategory category,
                              String subCategory, BigDecimal price) {
        Service service = new Service(serviceId, text(code, "Code"), text(name, "Service name"),
                required(category, "Category"), optional(subCategory), money(price, "Price"));
        try {
            database.transaction(connection -> {
                catalogue.service(connection, serviceId)
                        .orElseThrow(() -> new NotFoundException("Service not found"));
                catalogue.updateService(connection, service);
                return null;
            });
        } catch (SQLException ex) {
            throw failure("Could not update service", ex);
        }
    }

    /**
     * Lists specialties.
     *
     * @return specialties
     */
    public List<Specialty> specialties() {
        try {
            return database.read(catalogue::specialties);
        } catch (SQLException ex) {
            throw failure("Could not load specialties", ex);
        }
    }

    /**
     * Finds a specialty.
     *
     * @param specialtyId identifier
     * @return specialty, if present
     */
    public Optional<Specialty> specialty(int specialtyId) {
        try {
            return database.read(connection -> catalogue.specialty(connection, specialtyId));
        } catch (SQLException ex) {
            throw failure("Could not load specialty", ex);
        }
    }

    /**
     * Adds a specialty.
     *
     * @param name name
     * @param consultationFee fee
     */
    public void addSpecialty(String name, BigDecimal consultationFee) {
        String cleaned = text(name, "Specialty name");
        BigDecimal fee = money(consultationFee, "Consultation fee");
        try {
            database.transaction(connection -> {
                catalogue.insertSpecialty(connection, cleaned, fee);
                return null;
            });
        } catch (SQLException ex) {
            throw failure("Could not add specialty; the name may already exist", ex);
        }
    }

    /**
     * Updates a specialty.
     *
     * @param specialtyId identifier
     * @param name name
     * @param consultationFee fee
     */
    public void updateSpecialty(int specialtyId, String name, BigDecimal consultationFee) {
        Specialty specialty = new Specialty(specialtyId, text(name, "Specialty name"),
                money(consultationFee, "Consultation fee"));
        try {
            database.transaction(connection -> {
                catalogue.specialty(connection, specialtyId)
                        .orElseThrow(() -> new NotFoundException("Specialty not found"));
                catalogue.updateSpecialty(connection, specialty);
                return null;
            });
        } catch (SQLException ex) {
            throw failure("Could not update specialty", ex);
        }
    }

    /**
     * Lists wards.
     *
     * @return wards
     */
    public List<Ward> wards() {
        try {
            return database.read(wards::wards);
        } catch (SQLException ex) {
            throw failure("Could not load wards", ex);
        }
    }

    /**
     * Finds a ward.
     *
     * @param wardId identifier
     * @return ward, if present
     */
    public Optional<Ward> ward(int wardId) {
        try {
            return database.read(connection -> wards.ward(connection, wardId));
        } catch (SQLException ex) {
            throw failure("Could not load ward", ex);
        }
    }

    /**
     * Lists beds with occupancy state.
     *
     * @return beds
     */
    public List<Bed> beds() {
        try {
            return database.read(wards::beds);
        } catch (SQLException ex) {
            throw failure("Could not load beds", ex);
        }
    }

    /**
     * Finds a bed.
     *
     * @param bedId identifier
     * @return bed, if present
     */
    public Optional<Bed> bed(int bedId) {
        try {
            return database.read(connection -> wards.bed(connection, bedId));
        } catch (SQLException ex) {
            throw failure("Could not load bed", ex);
        }
    }

    /**
     * Lists all nine bed rates.
     *
     * @return bed rates
     */
    public List<BedRate> rates() {
        try {
            return database.read(wards::rates);
        } catch (SQLException ex) {
            throw failure("Could not load bed rates", ex);
        }
    }

    /**
     * Adds a ward using an existing comfort/severity rate pair.
     *
     * @param name name
     * @param comfort comfort tier
     * @param severity severity tier
     * @param bedsPerRoom beds per room
     */
    public void addWard(String name, ComfortTier comfort, SeverityTier severity, int bedsPerRoom) {
        String cleaned = text(name, "Ward name");
        ComfortTier comfortTier = required(comfort, "Comfort tier");
        SeverityTier severityTier = required(severity, "Severity tier");
        int beds = positive(bedsPerRoom, "Beds per room");
        try {
            database.transaction(connection -> {
                wards.rate(connection, comfortTier, severityTier)
                        .orElseThrow(() -> new ValidationException("The selected tier pair has no bed rate"));
                wards.insertWard(connection, cleaned, comfortTier, severityTier, beds);
                return null;
            });
        } catch (SQLException ex) {
            throw failure("Could not add ward; the name may already exist", ex);
        }
    }

    /**
     * Updates a ward.
     *
     * @param wardId identifier
     * @param name name
     * @param comfort comfort tier
     * @param severity severity tier
     * @param bedsPerRoom beds per room
     */
    public void updateWard(int wardId, String name, ComfortTier comfort, SeverityTier severity,
                           int bedsPerRoom) {
        String cleaned = text(name, "Ward name");
        ComfortTier comfortTier = required(comfort, "Comfort tier");
        SeverityTier severityTier = required(severity, "Severity tier");
        int beds = positive(bedsPerRoom, "Beds per room");
        try {
            database.transaction(connection -> {
                Ward current = wards.ward(connection, wardId)
                        .orElseThrow(() -> new NotFoundException("Ward not found"));
                wards.rate(connection, comfortTier, severityTier)
                        .orElseThrow(() -> new ValidationException("The selected tier pair has no bed rate"));
                Ward updated = new Ward(wardId, cleaned, comfortTier, severityTier, beds, current.rate());
                wards.updateWard(connection, updated);
                return null;
            });
        } catch (SQLException ex) {
            throw failure("Could not update ward", ex);
        }
    }

    /**
     * Adds a bed to an existing ward.
     *
     * @param wardId ward identifier
     * @param label bed label
     */
    public void addBed(int wardId, String label) {
        String cleaned = text(label, "Bed label");
        try {
            database.transaction(connection -> {
                wards.ward(connection, wardId)
                        .orElseThrow(() -> new ValidationException("Ward not found"));
                wards.insertBed(connection, wardId, cleaned);
                return null;
            });
        } catch (SQLException ex) {
            throw failure("Could not add bed; the label may already exist in that ward", ex);
        }
    }

    /**
     * Updates a bed.
     *
     * @param bedId identifier
     * @param wardId ward identifier
     * @param label bed label
     */
    public void updateBed(int bedId, int wardId, String label) {
        String cleaned = text(label, "Bed label");
        try {
            database.transaction(connection -> {
                wards.bed(connection, bedId)
                        .orElseThrow(() -> new NotFoundException("Bed not found"));
                wards.ward(connection, wardId)
                        .orElseThrow(() -> new ValidationException("Ward not found"));
                wards.updateBed(connection, bedId, wardId, cleaned);
                return null;
            });
        } catch (SQLException ex) {
            throw failure("Could not update bed", ex);
        }
    }

    /**
     * Updates a fixed-tier bed rate.
     *
     * @param comfort comfort tier
     * @param severity severity tier
     * @param dailyRate new nightly rate
     */
    public void updateRate(ComfortTier comfort, SeverityTier severity, BigDecimal dailyRate) {
        ComfortTier comfortTier = required(comfort, "Comfort tier");
        SeverityTier severityTier = required(severity, "Severity tier");
        BigDecimal rate = money(dailyRate, "Daily rate");
        try {
            database.transaction(connection -> {
                wards.rate(connection, comfortTier, severityTier)
                        .orElseThrow(() -> new NotFoundException("Bed rate not found"));
                wards.updateRate(connection, comfortTier, severityTier, rate);
                return null;
            });
        } catch (SQLException ex) {
            throw failure("Could not update bed rate", ex);
        }
    }

    /**
     * Lists billing settings.
     *
     * @return settings
     */
    public Map<String, String> settings() {
        try {
            return database.read(catalogue::settings);
        } catch (SQLException ex) {
            throw failure("Could not load settings", ex);
        }
    }

    /**
     * Updates a billing setting. Keys are restricted to the emergency surcharge and insurance
     * coverage percentages; values must be between 0 and 100.
     *
     * @param key setting key
     * @param value setting value
     */
    public void updateSetting(String key, String value) {
        String cleanedKey = text(key, "Setting");
        if (!SETTINGS.contains(cleanedKey)) {
            throw new ValidationException("Unknown billing setting");
        }
        BigDecimal parsed;
        try {
            parsed = new BigDecimal(text(value, "Setting value"));
        } catch (NumberFormatException ex) {
            throw new ValidationException("Setting value must be a number");
        }
        BigDecimal percent = money(parsed, "Setting value");
        if (percent.compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new ValidationException("Setting value must be between 0 and 100");
        }
        try {
            database.transaction(connection -> {
                catalogue.updateSetting(connection, cleanedKey, percent.toPlainString());
                return null;
            });
        } catch (SQLException ex) {
            throw failure("Could not update setting", ex);
        }
    }

    private static String text(String value, String label) {
        if (value == null || value.trim().isEmpty()) {
            throw new ValidationException(label + " is required");
        }
        return value.trim();
    }

    private static String optional(String value) {
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }

    private static <E> E required(E value, String label) {
        if (value == null) {
            throw new ValidationException(label + " is required");
        }
        return value;
    }

    private static BigDecimal money(BigDecimal value, String label) {
        if (value == null) {
            throw new ValidationException(label + " is required");
        }
        if (value.signum() < 0) {
            throw new ValidationException(label + " cannot be negative");
        }
        try {
            return value.setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException ex) {
            throw new ValidationException(label + " may have at most two decimal places");
        }
    }

    private static int nonNegative(int value, String label) {
        if (value < 0) {
            throw new ValidationException(label + " cannot be negative");
        }
        return value;
    }

    private static int positive(int value, String label) {
        if (value <= 0) {
            throw new ValidationException(label + " must be greater than zero");
        }
        return value;
    }

    private static AppException failure(String message, SQLException ex) {
        if (ex.getSQLState() != null && ex.getSQLState().startsWith("23")) {
            return new ValidationException("The request conflicts with existing data");
        }
        return new AppException(500, message, ex);
    }
}

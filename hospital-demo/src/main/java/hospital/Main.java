package hospital;

import hospital.config.AppConfig;
import hospital.dao.BillingDao;
import hospital.dao.CatalogueDao;
import hospital.dao.ChargeDao;
import hospital.dao.PatientDao;
import hospital.dao.StaffDao;
import hospital.dao.VisitDao;
import hospital.dao.WardDao;
import hospital.db.Database;
import hospital.db.SchemaManager;
import hospital.service.AdmissionService;
import hospital.service.BillingService;
import hospital.service.CatalogueService;
import hospital.service.ClinicalService;
import hospital.service.PharmacyService;
import hospital.service.ProcedureService;
import hospital.service.RegistrationService;
import hospital.service.SummaryService;
import hospital.web.Html;
import hospital.web.Router;
import hospital.web.Server;
import hospital.web.screen.BillingScreen;
import hospital.web.screen.CataloguesScreen;
import hospital.web.screen.ClinicalScreen;
import hospital.web.screen.PharmacyScreen;
import hospital.web.screen.ReceptionScreen;
import hospital.web.screen.ServicesScreen;
import hospital.web.screen.SummaryScreen;
import hospital.web.screen.VisitsScreen;

import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Application entry point. */
public final class Main {

    private static final Logger LOG = Logger.getLogger(Main.class.getName());

    private Main() {
    }

    /**
     * Loads configuration, prepares the database, wires the application, and starts the HTTP
     * server.
     *
     * @param args unused
     */
    public static void main(String[] args) {
        for (Handler handler : Logger.getLogger("").getHandlers()) {
            handler.setFormatter(new java.util.logging.SimpleFormatter());
        }
        try {
            AppConfig config = AppConfig.load();
            LOG.info("Starting hospital demo: " + config);

            Database database = new Database(config);
            new SchemaManager(database, config).apply();

            PatientDao patientDao = new PatientDao();
            StaffDao staffDao = new StaffDao();
            WardDao wardDao = new WardDao();
            VisitDao visitDao = new VisitDao();
            CatalogueDao catalogueDao = new CatalogueDao();
            ChargeDao chargeDao = new ChargeDao();
            BillingDao billingDao = new BillingDao();

            RegistrationService registration = new RegistrationService(database, patientDao, staffDao,
                    catalogueDao);
            BillingService billing = new BillingService(database, visitDao, chargeDao, billingDao,
                    wardDao, catalogueDao);
            AdmissionService admission = new AdmissionService(database, visitDao, wardDao, patientDao,
                    billing);
            ClinicalService clinical = new ClinicalService(database, visitDao, staffDao);
            PharmacyService pharmacy = new PharmacyService(database, visitDao, catalogueDao, chargeDao);
            ProcedureService procedures = new ProcedureService(database, visitDao, catalogueDao,
                    chargeDao, staffDao);
            CatalogueService catalogues = new CatalogueService(database, catalogueDao, wardDao);
            SummaryService summary = new SummaryService(catalogues, billing, registration);

            ReceptionScreen receptionScreen = new ReceptionScreen(registration);
            VisitsScreen visitsScreen = new VisitsScreen(admission, registration, clinical);
            ClinicalScreen clinicalScreen = new ClinicalScreen(admission, clinical);
            PharmacyScreen pharmacyScreen = new PharmacyScreen(admission, pharmacy);
            ServicesScreen servicesScreen = new ServicesScreen(admission, procedures);
            BillingScreen billingScreen = new BillingScreen(admission, billing);
            CataloguesScreen cataloguesScreen = new CataloguesScreen(catalogues);
            SummaryScreen summaryScreen = new SummaryScreen(summary, registration);

            Router router = new Router();
            router.get("/", (exchange, params) -> Html.redirect(exchange, "/summary"));
            router.get("/reception", receptionScreen::get);
            router.post("/reception/patient", receptionScreen::postPatient);
            router.post("/reception/staff", receptionScreen::postStaff);
            router.get("/visits", visitsScreen::get);
            router.post("/visits/open", visitsScreen::postOpen);
            router.post("/visits/admit", visitsScreen::postAdmit);
            router.post("/visits/discharge", visitsScreen::postDischarge);
            router.post("/visits/close", visitsScreen::postClose);
            router.get("/clinical", clinicalScreen::get);
            router.post("/clinical/consultation", clinicalScreen::postConsultation);
            router.post("/clinical/record", clinicalScreen::postRecord);
            router.post("/clinical/assign", clinicalScreen::postAssign);
            router.get("/pharmacy", pharmacyScreen::get);
            router.post("/pharmacy/dispense", pharmacyScreen::postDispense);
            router.get("/services", servicesScreen::get);
            router.post("/services/record", servicesScreen::postRecord);
            router.get("/billing", billingScreen::get);
            router.post("/billing/coverage", billingScreen::postCoverage);
            router.post("/billing/pay", billingScreen::postPay);
            router.get("/catalogues", cataloguesScreen::get);
            router.post("/catalogues/drug", cataloguesScreen::postDrug);
            router.post("/catalogues/service", cataloguesScreen::postService);
            router.post("/catalogues/specialty", cataloguesScreen::postSpecialty);
            router.post("/catalogues/ward", cataloguesScreen::postWard);
            router.post("/catalogues/bed", cataloguesScreen::postBed);
            router.post("/catalogues/bed-rate", cataloguesScreen::postBedRate);
            router.post("/catalogues/setting", cataloguesScreen::postSetting);
            router.get("/summary", summaryScreen::get);
            router.get("/summary/receipt/{paymentId}", summaryScreen::getReceipt);

            Server server = new Server(config, router);
            server.start();
            Runtime.getRuntime().addShutdownHook(new Thread(server::stop, "hospital-shutdown"));
        } catch (Throwable ex) {
            LOG.log(Level.SEVERE, "Startup failed", ex);
            System.exit(1);
        }
    }
}

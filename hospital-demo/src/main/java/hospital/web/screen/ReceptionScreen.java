package hospital.web.screen;

import com.sun.net.httpserver.HttpExchange;
import hospital.error.AppException;
import hospital.model.DoctorType;
import hospital.model.Gender;
import hospital.model.Patient;
import hospital.model.PaymentMethod;
import hospital.model.StaffType;
import hospital.model.Specialty;
import hospital.model.NurseUnit;
import hospital.service.PatientRegistration;
import hospital.service.RegistrationService;
import hospital.service.StaffRegistration;
import hospital.web.Form;
import hospital.web.Html;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Reception screen for patient and staff registration. */
public final class ReceptionScreen {

    private static final int MAX = Integer.MAX_VALUE;

    private final RegistrationService registration;

    /** @param registration registration service */
    public ReceptionScreen(RegistrationService registration) {
        this.registration = registration;
    }

    /**
     * Shows registration forms, search results, and recent patients.
     *
     * @param exchange HTTP exchange
     * @param pathParams path parameters
     * @throws Exception on rendering failure
     */
    public void get(HttpExchange exchange, Map<String, String> pathParams) throws Exception {
        Map<String, String> query = Form.query(exchange);
        String searchQuery = Form.optional(query, "q");
        List<Patient> patients = searchQuery == null
                ? registration.recentPatients(20)
                : registration.searchPatients(searchQuery);
        List<Specialty> specialties = registration.specialties();

        List<List<String>> rows = new ArrayList<>();
        for (Patient patient : patients) {
            rows.add(List.of(
                    Html.esc(patient.patientId()),
                    Html.esc(patient.fullName()),
                    Html.esc(patient.dateOfBirth() + " / " + patient.gender()),
                    Html.esc(patient.phone()),
                    Html.esc(patient.paymentMethod()),
                    Html.esc(patient.registeredOn()),
                    Html.link("/visits?patient=" + Html.urlEncode(patient.patientId()), "Visits")));
        }
        String patientRows = rows.isEmpty()
                ? Html.emptyTable(7, "No patients found")
                : Html.table(List.of("ID", "Name", "Birth / Gender", "Phone", "Payment", "Registered", ""), rows);

        Map<String, String> values = new HashMap<>();
        values.put("searchQuery", Html.esc(searchQuery));
        values.put("patientRows", patientRows);
        values.put("paymentMethodOptions", Html.options(List.of(
                new String[]{"CASH", "Cash"},
                new String[]{"INSURANCE", "Insurance"}), "CASH"));
        values.put("staffTypeOptions", Html.options(List.of(
                new String[]{"DOCTOR", "Doctor"},
                new String[]{"NURSE", "Nurse"},
                new String[]{"LAB_TECHNICIAN", "Lab technician"},
                new String[]{"RADIOGRAPHER", "Radiographer"}), null));
        values.put("doctorTypeOptions", Html.options(List.of(
                new String[]{"", "None"},
                new String[]{"GENERAL", "General doctor"},
                new String[]{"SPECIALIST", "Specialist"},
                new String[]{"DENTIST", "Dentist"},
                new String[]{"OPTICIAN", "Optician"}), null));
        values.put("nurseUnitOptions", Html.options(List.of(
                new String[]{"", "None"},
                new String[]{"GENERAL", "General"},
                new String[]{"ICU", "ICU"}), null));
        List<String[]> specialtyOptions = new ArrayList<>();
        specialtyOptions.add(new String[]{"", "None"});
        for (Specialty specialty : specialties) {
            specialtyOptions.add(new String[]{String.valueOf(specialty.specialtyId()),
                    specialty.name() + " (" + Html.money(specialty.consultationFee()) + ")"});
        }
        values.put("specialtyOptions", Html.options(specialtyOptions, null));
        Html.send(exchange, 200, Html.renderPage("reception", "Reception", "reception", banner(query), values));
    }

    /**
     * Registers a patient and redirects to their visits.
     *
     * @param exchange HTTP exchange
     * @param pathParams path parameters
     * @throws Exception on rendering failure
     */
    public void postPatient(HttpExchange exchange, Map<String, String> pathParams) throws Exception {
        try {
            Map<String, String> form = Form.read(exchange);
            Patient patient = registration.registerPatient(new PatientRegistration(
                    Form.required(form, "firstName"),
                    Form.required(form, "lastName"),
                    Form.date(form, "dateOfBirth"),
                    Form.enumValue(form, "gender", Gender.class),
                    Form.optional(form, "phone"),
                    Form.enumValue(form, "paymentMethod", PaymentMethod.class),
                    Form.optional(form, "insuranceNumber"),
                    Form.optional(form, "insuranceCompany")));
            Html.redirect(exchange, "/visits?patient=" + Html.urlEncode(patient.patientId())
                    + "&msg=" + Html.urlEncode("Patient " + patient.patientId() + " registered"));
        } catch (AppException ex) {
            Html.redirect(exchange, "/reception?err=" + Html.urlEncode(ex.getMessage()));
        }
    }

    /**
     * Registers a staff member.
     *
     * @param exchange HTTP exchange
     * @param pathParams path parameters
     * @throws Exception on rendering failure
     */
    public void postStaff(HttpExchange exchange, Map<String, String> pathParams) throws Exception {
        try {
            Map<String, String> form = Form.read(exchange);
            registration.registerStaff(new StaffRegistration(
                    Form.required(form, "firstName"),
                    Form.required(form, "lastName"),
                    Form.date(form, "dateOfBirth"),
                    Form.enumValue(form, "gender", Gender.class),
                    Form.optional(form, "phone"),
                    Form.enumValue(form, "staffType", StaffType.class),
                    Form.optionalEnum(form, "doctorType", DoctorType.class),
                    Form.optionalInteger(form, "specialtyId", 1, MAX),
                    Form.optionalEnum(form, "nurseUnit", NurseUnit.class),
                    Form.required(form, "licenceNumber"),
                    Form.date(form, "hiredOn")));
            Html.redirect(exchange, "/reception?msg=" + Html.urlEncode("Staff member registered"));
        } catch (AppException ex) {
            Html.redirect(exchange, "/reception?err=" + Html.urlEncode(ex.getMessage()));
        }
    }

    private static String banner(Map<String, String> query) {
        String error = Form.optional(query, "err");
        if (error != null) {
            return Html.banner(error, true);
        }
        return Html.banner(Form.optional(query, "msg"), false);
    }
}

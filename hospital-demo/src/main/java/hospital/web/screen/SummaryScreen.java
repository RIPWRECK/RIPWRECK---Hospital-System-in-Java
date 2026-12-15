package hospital.web.screen;

import com.sun.net.httpserver.HttpExchange;
import hospital.model.Patient;
import hospital.model.ReceiptView;
import hospital.model.Service;
import hospital.model.UnpaidBill;
import hospital.service.RegistrationService;
import hospital.service.SummaryService;
import hospital.web.Form;
import hospital.web.Html;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Summary screen for services, unpaid bills, and receipt lookup. */
public final class SummaryScreen {

    private static final int MAX = Integer.MAX_VALUE;

    private final SummaryService summary;
    private final RegistrationService registration;

    /**
     * Creates a summary screen.
     *
     * @param summary summary service
     * @param registration registration service
     */
    public SummaryScreen(SummaryService summary, RegistrationService registration) {
        this.summary = summary;
        this.registration = registration;
    }

    /**
     * Shows available services, unpaid bills, and patient receipts.
     *
     * @param exchange HTTP exchange
     * @param pathParams path parameters
     * @throws Exception on rendering failure
     */
    public void get(HttpExchange exchange, Map<String, String> pathParams) throws Exception {
        Map<String, String> query = Form.query(exchange);
        String searchQuery = Form.optional(query, "q");
        String patientId = Form.optional(query, "patient");
        List<Patient> patients = searchQuery == null
                ? registration.recentPatients(100) : registration.searchPatients(searchQuery);
        if (patientId != null && patients.stream().noneMatch(p -> p.patientId().equals(patientId))) {
            registration.findPatient(patientId).ifPresent(patients::add);
        }

        List<List<String>> serviceRows = new ArrayList<>();
        for (Service service : summary.availableServices()) {
            serviceRows.add(List.of(
                    Html.esc(service.code()),
                    Html.esc(service.name()),
                    Html.esc(service.category()),
                    Html.esc(service.subCategory()),
                    Html.esc(Html.money(service.price()))));
        }
        String services = serviceRows.isEmpty()
                ? Html.emptyTable(5, "No services")
                : Html.table(List.of("Code", "Name", "Category", "Sub-category", "Price"), serviceRows);

        List<List<String>> unpaidRows = new ArrayList<>();
        for (UnpaidBill bill : summary.unpaidBills()) {
            unpaidRows.add(List.of(
                    Html.esc(bill.patientId() + " — " + bill.patientName()),
                    Html.esc(Html.date(bill.visitDate())),
                    Html.esc(Html.money(bill.total())),
                    Html.esc(Html.money(bill.insuranceCovered())),
                    Html.esc(Html.money(bill.paid())),
                    Html.esc(Html.money(bill.balance())),
                    Html.badge(bill.status().name(), bill.status().name().toLowerCase()),
                    Html.link("/billing?visit=" + bill.visitId(), "Billing")));
        }
        String unpaid = unpaidRows.isEmpty()
                ? Html.emptyTable(8, "No unpaid bills")
                : Html.table(List.of("Patient", "Visit date", "Total", "Coverage", "Paid", "Balance", "Status", ""), unpaidRows);

        List<String[]> patientOptions = new ArrayList<>();
        for (Patient patient : patients) {
            patientOptions.add(new String[]{patient.patientId(),
                    patient.patientId() + " — " + patient.fullName()});
        }

        String selectedPatient = "—";
        String receiptRows = Html.emptyTable(5, "Choose a patient to list receipts");
        if (patientId != null) {
            Patient patient = summary.patient(patientId).orElse(null);
            if (patient != null) {
                selectedPatient = patient.patientId() + " — " + patient.fullName();
            }
            List<ReceiptView> receipts = summary.receiptsForPatient(patientId);
            List<List<String>> rows = new ArrayList<>();
            for (ReceiptView receipt : receipts) {
                rows.add(List.of(
                        Html.esc("#" + receipt.paymentId()),
                        Html.esc(Html.date(receipt.paidOn())),
                        Html.esc(receipt.method()),
                        Html.esc(Html.money(receipt.amount())),
                        Html.link("/summary/receipt/" + receipt.paymentId(), "Print receipt")));
            }
            receiptRows = rows.isEmpty()
                    ? Html.emptyTable(5, "No receipts for this patient")
                    : Html.table(List.of("Receipt", "Date", "Method", "Amount", ""), rows);
        }

        Map<String, String> values = new HashMap<>();
        values.put("serviceRows", services);
        values.put("unpaidRows", unpaid);
        values.put("patientOptions", Html.options(patientOptions, patientId));
        values.put("receiptRows", receiptRows);
        values.put("selectedPatient", Html.esc(selectedPatient));
        values.put("searchQuery", Html.esc(searchQuery));
        Html.send(exchange, 200, Html.renderPage("summary", "Summary", "summary", banner(query), values));
    }

    /**
     * Renders a standalone printable receipt.
     *
     * @param exchange HTTP exchange
     * @param pathParams path parameters containing {@code paymentId}
     * @throws Exception on rendering failure
     */
    public void getReceipt(HttpExchange exchange, Map<String, String> pathParams) throws Exception {
        int paymentId = Form.id(pathParams, "paymentId");
        ReceiptView receipt = summary.receipt(paymentId);
        Map<String, String> values = new HashMap<>();
        values.put("receiptNo", Html.esc("#" + receipt.paymentId()));
        values.put("paidOn", Html.esc(Html.date(receipt.paidOn())));
        values.put("patient", Html.esc(receipt.patientId() + " — " + receipt.patientName()));
        values.put("visit", Html.esc("#" + receipt.visitId() + " — " + Html.date(receipt.visitDate())));
        values.put("method", Html.esc(receipt.method()));
        values.put("amount", Html.esc(Html.money(receipt.amount())));
        values.put("total", Html.esc(Html.money(receipt.total())));
        values.put("covered", Html.esc(Html.money(receipt.insuranceCovered())));
        values.put("cashPaid", Html.esc(Html.money(receipt.paidCash())));
        values.put("insurancePaid", Html.esc(Html.money(receipt.paidInsurance())));
        values.put("balance", Html.esc(Html.money(receipt.balance())));
        Html.send(exchange, 200, Html.render(Html.load("web/pages/receipt.html"), values));
    }

    private static String banner(Map<String, String> query) {
        String error = Form.optional(query, "err");
        if (error != null) {
            return Html.banner(error, true);
        }
        return Html.banner(Form.optional(query, "msg"), false);
    }
}

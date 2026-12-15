package hospital.web.screen;

import com.sun.net.httpserver.HttpExchange;
import hospital.error.AppException;
import hospital.model.BillLine;
import hospital.model.BillSummary;
import hospital.model.Payment;
import hospital.model.PaymentMethod;
import hospital.model.Visit;
import hospital.service.AdmissionService;
import hospital.service.BillingService;
import hospital.web.Form;
import hospital.web.Html;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Billing screen for bills, coverage, and payments. */
public final class BillingScreen {

    private static final int MAX = Integer.MAX_VALUE;
    private static final BigDecimal MAX_MONEY = new BigDecimal("999999999.99");

    private final AdmissionService admission;
    private final BillingService billing;

    /**
     * Creates a billing screen.
     *
     * @param admission admission service
     * @param billing billing service
     */
    public BillingScreen(AdmissionService admission, BillingService billing) {
        this.admission = admission;
        this.billing = billing;
    }

    /**
     * Shows the selected visit's bill, lines, coverage form, and payments.
     *
     * @param exchange HTTP exchange
     * @param pathParams path parameters
     * @throws Exception on rendering failure
     */
    public void get(HttpExchange exchange, Map<String, String> pathParams) throws Exception {
        Map<String, String> query = Form.query(exchange);
        Integer selectedId = Form.optionalInteger(query, "visit", 1, MAX);
        Visit visit = selectedId == null ? null : admission.find(selectedId).orElse(null);
        List<Visit> recent = new ArrayList<>(admission.recentVisits(50));
        if (visit != null && recent.stream().noneMatch(item -> item.visitId() == visit.visitId())) {
            recent.add(0, visit);
        }
        List<String[]> visitOptions = new ArrayList<>();
        for (Visit item : recent) {
            visitOptions.add(new String[]{String.valueOf(item.visitId()),
                    "#" + item.visitId() + " — " + item.patient().fullName() + " ("
                            + item.typeLabel() + ", " + item.status() + ")"});
        }

        Map<String, String> values = new HashMap<>();
        values.put("visitOptions", Html.options(visitOptions,
                selectedId == null ? null : String.valueOf(selectedId)));
        values.put("visitPanel", panel(visit));
        values.put("selectedVisitId", visit == null ? "" : String.valueOf(visit.visitId()));
        values.put("billPanel", "");
        values.put("itemRows", Html.emptyTable(5, "No bill selected"));
        values.put("coverageForm", "");
        values.put("paymentForm", "");
        values.put("paymentMethodOptions", paymentMethodOptions(false));
        values.put("paymentRows", Html.emptyTable(5, "No payments"));

        if (visit != null && visit.isBilled()) {
            BillSummary summary = billing.summary(visit.visitId());
            String billPanel = billPanel(visit, summary);
            List<BillLine> lines = billing.items(visit.visitId());
            List<List<String>> itemRows = new ArrayList<>();
            for (BillLine line : lines) {
                itemRows.add(List.of(
                        Html.esc(line.type()),
                        Html.esc(line.description()),
                        Html.esc(String.valueOf(line.quantity())),
                        Html.esc(Html.money(line.unitPrice())),
                        Html.esc(Html.money(line.lineTotal()))));
            }
            List<Payment> payments = billing.payments(visit.visitId());
            List<List<String>> paymentRows = new ArrayList<>();
            for (Payment payment : payments) {
                paymentRows.add(List.of(
                        Html.esc("#" + payment.paymentId()),
                        Html.esc(payment.paidOn()),
                        Html.esc(payment.method()),
                        Html.esc(Html.money(payment.amount())),
                        Html.link("/summary/receipt/" + payment.paymentId(), "Print receipt")));
            }
            values.put("billPanel", billPanel);
            values.put("itemRows", itemRows.isEmpty()
                    ? Html.emptyTable(5, "No bill lines")
                    : Html.table(List.of("Type", "Description", "Qty", "Unit price", "Line total"), itemRows));
            values.put("paymentRows", paymentRows.isEmpty()
                    ? Html.emptyTable(5, "No payments recorded")
                    : Html.table(List.of("Receipt", "Date", "Method", "Amount", ""), paymentRows));
            values.put("coverageForm", coverageForm(visit, summary));
            values.put("paymentForm", paymentForm(visit, summary));
            values.put("paymentMethodOptions", paymentMethodOptions(visit.patient().isInsured()));
        } else if (visit != null) {
            values.put("billPanel", "<div class=\"card-panel\"><p>The bill is generated automatically when "
                    + "the visit is closed or discharged.</p><p class=\"links\">"
                    + Html.link("/visits?visit=" + visit.visitId(), "Go to Visits") + " "
                    + Html.link("/clinical?visit=" + visit.visitId(), "Clinical") + " "
                    + Html.link("/pharmacy?visit=" + visit.visitId(), "Pharmacy") + " "
                    + Html.link("/services?visit=" + visit.visitId(), "Services") + "</p></div>");
        } else {
            values.put("billPanel", "<p class=\"muted\">Choose a visit above to view its bill.</p>");
        }
        Html.send(exchange, 200, Html.renderPage("billing", "Billing", "billing", banner(query), values));
    }

    /**
     * Updates insurance coverage before the first payment.
     *
     * @param exchange HTTP exchange
     * @param pathParams path parameters
     * @throws Exception on rendering failure
     */
    public void postCoverage(HttpExchange exchange, Map<String, String> pathParams) throws Exception {
        String target = "/billing";
        try {
            Map<String, String> form = Form.read(exchange);
            int visitId = Form.id(form, "visitId");
            target = "/billing?visit=" + visitId;
            billing.setCoverage(visitId, Form.decimal(form, "insuranceCovered", BigDecimal.ZERO, MAX_MONEY));
            Html.redirect(exchange, target + "&msg=" + Html.urlEncode("Insurance coverage updated"));
        } catch (AppException ex) {
            redirectError(exchange, target, ex.getMessage());
        }
    }

    /**
     * Records a cash or insurance payment.
     *
     * @param exchange HTTP exchange
     * @param pathParams path parameters
     * @throws Exception on rendering failure
     */
    public void postPay(HttpExchange exchange, Map<String, String> pathParams) throws Exception {
        String target = "/billing";
        try {
            Map<String, String> form = Form.read(exchange);
            int visitId = Form.id(form, "visitId");
            target = "/billing?visit=" + visitId;
            int receipt = billing.pay(visitId,
                    Form.decimal(form, "amount", new BigDecimal("0.01"), MAX_MONEY),
                    Form.enumValue(form, "method", PaymentMethod.class),
                    Form.optionalDate(form, "paidOn"));
            Html.redirect(exchange, target + "&msg=" + Html.urlEncode("Payment recorded; receipt #" + receipt));
        } catch (AppException ex) {
            redirectError(exchange, target, ex.getMessage());
        }
    }

    private static String panel(Visit visit) {
        if (visit == null) {
            return "<p class=\"muted\">Choose a visit above to view billing.</p>";
        }
        return "<div class=\"card-panel\"><h3>Visit #" + visit.visitId() + " — "
                + Html.esc(visit.typeLabel()) + "</h3><dl class=\"details\">"
                + "<dt>Patient</dt><dd>" + Html.esc(visit.patient().patientId() + " — "
                + visit.patient().fullName()) + "</dd>"
                + "<dt>Payment type</dt><dd>" + Html.esc(visit.patient().paymentMethod()) + "</dd>"
                + "<dt>Status</dt><dd>" + Html.badge(visit.status().name(),
                visit.status().name().toLowerCase()) + "</dd>"
                + "<dt>Visit date</dt><dd>" + Html.esc(Html.date(visit.visitDate())) + "</dd>"
                + "<dt>Discharged</dt><dd>" + Html.esc(Html.date(visit.dischargedOn())) + "</dd>"
                + "</dl><p class=\"links\">" + Html.link("/visits?visit=" + visit.visitId(), "Visits")
                + " " + Html.link("/clinical?visit=" + visit.visitId(), "Clinical")
                + " " + Html.link("/pharmacy?visit=" + visit.visitId(), "Pharmacy")
                + " " + Html.link("/services?visit=" + visit.visitId(), "Services") + "</p></div>";
    }

    private static String billPanel(Visit visit, BillSummary summary) {
        return "<div class=\"card-panel\"><h3>Bill #" + visit.visitId() + " "
                + Html.badge(summary.status().name(), summary.status().name().toLowerCase()) + "</h3>"
                + "<dl class=\"details\">"
                + row("Subtotal", summary.subtotal()) + row("Surcharge", summary.surcharge())
                + row("Total", summary.total()) + row("Insurance coverage", summary.insuranceCovered())
                + row("Patient share", summary.patientShare()) + row("Insurer share", summary.insurerShare())
                + row("Cash paid", summary.paidCash()) + row("Insurance paid", summary.paidInsurance())
                + row("Patient balance", summary.patientRemaining())
                + row("Insurer balance", summary.insurerRemaining())
                + row("Overall balance", summary.balance())
                + "</dl></div>";
    }

    private static String row(String label, BigDecimal value) {
        return "<dt>" + Html.esc(label) + "</dt><dd>" + Html.esc(Html.money(value)) + "</dd>";
    }

    private static String coverageForm(Visit visit, BillSummary summary) {
        if (!visit.patient().isInsured()) {
            return "<p class=\"muted\">Cash patients have no insurance coverage.</p>";
        }
        if (summary.paidCash().add(summary.paidInsurance()).signum() > 0) {
            return "<p class=\"muted\">Coverage is locked after the first payment.</p>";
        }
        return "<form method=\"post\" action=\"/billing/coverage\">"
                + "<input type=\"hidden\" name=\"visitId\" value=\"" + visit.visitId() + "\">"
                + "<label>Insurance coverage<input type=\"number\" name=\"insuranceCovered\" min=\"0\" "
                + "max=\"" + summary.total().toPlainString() + "\" step=\"0.01\" required value=\""
                + summary.insuranceCovered().toPlainString() + "\"></label>"
                + "<button type=\"submit\">Update coverage</button></form>";
    }

    private static String paymentForm(Visit visit, BillSummary summary) {
        if (summary.balance().signum() <= 0) {
            return "<p class=\"muted\">This bill is paid in full.</p>";
        }
        return "<form method=\"post\" action=\"/billing/pay\">"
                + "<input type=\"hidden\" name=\"visitId\" value=\"" + visit.visitId() + "\">"
                + "<label>Method<select name=\"method\">"
                + paymentMethodOptions(visit.patient().isInsured()) + "</select></label>"
                + "<label>Amount<input type=\"number\" name=\"amount\" min=\"0.01\" step=\"0.01\" required></label>"
                + "<label>Date<input type=\"date\" name=\"paidOn\" required></label>"
                + "<button type=\"submit\">Record payment</button></form>";
    }

    private static String paymentMethodOptions(boolean insured) {
        List<String[]> options = new ArrayList<>();
        options.add(new String[]{"CASH", "Cash"});
        if (insured) {
            options.add(new String[]{"INSURANCE", "Insurance"});
        }
        return Html.options(options, "CASH");
    }

    private static String banner(Map<String, String> query) {
        String error = Form.optional(query, "err");
        if (error != null) {
            return Html.banner(error, true);
        }
        return Html.banner(Form.optional(query, "msg"), false);
    }

    private static void redirectError(HttpExchange exchange, String target, String message) throws Exception {
        String separator = target.contains("?") ? "&" : "?";
        Html.redirect(exchange, target + separator + "err=" + Html.urlEncode(message));
    }
}

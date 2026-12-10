package pos.controller;

import jakarta.servlet.http.HttpServletResponse;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import pos.config.PosTime;
import pos.service.SalesReportService;

@Controller
public class SalesReportController {
    private final SalesReportService reports;

    public SalesReportController(SalesReportService reports) {
        this.reports = reports;
    }

    @GetMapping("/reports")
    public String summary(@RequestParam(required = false) String from, @RequestParam(required = false) String to,
                          @RequestParam(defaultValue = "0") int dailyPage,
                          @RequestParam(defaultValue = "0") int productPage, Model model, HttpServletResponse response) {
        return show(from, to, false, dailyPage, productPage, model, response);
    }

    @GetMapping("/reports/invoices")
    public String invoices(@RequestParam(required = false) String from, @RequestParam(required = false) String to,
                           @RequestParam(defaultValue = "0") int page, Model model, HttpServletResponse response) {
        return show(from, to, true, page, 0, model, response);
    }

    private String show(String from, String to, boolean reconcile, int page, int productPage, Model model,
                        HttpServletResponse response) {
        if (from == null && to == null) {
            from = LocalDate.now(PosTime.BUSINESS_ZONE).toString();
            to = from;
        }
        model.addAttribute("canCashier", false);
        model.addAttribute("canManager", true);
        model.addAttribute("canAdmin", false);
        model.addAttribute("reconcile", reconcile);
        model.addAttribute("from", from);
        model.addAttribute("to", to);
        try {
            LocalDate start = parseDate(from);
            LocalDate end = parseDate(to);
            if (start.isAfter(end)) {
                return invalid(model, response, "Ngày bắt đầu phải bằng hoặc trước ngày kết thúc.");
            }
            if (reconcile) {
                var result = reports.reconcile(start, end, page);
                model.addAttribute("reconciliation", result);
                model.addAttribute("totals", result.totals());
            } else {
                var summary = page == 0 ? reports.summary(start, end) : reports.summary(start, end, page);
                model.addAttribute("totals", summary.totals());
                model.addAttribute("summary", summary);
                model.addAttribute("products", reports.products(start, end, productPage));
            }
        } catch (DateTimeParseException exception) {
            return invalid(model, response, "Vui lòng nhập đủ hai ngày hợp lệ.");
        }
        return "pos/sales-report";
    }

    private LocalDate parseDate(String value) {
        if (value == null || !value.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}") || value.startsWith("0000")) {
            throw new DateTimeParseException("Invalid report date", value == null ? "" : value, 0);
        }
        LocalDate parsed = LocalDate.parse(value);
        if (parsed.getYear() < 1000 || parsed.getYear() > 9998) {
            throw new DateTimeParseException("Report date out of supported range", value, 0);
        }
        return parsed;
    }

    private String invalid(Model model, HttpServletResponse response, String message) {
        response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
        model.addAttribute("error", message);
        return "pos/sales-report";
    }
}

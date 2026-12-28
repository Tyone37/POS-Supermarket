package pos.Sprint3_Toan_Unittest;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import pos.config.PosTime;
import pos.config.SecurityConfig;
import pos.controller.SalesReportController;
import pos.controller.UiViewAdvice;
import pos.dto.SalesReport;
import pos.entity.Account;
import pos.repository.AccountRepository;
import pos.service.CustomUserDetailsService;
import pos.service.SalesReportService;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.stringContainsInOrder;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = SalesReportController.class,
        excludeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = UiViewAdvice.class))
@Import({SecurityConfig.class, CustomUserDetailsService.class, PosTime.class})
class SalesReportViewTest {
    private static final LocalDate FROM = LocalDate.of(2026, 12, 8);
    private static final LocalDate TO = FROM.plusDays(1);

    @Autowired private MockMvc mvc;
    @MockitoBean private AccountRepository accounts;
    @MockitoBean private SalesReportService reports;

    @BeforeEach
    void setup() {
        for (String role : List.of("MANAGER", "CASHIER", "ADMIN")) {
            when(accounts.findByUsername(role)).thenReturn(Optional.of(
                    new Account(7L, role, "unused", "Người dùng", role, "ACTIVE", Set.of())));
        }
    }

    @ParameterizedTest
    @CsvSource({"2026-12-09,2026-12-08", "2026-02-30,2026-12-09", "2026-12-08,''"})
    void scrum53InvalidPeriodDoesNotRunAReport(String from, String to) throws Exception {
        mvc.perform(request("/reports", "MANAGER").param("from", from).param("to", to))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(not(containsString("id=\"report-revenue\""))));
        verifyNoInteractions(reports);
    }

    @Test
    void scrum53EmptyPeriodDisplaysZerosAndAnEmptyState() throws Exception {
        var daily = new SalesReport.DailyBreakdown(List.of(new SalesReport.DailySales(FROM, BigDecimal.ZERO, 0)), 0, 1);
        when(reports.summary(FROM, FROM)).thenReturn(new SalesReport.Summary(
                new SalesReport.Totals(BigDecimal.ZERO, 0, BigDecimal.ZERO), List.of(), BigDecimal.ZERO, false, daily));
        when(reports.products(FROM, FROM, 0)).thenReturn(new SalesReport.ProductRanking(List.of(), 0, 1, false));

        mvc.perform(request("/reports", "MANAGER").param("from", FROM.toString()).param("to", FROM.toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Không có hóa đơn hoàn tất trong kỳ")))
                .andExpect(content().string(containsString("Không có sản phẩm bán trong kỳ.")))
                .andExpect(content().string(containsString("id=\"top-products\"")))
                .andExpect(content().string(containsString("id=\"report-count\">0")))
                .andExpect(content().string(stringContainsInOrder("id=\"daily-revenue\"",
                        "<time datetime=\"2026-12-08\">08/12/2026</time>", ">0 ₫</td>")));
    }

    @Test
    void scrum54And55DisplayAllThreeMetricsAndPreserveThePeriod() throws Exception {
        var daily = new SalesReport.DailyBreakdown(List.of(new SalesReport.DailySales(FROM, BigDecimal.ZERO, 0),
                new SalesReport.DailySales(TO, new BigDecimal("90000.00"), 2)), 0, 1);
        when(reports.summary(FROM, TO)).thenReturn(new SalesReport.Summary(totals(),
                List.of(new SalesReport.ChartPoint(FROM, FROM, BigDecimal.ZERO, 0, 0),
                        new SalesReport.ChartPoint(TO, TO, new BigDecimal("90000.00"), 2, 100)),
                new BigDecimal("90000.00"), false, daily));
        when(reports.products(FROM, TO, 0)).thenReturn(new SalesReport.ProductRanking(List.of(), 0, 1, false));

        mvc.perform(period("/reports", "MANAGER"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(
                        "id=\"report-from\" name=\"from\" type=\"date\" value=\"2026-12-08\" min=\"1000-01-01\" max=\"9998-12-31\" required")))
                .andExpect(content().string(containsString(
                        "id=\"report-to\" name=\"to\" type=\"date\" value=\"2026-12-09\" min=\"1000-01-01\" max=\"9998-12-31\" required")))
                .andExpect(content().string(containsString("id=\"report-revenue\">90.000")))
                .andExpect(content().string(containsString("id=\"report-count\">2")))
                .andExpect(content().string(containsString("id=\"report-average\">45.000")))
                .andExpect(content().string(containsString("/reports/invoices?from=2026-12-08&amp;to=2026-12-09")))
                .andExpect(content().string(containsString("Doanh thu theo ngày")))
                .andExpect(content().string(containsString("data-period=\"08/12/2026\"")))
                .andExpect(content().string(containsString("href=\"/reports/invoices?from=2026-12-09&amp;to=2026-12-09\">2 hóa đơn</a>")))
                .andExpect(content().string(containsString("data-invoices-url=\"/reports/invoices?from=2026-12-09&amp;to=2026-12-09\"")))
                .andExpect(content().string(containsString("--bar-height: 100%")))
                .andExpect(content().string(containsString("/js/revenue-chart.js")));
    }

    @Test
    void scrum57RendersDailyRowsChronologicallyIncludingZeroRevenue() throws Exception {
        dailyReport();

        mvc.perform(dailyRequest())
                .andExpect(status().isOk())
                .andExpect(content().string(stringContainsInOrder("id=\"daily-revenue\"",
                        "<time datetime=\"2027-01-02\">02/01/2027</time>", ">0 ₫</td>",
                        "<time datetime=\"2027-01-03\">03/01/2027</time>", ">5.000,50 ₫</td>")));
    }

    @Test
    void scrum57ChangingDailyPageKeepsWholePeriodTotalsVisible() throws Exception {
        dailyReport();

        mvc.perform(dailyRequest())
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"report-revenue\">90.000")));
    }

    private void dailyReport() {
        var end = FROM.plusDays(51);
        var firstOnPage = FROM.plusDays(25);
        var daily = new SalesReport.DailyBreakdown(List.of(
                new SalesReport.DailySales(firstOnPage, BigDecimal.ZERO, 0),
                new SalesReport.DailySales(firstOnPage.plusDays(1), new BigDecimal("5000.50"), 1)), 1, 3);
        when(reports.summary(FROM, end, 1)).thenReturn(new SalesReport.Summary(totals(),
                List.of(new SalesReport.ChartPoint(FROM, end, new BigDecimal("90000.00"), 2, 100)),
                new BigDecimal("90000.00"), true, daily));
        var products = List.of(new SalesReport.ProductRow(37L, "Gạo", BigDecimal.ONE, new BigDecimal("5000.50")));
        when(reports.products(FROM, end, 2)).thenReturn(new SalesReport.ProductRanking(products, 2, 51, true));
    }

    private MockHttpServletRequestBuilder dailyRequest() {
        return request("/reports", "MANAGER").param("from", FROM.toString())
                .param("to", FROM.plusDays(51).toString()).param("dailyPage", "1").param("productPage", "2");
    }

    @Test
    void scrum57DailyPaginationPreservesThePeriodAndIndependentProductPage() throws Exception {
        dailyReport();

        mvc.perform(dailyRequest())
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Trang 2 / 3")))
                .andExpect(content().string(containsString("dailyPage=0&amp;productPage=2#daily-revenue")))
                .andExpect(content().string(containsString("dailyPage=2&amp;productPage=2#daily-revenue")))
                .andExpect(content().string(containsString("dailyPage=1&amp;productPage=1#top-products")))
                .andExpect(content().string(containsString("dailyPage=1&amp;productPage=3#top-products")));
    }

    @Test
    void scrum56ManagerSeesEscapedSnapshotsFractionalQuantityAndNetRevenue() throws Exception {
        productReport();

        mvc.perform(period("/reports", "MANAGER").param("productPage", "1"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Sản phẩm bán chạy")))
                .andExpect(content().string(containsString("class=\"number\">26</td>")))
                .andExpect(content().string(containsString("Gạo &amp; đậu")))
                .andExpect(content().string(containsString("class=\"number\">3.5</td>")))
                .andExpect(content().string(containsString("23.123,45 ₫")));
    }

    private void productReport() {
        var rows = List.of(new SalesReport.ProductRow(37L, "Gạo & đậu", new BigDecimal("3.500"),
                new BigDecimal("23123.45")));
        when(reports.summary(FROM, TO)).thenReturn(new SalesReport.Summary(totals(),
                List.of(new SalesReport.ChartPoint(FROM, TO, new BigDecimal("90000.00"), 2, 100)),
                new BigDecimal("90000.00"), false));
        when(reports.products(FROM, TO, 1)).thenReturn(new SalesReport.ProductRanking(rows, 1, 26, true));
    }

    @Test
    void scrum56ProductPaginationPreservesTheSelectedPeriod() throws Exception {
        productReport();

        mvc.perform(period("/reports", "MANAGER").param("productPage", "1"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(
                        "/reports?from=2026-12-08&amp;to=2026-12-09&amp;dailyPage=0&amp;productPage=0#top-products")))
                .andExpect(content().string(containsString(
                        "/reports?from=2026-12-08&amp;to=2026-12-09&amp;dailyPage=0&amp;productPage=2#top-products")));
    }

    @ParameterizedTest
    @CsvSource({"CASHIER", "ADMIN"})
    void scrum56ProductPagesRequireManager(String role) throws Exception {
        mvc.perform(period("/reports", role).param("productPage", "1")).andExpect(status().isForbidden());
        verifyNoInteractions(reports);
    }

    @Test
    void scrum58DisplaysInvoiceSnapshotsFromMultipleShiftsAndLinksToDetails() throws Exception {
        var time = Timestamp.from(Instant.parse("2026-12-07T17:00:00Z"));
        var rows = List.of(
                new SalesReport.InvoiceRow(12L, "HD-12", time, "Thu ngân 1", "CA-01", new BigDecimal("30000.00")),
                new SalesReport.InvoiceRow(13L, "HD-13", time, "Thu ngân 2", "CA-02", new BigDecimal("60000.00")));
        when(reports.reconcile(FROM, TO, 0)).thenReturn(new SalesReport.Reconciliation(totals(), rows, 0, false));

        mvc.perform(period("/reports/invoices", "MANAGER"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(
                        "id=\"report-from\" name=\"from\" type=\"date\" value=\"2026-12-08\" min=\"1000-01-01\" max=\"9998-12-31\" required")))
                .andExpect(content().string(containsString(
                        "id=\"report-to\" name=\"to\" type=\"date\" value=\"2026-12-09\" min=\"1000-01-01\" max=\"9998-12-31\" required")))
                .andExpect(content().string(containsString("href=\"/invoices/12\">HD-12")))
                .andExpect(content().string(containsString("href=\"/invoices/13\">HD-13")))
                .andExpect(content().string(containsString("08/12/2026 00:00:00")))
                .andExpect(content().string(containsString("Thu ngân 1")))
                .andExpect(content().string(containsString("CA-01")))
                .andExpect(content().string(containsString("CA-02")))
                .andExpect(content().string(containsString("id=\"report-revenue\">90.000")))
                .andExpect(content().string(containsString("/reports?from=2026-12-08&amp;to=2026-12-09")));
    }

    @ParameterizedTest
    @CsvSource({"/reports,CASHIER", "/reports,ADMIN", "/reports/invoices,CASHIER", "/reports/invoices,ADMIN"})
    void scrum58DirectAccessRequiresManager(String path, String role) throws Exception {
        mvc.perform(period(path, role)).andExpect(status().isForbidden());
        verifyNoInteractions(reports);
    }

    @Test
    void scrum58AnonymousAccessRequiresLogin() throws Exception {
        mvc.perform(get("/reports/invoices")).andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
        verifyNoInteractions(reports);
    }

    private MockHttpServletRequestBuilder period(String path, String role) {
        return request(path, role).param("from", FROM.toString()).param("to", TO.toString());
    }

    private MockHttpServletRequestBuilder request(String path, String role) {
        return get(path).with(user(role).roles(role))
                .flashAttr("uiDisplayName", "Người dùng").flashAttr("uiInitials", "ND");
    }

    private SalesReport.Totals totals() {
        return new SalesReport.Totals(new BigDecimal("90000.00"), 2, new BigDecimal("45000.00"));
    }
}

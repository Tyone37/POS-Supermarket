package pos.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
import pos.config.PosTime;
import pos.config.SecurityConfig;
import pos.dto.SalesReport;
import pos.entity.Account;
import pos.repository.AccountRepository;
import pos.service.CustomUserDetailsService;
import pos.service.DashboardService;

@WebMvcTest(controllers = WorkspaceOverviewController.class, excludeFilters = @ComponentScan.Filter(
        type = FilterType.ASSIGNABLE_TYPE, classes = UiViewAdvice.class))
@Import({SecurityConfig.class, CustomUserDetailsService.class, PosTime.class})
class WorkspaceOverviewViewTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 9);
    private static final BigDecimal AMOUNT = new BigDecimal("54000.50");

    @Autowired private MockMvc mvc;
    @MockitoBean private AccountRepository accounts;
    @MockitoBean private DashboardService dashboard;

    @BeforeEach
    void setup() {
        for (String role : List.of("MANAGER", "CASHIER", "ADMIN")) {
            when(accounts.findByUsername(role)).thenReturn(Optional.of(
                    new Account(7L, role, "unused", "Người dùng", role, "ACTIVE", Set.of())));
        }
    }

    @Test
    void managerDashboardShowsDatabaseBackedMetricsAndNavigation() throws Exception {
        var totals = new SalesReport.Totals(AMOUNT, 1, AMOUNT);
        var week = new SalesReport.Summary(totals,
                List.of(new SalesReport.ChartPoint(TODAY, TODAY, AMOUNT, 1, 100)), AMOUNT, false);
        var recent = new SalesReport.InvoiceRow(15L, "HD-15",
                Timestamp.from(Instant.parse("2026-12-09T06:00:00Z")), "Thu ngân A", "CA-01", AMOUNT);
        when(dashboard.overview()).thenReturn(new DashboardService.Overview(TODAY.minusDays(6), TODAY,
                totals, week, 2, List.of(recent),
                List.of(new SalesReport.ProductRow(3L, "Sữa tươi", BigDecimal.ONE, AMOUNT)),
                List.of(new DashboardService.StockItem("Bánh quy", BigDecimal.TWO, "CAI"))));

        mvc.perform(get("/dashboard").with(user("MANAGER").roles("MANAGER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("54.000,50")))
                .andExpect(content().string(containsString("Doanh thu 7 ngày gần nhất")))
                .andExpect(content().string(containsString("/reports/invoices?from=2026-12-09&amp;to=2026-12-09")))
                .andExpect(content().string(containsString("href=\"/invoices/15\"")))
                .andExpect(content().string(containsString("Sữa tươi")))
                .andExpect(content().string(containsString("Bánh quy")))
                .andExpect(content().string(not(containsString("data-future"))));
    }

    @Test
    void dashboardHasAnEmptyStateWithoutChartScript() throws Exception {
        var totals = new SalesReport.Totals(BigDecimal.ZERO, 0, BigDecimal.ZERO);
        when(dashboard.overview()).thenReturn(new DashboardService.Overview(TODAY.minusDays(6), TODAY, totals,
                new SalesReport.Summary(totals, List.of(), BigDecimal.ZERO, false), 0, List.of(), List.of(), List.of()));

        mvc.perform(get("/dashboard").with(user("MANAGER").roles("MANAGER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Chưa có doanh thu trong 7 ngày gần nhất")))
                .andExpect(content().string(not(containsString("revenue-chart.js"))));
    }

    @Test
    void adminCanReadPermissionMatrixAndItsNavigation() throws Exception {
        mvc.perform(get("/permissions").with(user("ADMIN").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Phân quyền theo vai trò")))
                .andExpect(content().string(containsString("Duyệt, từ chối và đối soát phiếu trả/đổi")))
                .andExpect(content().string(containsString("Không có quyền")))
                .andExpect(content().string(containsString("data-page=\"permissions\" href=\"/permissions\"")))
                .andExpect(content().string(not(containsString("data-future"))));
        verifyNoInteractions(dashboard);
    }

    @ParameterizedTest
    @CsvSource({"/dashboard,CASHIER", "/dashboard,ADMIN", "/permissions,CASHIER", "/permissions,MANAGER"})
    void onlyTheDesignatedRoleCanOpenEachPage(String path, String role) throws Exception {
        mvc.perform(get(path).with(user(role).roles(role))).andExpect(status().isForbidden());
        verifyNoInteractions(dashboard);
    }

    @Test
    void anonymousRequestsMustSignIn() throws Exception {
        mvc.perform(get("/dashboard")).andExpect(redirectedUrlPattern("**/login"));
        mvc.perform(get("/permissions")).andExpect(redirectedUrlPattern("**/login"));
        verifyNoInteractions(dashboard);
    }
}

package pos.automation;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import pos.config.PosTime;
import pos.config.SecurityConfig;
import pos.controller.UiViewAdvice;
import pos.dto.SalesReport;
import pos.entity.Account;
import pos.repository.AccountRepository;
import pos.repository.InvoiceSearchRepository;
import pos.repository.ManagerOrderRepository;
import pos.repository.PosRepository;
import pos.repository.ReturnRepository;
import pos.repository.SalesReportRepository;
import pos.repository.ShiftHistoryRepository;
import pos.service.DashboardService;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.when;

/**
 * Lớp hỗ trợ dùng chung cho các bộ kiểm thử tự động Sprint 3 (Báo cáo doanh thu).
 * Khởi chạy Spring Boot cổng ngẫu nhiên cùng Selenium ChromeDriver.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.autoconfigure.exclude=org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration,"
                + "org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration"
})
abstract class Sprint3ReportSupport {
    static final String PASSWORD = "sprint3-report-test";
    private static final String HASH = new SecurityConfig().passwordEncoder().encode(PASSWORD);

    @LocalServerPort
    int port;

    @MockitoBean SalesReportRepository reports;
    @MockitoBean PosRepository posRepository;
    @MockitoBean AccountRepository accounts;
    @MockitoBean InvoiceSearchRepository invoiceSearch;
    @MockitoBean ShiftHistoryRepository shiftHistory;
    @MockitoBean ReturnRepository returnRepository;
    @MockitoBean ManagerOrderRepository managerOrders;
    @MockitoBean DashboardService dashboardService;
    @MockitoBean UiViewAdvice uiViewAdvice;

    static ChromeDriver driver;
    WebDriverWait wait;

    @BeforeEach
    void setUpBrowserAndFixtures() {
        if (driver == null) {
            ChromeOptions options = new ChromeOptions();
            options.addArguments("--window-size=1440,1000");
            if (Boolean.parseBoolean(System.getProperty("automation.headless", "false"))) {
                options.addArguments("--headless=new");
            }
            driver = new ChromeDriver(options);
        } else {
            driver.manage().deleteAllCookies();
        }
        wait = new WebDriverWait(driver, Duration.ofSeconds(10));
        wait.ignoring(StaleElementReferenceException.class);

        String[] roles = {"CASHIER", "MANAGER", "ADMIN"};
        for (int i = 0; i < roles.length; i++) {
            long id = i + 1L;
            String role = roles[i];
            String username = role.toLowerCase(Locale.ROOT);
            when(accounts.findByUsername(username)).thenReturn(Optional.of(
                    new Account(id, username, HASH, "Tài khoản " + role, role, "ACTIVE", Set.of())));
            Map<String, Object> row = Map.of("id", id, "role_code", role, "status", "ACTIVE");
            when(posRepository.account(username, true)).thenReturn(Optional.of(row));
            when(posRepository.account(username, false)).thenReturn(Optional.of(row));
        }
        when(posRepository.employee(1L)).thenReturn(Optional.of(Map.of("id", 11L)));

        LocalDate today = LocalDate.now(PosTime.BUSINESS_ZONE);
        SalesReport.Totals zeroTotals = new SalesReport.Totals(BigDecimal.ZERO, 0L, BigDecimal.ZERO);
        SalesReport.Summary emptySummary = new SalesReport.Summary(zeroTotals, List.of(), BigDecimal.ZERO, false);
        when(dashboardService.overview()).thenReturn(new DashboardService.Overview(
                today.minusDays(6), today, zeroTotals, emptySummary, 0L, List.of(), List.of(), List.of()));

        when(reports.dailySales(any())).thenReturn(List.of());
        when(reports.aggregate(any())).thenReturn(new SalesReportRepository.Aggregate(BigDecimal.ZERO, 0L));
        when(reports.countProducts(any())).thenReturn(0L);
        when(reports.topProducts(any(), anyInt(), anyInt())).thenReturn(List.of());
        when(reports.invoices(any(), anyInt(), anyInt())).thenReturn(List.of());
    }

    @AfterAll
    static void closeBrowser() {
        if (driver != null) {
            try {
                driver.quit();
            } finally {
                driver = null;
            }
        }
    }

    void login(String username) {
        open("/login");
        var userInput = wait.until(ExpectedConditions.visibilityOfElementLocated(By.id("username")));
        userInput.clear();
        userInput.sendKeys(username);
        var passInput = driver.findElement(By.id("password"));
        passInput.clear();
        passInput.sendKeys(PASSWORD);
        driver.findElement(By.cssSelector("form button[type='submit']")).click();
        wait.until(ExpectedConditions.presenceOfElementLocated(By.cssSelector("form.app-logout")));
    }

    void open(String path) {
        driver.get("http://localhost:" + port + path);
    }

    void applyPeriod(String from, String to) {
        setDate("#report-from", from);
        setDate("#report-to", to);
        driver.findElement(By.cssSelector("form.report-filters button[type='submit']")).click();
        wait.until(d -> d.getCurrentUrl().contains("from=" + from) && d.getCurrentUrl().contains("to=" + to));
    }

    void setDate(String selector, String isoDate) {
        var element = wait.until(ExpectedConditions.visibilityOfElementLocated(By.cssSelector(selector)));
        ((JavascriptExecutor) driver).executeScript(
                "arguments[0].value = arguments[1]; arguments[0].dispatchEvent(new Event('input', {bubbles:true})); arguments[0].dispatchEvent(new Event('change', {bubbles:true}));",
                element, isoDate);
    }

    String textOf(String selector) {
        return wait.until(ExpectedConditions.visibilityOfElementLocated(By.cssSelector(selector))).getText().trim();
    }

    String valueOf(String selector) {
        return wait.until(ExpectedConditions.visibilityOfElementLocated(By.cssSelector(selector))).getDomProperty("value");
    }

    BigDecimal sumCurrentInvoiceRows() {
        BigDecimal sum = BigDecimal.ZERO;
        for (var cell : driver.findElements(By.cssSelector("table tbody td[data-label='Tổng tiền']"))) {
            String normalized = cell.getText().replace("₫", "").replace(".", "").replace(",", ".").trim();
            sum = sum.add(new BigDecimal(normalized));
        }
        return sum;
    }

    static SalesReport.Period periodOf(LocalDate from, LocalDate to) {
        return new SalesReport.Period(
                Timestamp.from(from.atStartOfDay(PosTime.BUSINESS_ZONE).toInstant()),
                Timestamp.from(to.plusDays(1).atStartOfDay(PosTime.BUSINESS_ZONE).toInstant()));
    }
}

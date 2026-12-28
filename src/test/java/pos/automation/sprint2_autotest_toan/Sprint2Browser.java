package pos.automation.sprint2_autotest_toan;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriverException;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.Select;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import pos.config.SecurityConfig;
import pos.controller.UiViewAdvice;
import pos.entity.Account;
import pos.repository.AccountRepository;
import pos.repository.InvoiceSearchRepository;
import pos.repository.PosRepository;
import pos.repository.ShiftHistoryRepository;

import static org.mockito.Mockito.when;

/**
 * Selenium trên Chrome thật và Spring Boot cổng ngẫu nhiên.
 * Tài khoản manager, cashier và admin dùng mật khẩu fixture, repository mô phỏng dữ liệu.
 * Mỗi lần mở trang, nhập/chọn dữ liệu hoặc bấm nút nghỉ 1 giây mặc định.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.autoconfigure.exclude=org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration,"
        + "org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration"
})
abstract class Sprint2Browser {
    static final Timestamp TIME = Timestamp.from(Instant.parse("2026-11-25T01:00:00Z"));
    static final String PASSWORD = "sprint2-fixture";
    private static final String HASH = new SecurityConfig().passwordEncoder().encode(PASSWORD);

    @LocalServerPort int port;
    @MockitoBean PosRepository db;
    @MockitoBean AccountRepository accounts;
    @MockitoBean InvoiceSearchRepository invoices;
    @MockitoBean ShiftHistoryRepository history;
    @MockitoBean UiViewAdvice ui;

    static ChromeDriver browser;
    WebDriverWait wait;

    @BeforeEach
    void startChromeAndFixtureAccounts() {
        if (browser == null) {
            var options = new ChromeOptions();
            options.addArguments("--window-size=1440,1000");
            if (Boolean.getBoolean("automation.headless")) options.addArguments("--headless=new");
            browser = new ChromeDriver(options);
        } else {
            browser.manage().deleteAllCookies();
        }
        wait = new WebDriverWait(browser, Duration.ofSeconds(10));
        wait.ignoring(StaleElementReferenceException.class);
        String[] roles = {"CASHIER", "MANAGER", "ADMIN"};
        for (int index = 0; index < roles.length; index++) {
            long id = index + 1;
            String role = roles[index];
            String name = role.toLowerCase(Locale.ROOT);
            when(accounts.findByUsername(name)).thenReturn(Optional.of(
                    new Account(id, name, HASH, "Kiểm thử " + name, role, "ACTIVE", Set.of())));
            var row = Optional.of(Map.<String, Object>of("id", id, "role_code", role, "status", "ACTIVE"));
            when(db.account(name, true)).thenReturn(row);
            when(db.account(name, false)).thenReturn(row);
        }
        when(db.employee(1L)).thenReturn(Optional.of(Map.of("id", 11L)));
    }

    @AfterAll
    static void stopChrome() {
        if (browser != null) {
            try {
                browser.quit();
            } finally {
                browser = null;
            }
        }
    }

    void login(String username) {
        open("/login");
        fill("#username", username);
        fill("#password", PASSWORD);
        click("form button[type='submit']");
        wait.until(ExpectedConditions.presenceOfElementLocated(By.cssSelector("form.app-logout")));
    }

    void open(String path) {
        browser.get("http://localhost:" + port + path);
        pause();
    }

    void fill(String css, String value) {
        var input = wait.until(ExpectedConditions.visibilityOfElementLocated(By.cssSelector(css)));
        input.clear();
        if (!value.isEmpty()) input.sendKeys(value);
        pause();
    }

    void click(String css) {
        wait.until(ExpectedConditions.elementToBeClickable(By.cssSelector(css))).click();
        pause();
    }

    void choose(String css, String value) {
        var select = wait.until(ExpectedConditions.presenceOfElementLocated(By.cssSelector(css)));
        String trigger = "#" + select.getDomAttribute("id") + "--trigger";
        if (!browser.findElements(By.cssSelector(trigger)).isEmpty()) {
            click(trigger);
            click(".custom-select:has(" + trigger + ") [role=option][data-value='" + value + "']");
        } else {
            new Select(select).selectByValue(value);
            pause();
        }
    }

    String text(String css) {
        return text(By.cssSelector(css));
    }

    String text(By locator) {
        return wait.until(driver -> currentText(locator));
    }

    void contains(String css, String expected) {
        By locator = By.cssSelector(css);
        wait.withMessage(() -> "Không tìm thấy nội dung: " + expected + " tại " + browser.getCurrentUrl())
                .until(driver -> {
                    String actual = currentText(locator);
                    return actual != null && actual.contains(expected);
                });
    }

    private String currentText(By locator) {
        try {
            return browser.findElement(locator).getText();
        } catch (WebDriverException exception) {
            if (exception.getMessage() != null && exception.getMessage().contains("does not belong to the document")) {
                return null;
            }
            throw exception;
        }
    }
    static void pause() {
        try {
            Thread.sleep(Math.max(0L, Long.getLong("automation.delay.ms", 1000L)));
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new AssertionError("Automation bị ngắt khi chờ giữa hai thao tác.", exception);
        }
    }

    static BigDecimal money(String value) {
        return new BigDecimal(value);
    }

    static Map<String, Object> shift(String state) {
        var row = new java.util.HashMap<String, Object>(Map.of(
                "id", 20L, "account_id", 1L, "status", state, "shift_no", "CA-20",
                "opening_cash", money("500000"), "opened_at", TIME, "register_name", "Quầy 4"));
        if (state.equals("CLOSED")) {
            row.put("closed_at", TIME);
            row.put("closing_revenue", money("0"));
            row.put("closing_cash_sales", money("0"));
            row.put("closing_cash_refunds", money("0"));
            row.put("closing_expected_cash", money("500000"));
            row.put("closing_actual_cash", money("500000"));
            row.put("closing_difference", money("0"));
        }
        return Map.copyOf(row);
    }

    void prepareShift(String state) {
        var row = Optional.of(shift(state));
        when(db.latestShift(11L)).thenReturn(row);
        when(db.shift(20L)).thenReturn(row);
        when(db.completedCashRefunds(20L, 1L)).thenReturn(money("0"));
    }

    static String vnd(long amount) {
        return String.format(Locale.US, "%,d", amount).replace(',', '.');
    }
}

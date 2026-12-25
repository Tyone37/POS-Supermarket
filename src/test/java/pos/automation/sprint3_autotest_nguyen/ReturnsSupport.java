package pos.automation.sprint3_autotest_nguyen;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Selenium return/exchange fixtures. Only rows created by this test are removed. */
abstract class ReturnsSupport extends TopProductsSupport {
    String testCashier;
    String manager;
    long activeShift;
    String lastDraftRequestKey;
    final List<Long> sourceInvoices = new ArrayList<>();

    @BeforeEach
    void prepareReturnActor() {
        manager = managerUsername;
        var original = db.queryForMap("SELECT password_hash,role_id FROM accounts WHERE username='cashier'");
        testCashier = key("cashier").toLowerCase();
        long account = insert("accounts", "username,password_hash,full_name,role_id,status,created_at,updated_at",
                testCashier, original.get("password_hash"), "Thu ngân Selenium", original.get("role_id"),
                "ACTIVE", utcNow(), utcNow());
        long employee = insert("employees", "account_id,employee_code,status", account, key("NV"), "ACTIVE");
        var old = db.queryForMap("SELECT register_id FROM shifts WHERE id=?", shift);
        activeShift = insert("shifts", "shift_no,employee_id,register_id,status,open_request_key,opened_at,opening_cash",
                key("CA"), employee, old.get("register_id"), "OPEN", key("shift"),
                utcNow().minusHours(2), new BigDecimal("1000000"));
        cashier = account;
        shift = activeShift;
    }

    @AfterEach
    void removeReturnTransactions() {
        transaction.executeWithoutResult(ignored -> {
            for (long source : sourceInvoices) {
                var receipts = db.queryForList("SELECT id FROM return_receipts WHERE invoice_id=?", Long.class, source);
                for (long receipt : receipts) {
                    var exchangeInvoices = db.queryForList(
                            "SELECT replacement_invoice_id FROM exchange_settlements WHERE return_receipt_id=?",
                            Long.class, receipt);
                    db.update("DELETE FROM inventory_movements WHERE return_item_id IN "
                            + "(SELECT id FROM return_items WHERE return_receipt_id=?)", receipt);
                    for (long exchange : exchangeInvoices) {
                        long order = Objects.requireNonNull(db.queryForObject(
                                "SELECT order_id FROM invoices WHERE id=?", Long.class, exchange));
                        db.update("DELETE FROM inventory_movements WHERE order_item_id IN "
                                + "(SELECT id FROM order_items WHERE order_id=?)", order);
                    }
                    db.update("DELETE FROM exchange_settlements WHERE return_receipt_id=?", receipt);
                    for (long exchange : exchangeInvoices) {
                        long order = Objects.requireNonNull(db.queryForObject(
                                "SELECT order_id FROM invoices WHERE id=?", Long.class, exchange));
                        db.update("DELETE FROM invoices WHERE id=?", exchange);
                        db.update("DELETE FROM payments WHERE order_id=?", order);
                        db.update("DELETE FROM order_items WHERE order_id=?", order);
                        db.update("DELETE FROM orders WHERE id=?", order);
                    }
                    db.update("DELETE FROM refund_payments WHERE return_receipt_id=?", receipt);
                    db.update("DELETE FROM return_replacements WHERE return_receipt_id=?", receipt);
                    db.update("DELETE FROM return_items WHERE return_receipt_id=?", receipt);
                    db.update("DELETE FROM return_receipts WHERE id=?", receipt);
                }
            }
        });
    }

    LocalDateTime utcNow() {
        return LocalDateTime.ofInstant(Instant.now(), ZoneOffset.UTC);
    }

    long source(String quantity, String price, String discount, Duration age) {
        long product = product("Hàng gốc " + prefix);
        long invoice = sale(product, "Hàng gốc " + prefix, quantity, price, discount,
                LocalDateTime.ofInstant(Instant.now().minus(age), ZoneOffset.UTC));
        sourceInvoices.add(invoice);
        return invoice;
    }

    String invoiceNumber(long invoice) {
        return db.queryForObject("SELECT invoice_no FROM invoices WHERE id=?", String.class, invoice);
    }

    long sourceProduct(long invoice) {
        return Objects.requireNonNull(db.queryForObject("SELECT product_id FROM order_items WHERE order_id="
                + "(SELECT order_id FROM invoices WHERE id=?)", Long.class, invoice));
    }

    void login(String username) {
        browser.manage().deleteAllCookies();
        browser.get("http://localhost:" + port + "/login");
        var usernameInput = element("#username");
        usernameInput.clear();
        usernameInput.sendKeys(username);
        var passwordInput = element("#password");
        passwordInput.clear();
        passwordInput.sendKeys(PASSWORD);
        pauseForObservation();
        // Chrome may restore the previous account while focus moves to the password field.
        // Set both inputs together immediately before native form submission.
        ((JavascriptExecutor) browser).executeScript("""
                const form = document.querySelector('form.login-fields');
                form.elements.username.value = arguments[0];
                form.elements.password.value = arguments[1];
                form.requestSubmit();
                """, username, PASSWORD);
        new WebDriverWait(browser, Duration.ofSeconds(20)).until(driver ->
                !driver.findElements(By.cssSelector("form.app-logout")).isEmpty()
                        || driver.getCurrentUrl().contains("error="));
        assertTrue(!browser.getCurrentUrl().contains("error="), "Đăng nhập thất bại: " + username);
    }

    void lookup(long invoice) {
        browser.get("http://localhost:" + port + "/returns");
        pauseForObservation();
        element("#invoiceNo").sendKeys(invoiceNumber(invoice));
        pauseForObservation();
        activateAndWaitForNavigation("form:has(#invoiceNo) button[type='submit']");
        assertTrue(element("main").getText().contains(invoiceNumber(invoice)));
    }

    long draft(long invoice, String quantity, String replacementCode, String replacementQuantity) {
        lookup(invoice);
        lastDraftRequestKey = browser.findElement(By.cssSelector("form:has(#returnReason) input[name='requestKey']"))
                .getDomProperty("value");
        var qty = element("input[name='lines[0].quantity']");
        qty.sendKeys(quantity);
        for (String field : List.of("resale", "sealed", "unexpired")) {
            var check = element("input[name='lines[0]." + field + "']");
            if (!check.isSelected()) check.click();
        }
        element("#returnReason").sendKeys("Kiểm thử trả đổi Selenium");
        if (replacementCode != null) {
            element("input[name='replacements[0].code']").sendKeys(replacementCode);
            element("input[name='replacements[0].quantity']").sendKeys(replacementQuantity);
        }
        pauseForObservation();
        activateAndWaitForNavigation("form:has(#returnReason) button[type='submit']");
        assertTrue(browser.getCurrentUrl().matches(".*/returns/\\d+/\\d+"), browser.getCurrentUrl());
        long receipt = Long.parseLong(browser.getCurrentUrl().replaceAll(".*/", ""));
        assertEquals(invoice, db.queryForObject("SELECT invoice_id FROM return_receipts WHERE id=?", Long.class, receipt));
        return receipt;
    }

    void detail(long invoice, long receipt, boolean managerView) {
        browser.get("http://localhost:" + port + (managerView ? "/returns/approvals/" : "/returns/")
                + invoice + "/" + receipt);
        pauseForObservation();
        element("main h1");
    }

    void approve(long invoice, long receipt) {
        login(manager);
        detail(invoice, receipt, true);
        clickReturnButton("form[action$='/approve'] button[type='submit']");
        assertEquals("APPROVED", status(receipt));
    }

    void complete(long invoice, long receipt, String cashReceived) {
        login(testCashier);
        detail(invoice, receipt, false);
        if (cashReceived != null) {
            var cash = element("input[name='cashReceived']");
            show("input[name='cashReceived']");
            cash.clear();
            cash.sendKeys(cashReceived);
            assertEquals(0, new BigDecimal(cashReceived).compareTo(new BigDecimal(
                    cash.getDomProperty("value").replace(".", "").replace(",", "."))));
            pauseForObservation();
        }
        var checks = browser.findElements(By.cssSelector("form[action$='/complete'] input[name='verified']"));
        if (!checks.isEmpty() && !checks.getFirst().isSelected()) {
            show("form[action$='/complete'] input[name='verified']");
            checks.getFirst().click();
            pauseForObservation();
        }
        clickReturnButton("form[action$='/complete'] button[type='submit']");
        assertEquals("COMPLETED", status(receipt));
    }

    void clickReturnButton(String selector) {
        show(selector);
        String token = UUID.randomUUID().toString();
        ((JavascriptExecutor) browser).executeScript(
                "document.documentElement.setAttribute('data-test-navigation', arguments[0]);", token);
        wait.until(ExpectedConditions.elementToBeClickable(By.cssSelector(selector))).click();
        new WebDriverWait(browser, Duration.ofSeconds(20)).until(driver ->
                Boolean.TRUE.equals(((JavascriptExecutor) driver).executeScript("""
                        return document.readyState === 'complete'
                            && document.documentElement.getAttribute('data-test-navigation') !== arguments[0];
                        """, token)));
        pauseForObservation();
    }

    String status(long receipt) {
        return db.queryForObject("SELECT status FROM return_receipts WHERE id=?", String.class, receipt);
    }

    BigDecimal stock(long product) {
        return db.queryForObject("SELECT stock_quantity FROM products WHERE id=?", BigDecimal.class, product);
    }

    BigDecimal detailAmount(String label) {
        var dt = browser.findElements(By.cssSelector("main dt")).stream()
                .filter(value -> value.getText().equals(label)).findFirst().orElseThrow();
        show("main dl.spaced");
        return DailyRevenueSupport.displayedMoney(dt.findElement(By.xpath("following-sibling::dd[1]")).getText()
                .replace("VNĐ", ""));
    }

    void show(String css) {
        if (!Boolean.getBoolean("automation.headless")) {
            ((JavascriptExecutor) browser).executeScript(
                    "arguments[0].scrollIntoView({behavior:'smooth', block:'center'});", element(css));
            pauseForObservation();
        }
    }

    String invalidFields(String suffix) {
        return Objects.toString(((JavascriptExecutor) browser).executeScript("""
                const form = [...document.querySelectorAll('form')]
                    .find(f => f.action.endsWith(arguments[0]));
                return [...form.elements].filter(e => !e.checkValidity()).map(e =>
                    ({name:e.name, type:e.type, value:e.value, checked:e.checked,
                      message:e.validationMessage}));
                """, suffix));
    }

    void submitReturnForm(String selector, String cashReceived, String bankReference) {
        submitReturnForm(selector, cashReceived, bankReference, null);
    }

    void submitReturnForm(String selector, String cashReceived, String bankReference, String rejectionReason) {
        String token = UUID.randomUUID().toString();
        String invalid = Objects.toString(((JavascriptExecutor) browser).executeScript("""
                const form = document.querySelector(arguments[0]);
                const verified = form.querySelector('input[name=verified]');
                if (verified) verified.checked = true;
                const cash = form.querySelector('input[name=cashReceived]');
                if (cash && arguments[1] !== null) cash.value = arguments[1];
                const bank = form.querySelector('input[name=bankReference]');
                if (bank && arguments[2] !== null) bank.value = arguments[2];
                const reason = form.querySelector('textarea[name=rejectionReason]');
                if (reason && arguments[3] !== null) reason.value = arguments[3];
                const invalid = [...form.elements].filter(e => !e.checkValidity()).map(e => e.name);
                if (invalid.length) return invalid.join(',');
                document.documentElement.setAttribute('data-test-navigation', arguments[4]);
                form.requestSubmit();
                return '';
                """, selector, cashReceived, bankReference, rejectionReason, token));
        assertTrue(invalid.isEmpty(), "Biểu mẫu chưa hợp lệ: " + invalid);
        new WebDriverWait(browser, Duration.ofSeconds(20)).until(driver ->
                Boolean.TRUE.equals(((JavascriptExecutor) driver).executeScript("""
                        return document.readyState === 'complete'
                            && document.documentElement.getAttribute('data-test-navigation') !== arguments[0];
                        """, token)));
        pauseForObservation();
    }
}

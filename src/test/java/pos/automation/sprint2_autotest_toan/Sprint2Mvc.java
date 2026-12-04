package pos.automation.sprint2_autotest_toan;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import pos.config.TransferSettings;
import pos.controller.BusinessErrorHandler;
import pos.controller.PosController;
import pos.repository.PosRepository;
import pos.service.AccountAdminService;
import pos.service.CatalogService;
import pos.service.SaleService;
import pos.service.ShiftService;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Dữ liệu chung cho automation HTTP Sprint 2: tài khoản thử, ca, sản phẩm và thời gian cố định.
 * MockMvc chạy controller, binding, validation và service thật. Repository mô phỏng DB.
 * Kiểm tra HTTP và model/redirect, không dùng MySQL, trình duyệt hoặc tài khoản thật.
 */
abstract class Sprint2Mvc {
    static final Instant OPENED = Instant.parse("2026-11-25T01:00:00Z");
    static final Timestamp TIME = Timestamp.from(OPENED);
    static final long SHIFT = 20L;
    static final long CASHIER = 1L;
    static final long EMPLOYEE = 11L;
    static final long PRODUCT = 40L;
    static final String ORDER = "/sales/10";

    PosRepository db;

    @BeforeEach
    void createRepository() {
        db = mock(PosRepository.class);
    }

    static MockMvc mvc(Object controller) {
        return MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new BusinessErrorHandler())
                .build();
    }

    static MockHttpServletRequestBuilder as(MockHttpServletRequestBuilder request, String role) {
        return request.principal(UsernamePasswordAuthenticationToken.authenticated(
                role.toLowerCase(java.util.Locale.ROOT), "fixture",
                AuthorityUtils.createAuthorityList("ROLE_" + role)));
    }

    static BigDecimal money(String value) {
        return new BigDecimal(value);
    }

    PosController pos() {
        var transfer = new TransferSettings("970422", "012311234", "POS TEST");
        return new PosController(new CatalogService(db), mock(AccountAdminService.class),
                new ShiftService(db), new SaleService(db, transfer), transfer);
    }

    void cashier() {
        when(db.account("cashier", true)).thenReturn(Optional.of(
                Map.of("id", CASHIER, "status", "ACTIVE", "role_code", "CASHIER")));
        when(db.employee(CASHIER)).thenReturn(Optional.of(Map.of("id", EMPLOYEE)));
    }

    Map<String, Object> shift(String status, String opening) {
        return Map.of("id", SHIFT, "status", status, "account_id", CASHIER, "shift_no", "CA-20",
                "opening_cash", money(opening), "opened_at", TIME);
    }
}

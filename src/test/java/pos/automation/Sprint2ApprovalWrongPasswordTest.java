package pos.automation;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class Sprint2ApprovalWrongPasswordTest extends Sprint2Support {
    @Test
    @DisplayName("TU-38-19: từ chối mật khẩu duyệt sai")
    void runScenario() {
        cart(true); direct("20000", "auto_manager", "incorrect-password");
        cartTotal("150000"); money("discount_amount", "0"); unpaid();
        assertTrue(element(".notice.danger").getText().contains("Mật khẩu"));
    }
}

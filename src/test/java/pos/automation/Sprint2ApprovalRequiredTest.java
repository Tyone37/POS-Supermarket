package pos.automation;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class Sprint2ApprovalRequiredTest extends Sprint2Support {
    @Test
    @DisplayName("TU-38-17: vượt hạn mức phải yêu cầu duyệt")
    void runScenario() {
        cart(true); direct("20000", null, null); cartTotal("150000"); unpaid();
        assertTrue(element(".notice.danger").getText().contains("phê duyệt"));
    }
}

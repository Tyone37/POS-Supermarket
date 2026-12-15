package pos.ui;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class Scrum171ExchangeMoneyTest {
    @Test
    void formatsVietnameseMoneyAndSubmitsTheExactUngroupedAmount() throws Exception {
        var process = new ProcessBuilder("node", "src/test/resources/unit/scrum171.cjs")
                .redirectErrorStream(true).start();
        assertTrue(process.waitFor(20, TimeUnit.SECONDS), "Node unit test timed out");
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        assertEquals(0, process.exitValue(), output);
    }
}

package pos.ui;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CartPriceRefreshTest {
    @Test void refreshesOnlyChangedPricesAndPreservesUnsubmittedEdits() throws Exception {
        var node = new ProcessBuilder("node", "src/test/resources/unit/cart-price.cjs")
                .redirectErrorStream(true).start();
        try {
            assertTrue(node.waitFor(20, TimeUnit.SECONDS), "Cart unit test timed out");
            assertEquals(0, node.exitValue(), new String(node.getInputStream().readAllBytes(), StandardCharsets.UTF_8));
        } finally {
            node.destroy();
        }
    }
}

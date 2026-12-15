package pos.ui;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class Scrum170CatalogRefreshTest {
    @Test
    void refreshesPricesAcrossSessionsWithoutLosingFiltersOrOverlappingRequests() throws Exception {
        var process = new ProcessBuilder("node", "src/test/resources/unit/scrum170.cjs")
                .redirectErrorStream(true).start();
        assertTrue(process.waitFor(20, TimeUnit.SECONDS), "Node unit test timed out");
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        assertEquals(0, process.exitValue(), output);
    }
}

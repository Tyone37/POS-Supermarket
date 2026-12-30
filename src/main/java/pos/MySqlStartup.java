package pos;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.Duration;
import java.util.concurrent.TimeUnit;

/** Only probe the database at startup. Never replay application transactions. */
final class MySqlStartup {
    private MySqlStartup() {}

    static void awaitReady(String url, String user, String password) throws SQLException, InterruptedException {
        // Keep short timeouts local to the probe, leaving normal queries unchanged.
        String probe = url.replaceAll("(?i)([?&])(connectTimeout|socketTimeout)=[^&]*", "$1$2=3000");
        for (String key : new String[]{"connectTimeout", "socketTimeout"}) {
            if (!probe.matches("(?i).*[?&]" + key + "=.*")) {
                probe += (probe.contains("?") ? "&" : "?") + key + "=3000";
            }
        }
        final String jdbcUrl = probe;
        retry(() -> DriverManager.getConnection(jdbcUrl, user, password), Duration.ofSeconds(60), Thread::sleep);
    }

    @FunctionalInterface
    interface Connect {
        Connection open() throws SQLException;
    }

    @FunctionalInterface
    interface Pause {
        void sleep(long millis) throws InterruptedException;
    }

    static void retry(Connect connect, Duration budget, Pause pause) throws SQLException, InterruptedException {
        long deadline = System.nanoTime() + budget.toNanos();
        for (int attempt = 1; ; attempt++) {
            try (Connection ignored = connect.open()) {
                System.out.println("MySQL ready on startup attempt " + attempt);
                return;
            } catch (SQLException ex) {
                String state = ex.getSQLState();
                long delay = Math.min(3000L, attempt * 1000L);
                if (!("08S01".equals(state) || "08001".equals(state) || ex.getErrorCode() == 1040)
                        || attempt >= 22 || deadline - System.nanoTime() <= TimeUnit.MILLISECONDS.toNanos(delay)) {
                    throw ex;
                }
                System.err.printf("MySQL unavailable (SQLState %s, attempt %d), retry in %d ms%n",
                        state, attempt, delay);
                pause.sleep(delay);
            }
        }
    }
}

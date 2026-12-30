package pos;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class MySqlStartupTest {
    @Test
    void recoversFromConnectionRefusalAndClosesProbe() throws Exception {
        var db = mock(MySqlStartup.Connect.class);
        var connection = mock(Connection.class);
        when(db.open()).thenThrow(new SQLException("refused", "08S01"),
                new SQLException("starting", "08001")).thenReturn(connection);
        var delays = new ArrayList<Long>();
        MySqlStartup.retry(db, Duration.ofMinutes(1), delays::add);
        assertEquals(List.of(1000L, 2000L), delays);
        verify(connection).close();
    }

    @Test
    void failsImmediatelyOnBadCredentialsOrMissingDatabase() {
        for (String state : List.of("28000", "42000")) {
            var error = new SQLException("configuration", state);
            assertSame(error, assertThrows(SQLException.class, () ->
                    MySqlStartup.retry(() -> {throw error;}, Duration.ofMinutes(1), ms -> fail())));
        }
    }

    @Test
    void respectsTimeoutAndInterruption() {
        MySqlStartup.Connect offline = () -> {throw new SQLException("offline", "08S01");};
        assertThrows(SQLException.class, () -> MySqlStartup.retry(offline, Duration.ZERO, ms -> fail()));
        assertThrows(InterruptedException.class, () -> MySqlStartup.retry(offline, Duration.ofMinutes(1),
                ms -> {throw new InterruptedException();}));
    }
}

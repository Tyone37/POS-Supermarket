package pos.config;

import java.sql.Timestamp;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

import org.springframework.stereotype.Component;

@Component("posTime")
public class PosTime {
    public static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final DateTimeFormatter DISPLAY = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss")
            .withZone(BUSINESS_ZONE);
    private static final DateTimeFormatter INPUT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm")
            .withZone(BUSINESS_ZONE);

    public String format(Object value) {
        if (value instanceof Timestamp timestamp) { return DISPLAY.format(timestamp.toInstant()); }
        return value == null ? "—" : value.toString();
    }

    public String formatInput(Object value) {
        if (value instanceof Timestamp timestamp) { return INPUT.format(timestamp.toInstant()); }
        return "";
    }
}

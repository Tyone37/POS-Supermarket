package pos.dto;

import java.sql.Timestamp;

public final class SalesReport {
    private SalesReport() {}

    public record Period(Timestamp startInclusive, Timestamp endExclusive) {}

}

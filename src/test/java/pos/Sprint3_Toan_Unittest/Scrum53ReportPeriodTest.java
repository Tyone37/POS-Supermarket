package pos.Sprint3_Toan_Unittest;

import java.time.LocalDate;
import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.ui.ExtendedModelMap;
import pos.controller.SalesReportController;
import pos.service.SalesReportService;
import pos.dto.SalesReport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class Scrum53ReportPeriodTest {
    private static final String VALID = "2026-12-08";

    @ParameterizedTest
    @MethodSource("invalidDates")
    void rejectsEitherInvalidBoundary(String from, String to) {
        var service = mock(SalesReportService.class);
        var response = new MockHttpServletResponse();
        var model = new ExtendedModelMap();

        assertThat(new SalesReportController(service).summary(from, to, 0, 0, model, response))
                .isEqualTo("pos/sales-report");
        assertThat(response.getStatus()).isEqualTo(400);
        assertThat(model.get("error")).isEqualTo("Vui lòng nhập đủ hai ngày hợp lệ.");
        assertThat(model).doesNotContainKeys("totals", "emptyPeriod");
        verifyNoInteractions(service);
    }

    static Stream<Arguments> invalidDates() {
        return Stream.of(null, "", " ", "2026/12/08", "08-12-2026", "2026-1-08", "2026-12-8",
                "2026-00-08", "2026-13-08", "2026-12-00", "2026-12-32", "2026-04-31", "2026-06-31",
                "2026-09-31", "2026-11-31", "2026-02-29", "1900-02-29", "2100-02-29", "2024-02-30",
                "0000-01-01", "-0001-01-01", "10000-01-01", " 2026-12-08", "2026-12-08 ",
                "2026-12-08T00:00", "２０２６-１２-０８")
                .flatMap(invalid -> Stream.of(Arguments.of(invalid, VALID), Arguments.of(VALID, invalid)));
    }

    @ParameterizedTest
    @MethodSource("validPeriods")
    void acceptsSingleDaysAndInclusiveOrderedRanges(LocalDate from, LocalDate to) {
        var service = mock(SalesReportService.class);
        when(service.summary(from, to)).thenReturn(new SalesReport.Summary(
                new SalesReport.Totals(BigDecimal.ZERO, 0, BigDecimal.ZERO), List.of(), BigDecimal.ZERO, false));
        when(service.products(from, to, 0)).thenReturn(new SalesReport.ProductRanking(List.of(), 0, 1, false));
        var response = new MockHttpServletResponse();
        var model = new ExtendedModelMap();

        assertThat(new SalesReportController(service).summary(from.toString(), to.toString(), 0, 0, model, response))
                .isEqualTo("pos/sales-report");
        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(model).containsEntry("from", from.toString()).containsEntry("to", to.toString());
        assertThat(model).doesNotContainKey("error");
        verify(service).summary(from, to);
        verify(service).products(from, to, 0);
    }

    static Stream<Arguments> validPeriods() {
        return starts().flatMap(start -> Stream.of(0, 1, 7, 31)
                .map(days -> Arguments.of(start, start.plusDays(days))));
    }

    @ParameterizedTest
    @MethodSource("reversedPeriods")
    void rejectsReversedRangesBeforeCallingService(LocalDate start) {
        var service = mock(SalesReportService.class);
        var response = new MockHttpServletResponse();
        var model = new ExtendedModelMap();

        new SalesReportController(service).summary(start.plusDays(1).toString(), start.toString(), 0, 0, model, response);

        assertThat(response.getStatus()).isEqualTo(400);
        assertThat(model.get("error")).isEqualTo("Ngày bắt đầu phải bằng hoặc trước ngày kết thúc.");
        verifyNoInteractions(service);
    }

    static Stream<LocalDate> reversedPeriods() {
        return starts();
    }

    private static Stream<LocalDate> starts() {
        return Stream.of("2000-02-29", "2024-02-28", "2024-02-29", "2026-01-01", "2026-03-31",
                "2026-04-30", "2026-06-30", "2026-09-30", "2026-11-30", "2026-12-31")
                .map(LocalDate::parse);
    }
}

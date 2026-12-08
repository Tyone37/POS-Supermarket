package pos.service;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import pos.dto.Returns.OriginalLine;
import pos.dto.Returns.Source;
import pos.dto.Returns.Used;
import pos.exception.BusinessException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ReturnAmountsTest {
    private static final Instant ISSUED_AT = Instant.parse("2026-12-07T17:30:00Z");

    @ParameterizedTest
    @ValueSource(strings = {
        "2026-12-07T17:30:00Z",
        "2026-12-14T17:29:59.999Z",
        "2026-12-14T17:30:00Z"
    })
    void acceptsTheIssueTimeAndTheExact168HourDeadline(String time) {
        var invoice = invoice("10.00", "0.00");

        assertThatCode(() -> ReturnAmounts.requireWithinWindow(invoice, Instant.parse(time)))
                .doesNotThrowAnyException();
    }

    @ParameterizedTest
    @ValueSource(strings = {"2026-12-07T17:29:59.999Z", "2026-12-14T17:30:00.001Z"})
    void rejectsFutureInvoicesAndReturnsAfterTheDeadline(String time) {
        var invoice = invoice("10.00", "0.00");

        assertThatThrownBy(() -> ReturnAmounts.requireWithinWindow(invoice, Instant.parse(time)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("168 giờ");
    }

    @Test
    void roundsFractionalReturnsCumulativelyAndPaysTheExactRemainingCentsOnTheLastReturn() {
        var line = originalLine("1.000", "10.02");
        var quantity = decimal("0.250");
        var used = new Used(BigDecimal.ZERO, BigDecimal.ZERO);

        for (String expected : List.of("2.51", "2.50", "2.51", "2.50")) {
            var amount = ReturnAmounts.amount(line, used, quantity);

            assertThat(amount).as("refund after previously returning %s", used.quantity())
                    .isEqualByComparingTo(expected);
            used = new Used(used.quantity().add(quantity), used.amount().add(amount));
        }

        assertThat(used.quantity()).isEqualByComparingTo(line.quantity());
        assertThat(used.amount()).isEqualByComparingTo(line.netAmount());
    }

    @Test
    void rejectsAQuantityThatExceedsTheRemainingQuantityByOneThousandth() {
        var line = originalLine("1.000", "10.02");
        var used = new Used(decimal("0.800"), decimal("8.02"));

        assertThatThrownBy(() -> ReturnAmounts.amount(line, used, decimal("0.201")))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Số lượng trả vượt");
    }

    @Test
    void allocatesZeroForAZeroNetLineAndAZeroTotalInvoice() {
        var line = originalLine("2.000", "0.00");
        var invoice = invoice("0.00", "0.00");
        var zero = ReturnAmounts.amount(line, new Used(BigDecimal.ZERO, BigDecimal.ZERO), BigDecimal.ONE);

        assertThat(zero).isZero();
        assertThat(ReturnAmounts.amount(line, new Used(BigDecimal.ONE, zero), BigDecimal.ONE)).isZero();
        assertThat(ReturnAmounts.bankFunding(invoice, Map.of(line.id(), new Used(BigDecimal.ONE, zero)), zero))
                .isZero();
    }

    @Test
    void allocatesTheOriginalBankFundingProportionAcrossRepeatedReturns() {
        var invoice = invoice("10.00", "4.02");
        var refund = decimal("2.50");
        var history = new HashMap<Long, Used>();
        var totalBankFunding = BigDecimal.ZERO;
        long itemId = 1;

        for (String expected : List.of("1.01", "1.00", "1.01", "1.00")) {
            var bankFunding = ReturnAmounts.bankFunding(invoice, history, refund);

            assertThat(bankFunding).as("bank share of return %s", itemId).isEqualByComparingTo(expected);
            totalBankFunding = totalBankFunding.add(bankFunding);
            history.put(itemId, new Used(BigDecimal.ONE, refund));
            itemId++;
        }

        assertThat(totalBankFunding).isEqualByComparingTo(invoice.bankFunding());
    }

    @ParameterizedTest(name = "refund {0}, original bank share {1}, replacement {2}")
    @CsvSource({
        "0.00,  0.00,  0.00,  0.00, 0.00,  0.00,  0.00,  0.00",
        "0.00,  0.00, 12.50,  0.00, 0.00, 12.50,  0.00,  0.00",
        "10.00, 0.00,  0.00,  0.00, 0.00,  0.00, 10.00,  0.00",
        "10.00,10.00,  0.00,  0.00, 0.00,  0.00,  0.00, 10.00",
        "10.00, 4.01,  0.00,  0.00, 0.00,  0.00,  5.99,  4.01",
        "10.00, 4.01, 12.50, 10.00, 4.01,  2.50,  0.00,  0.00",
        "10.00, 4.01, 10.00, 10.00, 4.01,  0.00,  0.00,  0.00",
        "10.00, 4.01,  5.00,  5.00, 2.01,  0.00,  3.00,  2.00",
        "10.00,10.00,  5.99,  5.99, 5.99,  0.00,  0.00,  4.01",
        "10.00, 0.00,  5.99,  5.99, 0.00,  0.00,  4.01,  0.00"
    })
    void allocatesExchangeCreditAndConservesCashAndBankFunding(
            BigDecimal refund, BigDecimal bankFunding, BigDecimal replacementTotal,
            BigDecimal credit, BigDecimal creditBank, BigDecimal cashDue, BigDecimal cashRefund,
            BigDecimal bankRefund) {
        var settlement = ReturnAmounts.settle(refund, bankFunding, replacementTotal);

        assertThat(settlement.credit()).isEqualByComparingTo(credit);
        assertThat(settlement.creditBank()).isEqualByComparingTo(creditBank);
        assertThat(settlement.cashDue()).isEqualByComparingTo(cashDue);
        assertThat(settlement.cashRefund()).isEqualByComparingTo(cashRefund);
        assertThat(settlement.bankRefund()).isEqualByComparingTo(bankRefund);
        assertThat(settlement.credit().add(settlement.cashDue())).isEqualByComparingTo(replacementTotal);
        assertThat(settlement.creditBank().add(settlement.bankRefund())).isEqualByComparingTo(bankFunding);
        assertThat(settlement.credit().subtract(settlement.creditBank()).add(settlement.cashRefund()))
                .isEqualByComparingTo(refund.subtract(bankFunding));
    }

    private static Source invoice(String total, String bankFunding) {
        return new Source(1, "HD-001", 11, Timestamp.from(ISSUED_AT), decimal(total), decimal(bankFunding));
    }

    private static OriginalLine originalLine(String quantity, String netAmount) {
        return new OriginalLine(2, 12, "SP-001", "Gạo", "KG", 3, decimal(quantity), decimal(netAmount));
    }

    private static BigDecimal decimal(String value) {
        return new BigDecimal(value);
    }
}

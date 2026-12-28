package pos.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import pos.dto.Returns;
import pos.dto.Returns.OriginalLine;
import pos.dto.Returns.Source;
import pos.dto.Returns.Used;
import pos.exception.BusinessException;

final class ReturnAmounts {
    static final BigDecimal MAX_MONEY = new BigDecimal("9999999999999999.99");
    static final BigDecimal MAX_QUANTITY = new BigDecimal("999999999999.999");
    static final Used UNUSED = new Used(BigDecimal.ZERO, BigDecimal.ZERO);

    private ReturnAmounts() { }

    static void requireWithinWindow(Source invoice, Instant now) {
        Instant issued = invoice.issuedAt().toInstant();
        if (now.isBefore(issued) || now.isAfter(issued.plus(Duration.ofHours(168)))) {
            throw new BusinessException("Hóa đơn không nằm trong thời hạn trả / đổi hàng 168 giờ.");
        }
    }

    static BigDecimal amount(OriginalLine line, Used used, BigDecimal quantity) {
        BigDecimal cumulativeQuantity = used.quantity().add(quantity);
        if (cumulativeQuantity.compareTo(line.quantity()) > 0) {
            throw new BusinessException("Số lượng trả vượt số lượng còn lại của " + line.name() + ".");
        }
        BigDecimal amount = allocation(line.netAmount(), cumulativeQuantity, line.quantity()).subtract(used.amount());
        if (amount.signum() < 0) {
            throw new BusinessException("Số tiền đã hoàn không khớp với hóa đơn gốc.");
        }
        return amount;
    }

    static BigDecimal bankFunding(Source invoice, Map<Long, Used> history, BigDecimal refund) {
        BigDecimal priorTotal = history.values().stream().map(Used::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal newTotal = priorTotal.add(refund);
        if (invoice.bankFunding().signum() < 0 || invoice.bankFunding().compareTo(invoice.total()) > 0
                || priorTotal.signum() < 0 || newTotal.compareTo(invoice.total()) > 0) {
            throw new BusinessException("Số tiền trả không khớp với phương thức thanh toán của hóa đơn gốc.");
        }
        return allocation(invoice.bankFunding(), newTotal, invoice.total())
                .subtract(allocation(invoice.bankFunding(), priorTotal, invoice.total()));
    }

    static Returns.Settlement settle(BigDecimal refund, BigDecimal bankFunding, BigDecimal replacementTotal) {
        BigDecimal credit = refund.min(replacementTotal);
        BigDecimal creditBank = allocation(bankFunding, credit, refund);
        BigDecimal bankRefund = bankFunding.subtract(creditBank);
        BigDecimal cashRefund = refund.subtract(credit).subtract(bankRefund);
        return new Returns.Settlement(credit, creditBank, replacementTotal.subtract(credit), cashRefund, bankRefund);
    }

    private static BigDecimal allocation(BigDecimal amount, BigDecimal numerator, BigDecimal denominator) {
        if (numerator.signum() == 0) {
            return BigDecimal.ZERO.setScale(2);
        }
        if (numerator.compareTo(denominator) == 0) {
            return amount;
        }
        return amount.multiply(numerator).divide(denominator, 2, RoundingMode.HALF_UP);
    }
}

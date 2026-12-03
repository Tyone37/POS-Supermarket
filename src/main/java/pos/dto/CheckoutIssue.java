package pos.dto;

import java.math.BigDecimal;

/** One current product problem that must be resolved before opening checkout. */
public record CheckoutIssue(long itemId, String productName, BigDecimal requestedQuantity,
                            BigDecimal availableQuantity, String reason) { }

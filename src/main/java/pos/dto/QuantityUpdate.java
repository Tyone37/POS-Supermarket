package pos.dto;

import java.math.BigDecimal;

/** Server-confirmed quantity and any notice or removal confirmation needed by the cashier. */
public record QuantityUpdate(BigDecimal quantity, String message, boolean confirmationRequired) { }

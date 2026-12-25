package pos.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pos.config.TransferSettings;
import pos.dto.Forms;
import pos.dto.CheckoutIssue;
import pos.dto.QuantityUpdate;
import pos.exception.BusinessException;
import pos.repository.PosRepository;

@Service
public class SaleService {
    private static final BigDecimal CASHIER_DISCOUNT_LIMIT_RATE = new BigDecimal("0.10");
    private final PosRepository db;
    private final TransferSettings transfer;
    private final PasswordEncoder passwordEncoder;

    public SaleService(PosRepository db, TransferSettings transfer) {
        this(db, transfer, new BCryptPasswordEncoder());
    }

    @Autowired
    public SaleService(PosRepository db, TransferSettings transfer, PasswordEncoder passwordEncoder) {
        this.db = db;
        this.transfer = transfer;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public List<Map<String, Object>> list(String username) {
        return db.orders(PosSupport.id(PosSupport.actor(db, username, "CASHIER"), "id"));
    }

    @Transactional
    public long create(String username, String requestKey) {
        var actor = PosSupport.actor(db, username, "CASHIER");
        String key = PosSupport.requestKey(requestKey);
        var replay = db.orderByKey(key);
        if (replay.isPresent()) {
            var order = ownedOrder(username, PosSupport.id(replay.get(), "id"));
            requireOpen(db.shift(PosSupport.id(order, "shift_id")).orElseThrow());
            return PosSupport.id(replay.get(), "id");
        }
        long employee = PosSupport.id(db.employee(PosSupport.id(actor, "id"))
                .orElseThrow(() -> new BusinessException("Tài khoản chưa có hồ sơ nhân viên.")), "id");
        var current = db.latestShift(employee).orElseThrow(() -> new BusinessException("Vui lòng mở ca trước khi bán hàng."));
        var shift = db.shift(PosSupport.id(current, "id")).orElseThrow();
        requireOpen(shift);
        return db.createOrder(PosSupport.id(shift, "id"), PosSupport.number("DH-"), key, PosSupport.now());
    }

    private Map<String, Object> ownedOrder(String username, long id) {
        var actor = PosSupport.actor(db, username, "CASHIER");
        var order = db.order(id, true).orElseThrow(() -> new BusinessException("Đơn hàng không tồn tại."));
        var shift = db.shift(PosSupport.id(order, "shift_id")).orElseThrow();
        if (PosSupport.id(shift, "account_id") != PosSupport.id(actor, "id")) {
            throw new AccessDeniedException("Không được truy cập đơn hàng của thu ngân khác.");
        }
        return order;
    }

    private void requireOpen(Map<String, Object> shift) {
        if (!"OPEN".equals(shift.get("status"))) {
            throw new BusinessException("Ca đã kết thúc. Vui lòng mở ca mới.");
        }
    }

    private void editable(Map<String, Object> order) {
        requireOpen(db.shift(PosSupport.id(order, "shift_id")).orElseThrow());
        if (!"DRAFT".equals(order.get("status"))) {
            throw new BusinessException("Chỉ được thay đổi hoặc thanh toán đơn đang lập.");
        }
    }

    @Transactional
    public Map<String, Object> view(String username, long id) {
        var order = ownedOrder(username, id);
        var shift = db.shift(PosSupport.id(order, "shift_id")).orElseThrow();
        boolean shiftOpen = "OPEN".equals(shift.get("status"));
        if (shiftOpen && "DRAFT".equals(order.get("status"))) {
            var items = db.items(id);
            if (!items.isEmpty()) {
                if (refreshPrices(order, items)) {
                    order = ownedOrder(username, id);
                    items = db.items(id);
                }
                var now = PosSupport.now();
                String mode = currentDiscountMode(order, items);
                if (isPromotionCodeMode(mode) && removeUnavailableOrderPromotion(order, items, now)) {
                    order = ownedOrder(username, id);
                    order.put("promotion_removed", true);
                }
                boolean refreshed = !isPromotionCodeMode(mode) && !"DIRECT_ITEM".equals(mode)
                        && !"DIRECT_ORDER".equals(mode)
                        && refreshOrderPromotions(id, items, now);
                if (refreshed) {
                    order = ownedOrder(username, id);
                }
            }
        }
        order.put("shift_open", shiftOpen);
        return order;
    }

    @Transactional
    public List<CheckoutIssue> checkoutIssues(String username, long id) {
        var order = ownedOrder(username, id);
        editable(order);
        var issues = new java.util.ArrayList<CheckoutIssue>();
        for (var item : db.items(id)) {
            var product = db.product(PosSupport.id(item, "product_id"), false);
            BigDecimal quantity = (BigDecimal) item.get("quantity");
            String name = String.valueOf(item.get("product_name_snapshot"));
            BigDecimal available = product.map(row -> ((BigDecimal) row.get("stock_quantity"))
                    .subtract((BigDecimal) row.get("reserved_quantity")).max(BigDecimal.ZERO))
                    .orElse(BigDecimal.ZERO);
            String reason = null;
            if (product.isEmpty()) {
                reason = "Sản phẩm không còn tồn tại. Vui lòng xóa khỏi đơn hàng.";
            } else if (!"ACTIVE".equals(product.get().get("status"))) {
                reason = "Sản phẩm đã ngừng bán. Vui lòng xóa khỏi đơn hàng.";
            } else if (quantity.compareTo(available) > 0) {
                reason = "Tồn kho khả dụng không đủ. Vui lòng điều chỉnh số lượng hoặc xóa dòng.";
            }
            if (reason != null) {
                issues.add(new CheckoutIssue(PosSupport.id(item, "id"), name, quantity, available, reason));
            }
        }
        return List.copyOf(issues);
    }

    @Transactional
    public List<Map<String, Object>> items(String username, long order) {
        ownedOrder(username, order);
        return db.items(order);
    }

    @Transactional
    public List<Map<String, Object>> payments(String username, long order) {
        ownedOrder(username, order);
        return db.payments(order);
    }

    @Transactional
    public Long invoiceId(String username, long order) {
        ownedOrder(username, order);
        return db.invoiceForOrder(order).map(row -> PosSupport.id(row, "id")).orElse(null);
    }

    @Transactional
    public void add(String username, long id, String code) {
        var order = ownedOrder(username, id);
        editable(order);
        var matches = db.productsByCode(PosSupport.text(code, "Mã sản phẩm", 50));
        if (matches.isEmpty()) {
            throw new BusinessException("Không tìm thấy mã sản phẩm đang bán.");
        }
        if (matches.size() > 1) {
            throw new BusinessException("Mã vạch/SKU khớp nhiều sản phẩm. Vui lòng kiểm tra danh mục.");
        }
        var found = matches.getFirst();
        var product = db.product(PosSupport.id(found, "id"), true).orElseThrow();
        if (!"ACTIVE".equals(product.get("status"))) {
            throw new BusinessException("Sản phẩm đã ngừng bán.");
        }
        var currentItems = db.items(id);
        boolean autoPromoAllowed = isAutoPromoAllowed(order, currentItems);
        var existing = currentItems.stream().filter(row -> PosSupport.id(row, "product_id") == PosSupport.id(product, "id")).findFirst();
        int scale = ((Number) product.get("quantity_scale")).intValue();
        BigDecimal minQty = scale > 0 ? BigDecimal.ONE.movePointLeft(scale) : BigDecimal.ONE;
        if (existing.isPresent()) {
            var item = existing.get();
            updateQuantity(item, product, ((BigDecimal) item.get("quantity")).add(BigDecimal.ONE), autoPromoAllowed);
        } else {
            BigDecimal avail = ((BigDecimal) product.get("stock_quantity"))
                    .subtract((BigDecimal) product.get("reserved_quantity"))
                    .setScale(scale, RoundingMode.DOWN);
            BigDecimal initialQty = (scale > 0 && avail.compareTo(minQty) >= 0 && avail.compareTo(BigDecimal.ONE) < 0)
                    ? avail : BigDecimal.ONE;
            available(product, initialQty);
            long productId = PosSupport.id(product, "id");
            var promoOpt = autoPromoAllowed ? db.activePromotionForProduct(productId, PosSupport.now()) : java.util.Optional.<Map<String, Object>>empty();
            BigDecimal unitPrice = (BigDecimal) product.get("sale_price");
            BigDecimal gross = unitPrice.multiply(initialQty).setScale(0, RoundingMode.HALF_UP).setScale(2);
            BigDecimal discount = BigDecimal.ZERO;
            Long promoId = null;
            String promoCode = null;
            String promoName = null;

            if (promoOpt.isPresent()) {
                var promo = promoOpt.get();
                promoId = PosSupport.id(promo, "id");
                promoCode = (String) promo.get("code");
                promoName = (String) promo.get("name");
                BigDecimal percent = (BigDecimal) promo.get("discount_percent");
                discount = gross.multiply(percent).divide(new BigDecimal("100"), 0, RoundingMode.HALF_UP).setScale(2);
            }
            BigDecimal lineTotal = gross.subtract(discount);
            db.createItem(id, product, initialQty, discount, lineTotal, promoId, promoCode, promoName);
        }
        finishCartEdit(order);
    }

    private void available(Map<String, Object> product, BigDecimal quantity) {
        BigDecimal stock = ((BigDecimal) product.get("stock_quantity")).subtract((BigDecimal) product.get("reserved_quantity"));
        if (stock.compareTo(quantity) < 0) {
            throw new BusinessException("Tồn kho khả dụng không đủ cho sản phẩm " + product.get("name") + ".");
        }
    }

    private boolean refreshPrices(Map<String, Object> order, List<Map<String, Object>> items) {
        boolean changed = false;
        for (var item : items) {
            if (item.get("sale_price") instanceof BigDecimal price
                    && price.compareTo((BigDecimal) item.get("unit_price")) != 0) {
                BigDecimal quantity = (BigDecimal) item.get("quantity");
                db.repriceItem(PosSupport.id(item, "id"), price, quantity,
                        quantity.multiply(price).setScale(0, RoundingMode.HALF_UP).setScale(2));
                changed = true;
            }
        }
        if (changed) {
            // Reallocate order codes and invalidate manual approvals as for a quantity edit.
            finishCartEdit(order);
        }
        return changed;
    }

    private void updateQuantity(Map<String, Object> item, Map<String, Object> product, BigDecimal quantity, boolean autoPromoAllowed) {
        available(product, quantity);
        BigDecimal unitPrice = (BigDecimal) product.get("sale_price");
        BigDecimal gross = quantity.multiply(unitPrice).setScale(0, RoundingMode.HALF_UP).setScale(2);
        if (gross.compareTo(new BigDecimal("9999999999999999")) > 0) {
            throw new BusinessException("Thành tiền vượt giới hạn dữ liệu.");
        }

        long productId = PosSupport.id(product, "id");
        var promoOpt = autoPromoAllowed ? db.activePromotionForProduct(productId, PosSupport.now()) : java.util.Optional.<Map<String, Object>>empty();
        BigDecimal discount = BigDecimal.ZERO;
        Long promoId = null;
        String promoCode = null;
        String promoName = null;

        if (promoOpt.isPresent()) {
            var promo = promoOpt.get();
            promoId = PosSupport.id(promo, "id");
            promoCode = (String) promo.get("code");
            promoName = (String) promo.get("name");
            BigDecimal percent = (BigDecimal) promo.get("discount_percent");
            discount = gross.multiply(percent).divide(new BigDecimal("100"), 0, RoundingMode.HALF_UP).setScale(2);
        }
        BigDecimal lineTotal = gross.subtract(discount);
        if (unitPrice.compareTo((BigDecimal) item.get("unit_price")) != 0) {
            db.repriceItem(PosSupport.id(item, "id"), unitPrice, quantity, gross);
            if (promoId == null) return;
        }
        db.updateItemPromotion(PosSupport.id(item, "id"), quantity, discount, lineTotal, promoId, promoCode, promoName);
    }

    @Transactional
    public QuantityUpdate quantity(String username, long id, long itemId, String input, boolean confirmed) {
        var order = ownedOrder(username, id);
        editable(order);
        var items = db.items(id);
        var item = items.stream().filter(row -> PosSupport.id(row, "id") == itemId).findFirst()
                .orElseThrow(() -> new BusinessException("Dòng sản phẩm không thuộc đơn hàng."));
        var product = db.product(PosSupport.id(item, "product_id"), true).orElseThrow();
        int scale = ((Number) product.get("quantity_scale")).intValue();
        BigDecimal quantity = PosSupport.quantity(input, scale, "Số lượng");
        BigDecimal minQty = scale > 0 ? BigDecimal.ONE.movePointLeft(scale) : BigDecimal.ONE;
        String notice = null;
        if (quantity.signum() == 0) {
            if (!confirmed) {
                throw new BusinessException("Giảm về 0 cần xác nhận xóa dòng sản phẩm.");
            }
            db.removeItem(itemId);
        } else {
            if (!"ACTIVE".equals(product.get("status"))) {
                throw new BusinessException("Sản phẩm " + product.get("name")
                        + " đã ngừng bán. Vui lòng xóa sản phẩm khỏi đơn hàng.");
            }
            if (quantity.compareTo(minQty) < 0) {
                throw new BusinessException("Số lượng nhỏ nhất là " + minQty.stripTrailingZeros().toPlainString()
                        + "; chọn xóa dòng nếu không mua.");
            }
            BigDecimal previous = (BigDecimal) item.get("quantity");
            BigDecimal available = ((BigDecimal) product.get("stock_quantity"))
                    .subtract((BigDecimal) product.get("reserved_quantity"))
                    .setScale(scale, RoundingMode.DOWN);
            // Only a reduction may reconcile a stale cart; adding more must still be rejected.
            if (quantity.compareTo(previous) < 0 && quantity.compareTo(available) > 0) {
                if (available.compareTo(minQty) < 0) {
                    return new QuantityUpdate(previous,
                            "Sản phẩm đã hết hàng hoặc tồn khả dụng không đủ một đơn vị bán. Vui lòng xác nhận xóa dòng.", true);
                }
                quantity = available;
                notice = "Tồn kho khả dụng đã thay đổi. Số lượng " + product.get("name") + " được điều chỉnh từ "
                        + previous.stripTrailingZeros().toPlainString() + " xuống "
                        + quantity.stripTrailingZeros().toPlainString() + ". Tổng tiền đã được cập nhật.";
            }
            updateQuantity(item, product, quantity, isAutoPromoAllowed(order, items));
        }
        finishCartEdit(order);
        return new QuantityUpdate(quantity, notice, false);
    }

    private void recalculate(long order) {
        var items = db.items(order);
        BigDecimal subtotal = items.stream().map(row -> ((BigDecimal) row.get("quantity"))
                        .multiply((BigDecimal) row.get("unit_price")).setScale(0, RoundingMode.HALF_UP).setScale(2))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal discount = items.stream().map(row -> (BigDecimal) row.get("discount_amount"))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal total = items.stream().map(row -> (BigDecimal) row.get("line_total"))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (subtotal.compareTo(new BigDecimal("9999999999999999")) > 0
                || total.compareTo(new BigDecimal("9999999999999999")) > 0 || total.stripTrailingZeros().scale() > 0) {
            throw new BusinessException("Tổng tiền cần là số nguyên đồng trong giới hạn dữ liệu.");
        }
        db.totals(order, subtotal, discount, total);
    }

    @Transactional
    public void cancel(String username, long order, String reason, boolean confirmed) {
        editable(ownedOrder(username, order));
        if (!confirmed) {
            throw new BusinessException("Vui lòng xác nhận hủy đơn hàng.");
        }
        String text = reason == null ? "" : reason.strip();
        if (text.length() > 255) {
            throw new BusinessException("Lý do hủy tối đa 255 ký tự.");
        }
        db.cancel(order, text, PosSupport.now());
    }

    private String method(String value) {
        if (!"CASH".equals(value) && !"BANK_TRANSFER".equals(value)) {
            throw new BusinessException("Chỉ hỗ trợ tiền mặt hoặc chuyển khoản QR.");
        }
        return value;
    }

    private String reference(String value) {
        String result = PosSupport.text(value, "Mã tham chiếu ngân hàng", 100).toUpperCase(Locale.ROOT);
        if (!result.matches("[A-Z0-9][A-Z0-9._/-]{0,99}")) {
            throw new BusinessException("Mã tham chiếu chỉ gồm chữ, số và dấu . _ / -.");
        }
        return result;
    }

    @Transactional(noRollbackFor = BusinessException.class)
    public long pay(String username, long orderId, Forms.Payment form) {
        var order = ownedOrder(username, orderId);
        // Even an idempotent replay must not be accepted as a payment on a closed shift.
        requireOpen(db.shift(PosSupport.id(order, "shift_id")).orElseThrow());
        long actor = PosSupport.id(PosSupport.actor(db, username, "CASHIER"), "id");
        String method = method(form.method());
        BigDecimal received = PosSupport.money(form.received(), "Số tiền nhận");
        String key = PosSupport.requestKey(form.requestKey());
        String reference = "BANK_TRANSFER".equals(method) ? reference(form.reference()) : null;
        if (reference != null && (!Boolean.TRUE.equals(form.verified()) || !transfer.configured())) {
            throw new BusinessException("Cần cấu hình tài khoản nhận tiền và xác nhận đã kiểm tra tiền vào tài khoản cửa hàng.");
        }
        var replay = db.paymentByKey(key);
        if (replay.isPresent()) {
            var old = replay.get();
            if (PosSupport.id(old, "order_id") != orderId || !method.equals(old.get("method"))
                    || !"SUCCESS".equals(old.get("status"))
                    || received.compareTo((BigDecimal) old.get("amount_received")) != 0
                    || !java.util.Objects.equals(reference, old.get("bank_reference"))) {
                throw new BusinessException("Mã yêu cầu đã được sử dụng cho lần thanh toán khác.");
            }
            return PosSupport.id(db.invoiceForOrder(orderId).orElseThrow(), "id");
        }
        editable(order);
        List<Map<String, Object>> items = db.items(orderId);
        if (items.isEmpty()) {
            throw new BusinessException("Đơn hàng chưa có sản phẩm.");
        }
        var now = PosSupport.now();
        String mode = currentDiscountMode(order, items);
        if (isPromotionCodeMode(mode)) {
            if (removeUnavailableOrderPromotion(order, items, now)) {
                order = ownedOrder(username, orderId);
                throw new BusinessException("Mã ưu đãi đã hết hiệu lực. Đã gỡ mã và tính lại đơn thành "
                        + order.get("total_amount") + " VNĐ. Vui lòng kiểm tra số tiền mới trước khi thanh toán.");
            }
            validateStoredOrderPromotion(order, items, now);
        } else if (!"DIRECT_ITEM".equals(mode) && !"DIRECT_ORDER".equals(mode)) {
            boolean priceChanged = refreshOrderPromotions(orderId, items, now);
            if (priceChanged) {
                order = ownedOrder(username, orderId);
                items = db.items(orderId);
                throw new BusinessException("Khuyến mãi đã thay đổi hiệu lực. Đơn hàng đã được tính lại tổng mới ("
                        + order.get("total_amount") + " VNĐ). Vui lòng xác nhận trước khi thanh toán.");
            }
        }
        checkTotals(order, items);
        BigDecimal due = (BigDecimal) order.get("total_amount");
        if (form.expectedTotal() != null && due.compareTo(form.expectedTotal()) != 0) {
            throw new BusinessException("Tổng tiền đã thay đổi. Vui lòng kiểm tra lại trước khi thanh toán.");
        }
        if (received.compareTo(due) < 0 || (reference != null && received.compareTo(due) != 0)) {
            throw new BusinessException(reference == null ? "Số tiền khách đưa chưa đủ." : "Tiền chuyển khoản phải đúng số phải trả, không thiếu hoặc thừa.");
        }
        if (reference != null && db.referenceExists(reference)) {
            throw new BusinessException("Mã tham chiếu đã được sử dụng cho giao dịch khác.");
        }
        var sortedItems = items.stream()
                .sorted(java.util.Comparator.comparingLong(item -> PosSupport.id(item, "product_id")))
                .toList();
        var validated = new java.util.ArrayList<Map.Entry<Map<String, Object>, Map<String, Object>>>(sortedItems.size());
        for (var item : sortedItems) {
            var product = db.product(PosSupport.id(item, "product_id"), true).orElseThrow();
            if (!"ACTIVE".equals(product.get("status"))) {
                throw new BusinessException("Đơn có sản phẩm đã ngừng bán.");
            }
            // The controller reloads the draft on rejection. Never settle a stale price, even with enough cash.
            if (((BigDecimal) item.get("unit_price")).compareTo((BigDecimal) product.get("sale_price")) != 0) {
                throw new BusinessException("Giá bán đã thay đổi. Vui lòng kiểm tra lại đơn giá và tổng tiền trước khi thanh toán.");
            }
            BigDecimal quantity = (BigDecimal) item.get("quantity");
            available(product, quantity);
            validated.add(Map.entry(item, product));
        }
        for (var entry : validated) {
            var item = entry.getKey();
            var product = entry.getValue();
            db.deductStock(PosSupport.id(product, "id"), (BigDecimal) item.get("quantity"), now);
            db.movement(item, now);
        }
        long payment = db.createPayment(orderId, method, "SUCCESS", due, received, received.subtract(due), key,
                reference, actor, now);
        db.markPaid(orderId, now);
        return db.createInvoice(orderId, payment, actor, PosSupport.number("HD-"), now);
    }

    @Transactional
    public void applyPromotionCode(String username, long orderId, String promotionCode, boolean confirmed) {
        var order = ownedOrder(username, orderId);
        editable(order);
        var items = db.items(orderId);
        if (items.isEmpty()) {
            throw new BusinessException("Đơn hàng chưa có sản phẩm.");
        }
        String code = PosSupport.text(promotionCode, "Mã khuyến mãi", 20).toUpperCase(Locale.ROOT);
        var now = PosSupport.now();
        BigDecimal subtotal = orderGrossSubtotal(items);
        var promo = db.promotionByCode(code)
                .filter(p -> "ORDER".equals(p.get("apply_scope")))
                .orElseThrow(() -> new BusinessException("Không tìm thấy mã khuyến mãi toàn đơn."));
        if (!"ENABLED".equals(promo.get("lifecycle_status"))
                || now.before((java.sql.Timestamp) promo.get("starts_at"))
                || !now.before((java.sql.Timestamp) promo.get("ends_at"))) {
            throw new BusinessException("Mã khuyến mãi chưa đến hạn hoặc đã hết hiệu lực.");
        }
        int minQty = promo.get("min_quantity") instanceof Number n ? n.intValue() : 0;
        BigDecimal totalQty = items.stream().map(i -> (BigDecimal) i.get("quantity"))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (totalQty.compareTo(BigDecimal.valueOf(minQty)) < 0) {
            throw new BusinessException("Đơn hàng cần tối thiểu " + minQty + " sản phẩm để áp dụng mã khuyến mãi này.");
        }
        BigDecimal percent = (BigDecimal) promo.get("discount_percent");
        BigDecimal discount = subtotal.multiply(percent).divide(new BigDecimal("100"), 0, RoundingMode.HALF_UP).setScale(2);
        if (discount.signum() <= 0 || discount.compareTo(subtotal) > 0) {
            throw new BusinessException("Mức giảm của khuyến mãi không hợp lệ.");
        }
        String currentMode = currentDiscountMode(order, items);
        if (!"NONE".equals(currentMode) && !confirmed) {
            throw new BusinessException("Đơn hàng đang áp dụng ưu đãi khác. Vui lòng xác nhận thay thế (không cộng dồn).");
        }
        clearDiscounts(orderId, items);
        allocateOrderDiscount(items, discount);
        db.orderDiscount(orderId, "PROMOTION_CODE", code, null);
        recalculate(orderId);
    }

    @Transactional
    public void applyDirectDiscount(String username, long orderId, Forms.DirectDiscount form) {
        var order = ownedOrder(username, orderId);
        editable(order);
        var items = db.items(orderId);
        if (items.isEmpty()) {
            throw new BusinessException("Đơn hàng chưa có sản phẩm.");
        }

        String scope = form.scope() == null ? "ORDER" : form.scope().strip().toUpperCase(Locale.ROOT);
        String type = form.type() == null ? "PERCENT" : form.type().strip().toUpperCase(Locale.ROOT);
        if (!"ORDER".equals(scope) && !"ITEM".equals(scope)) {
            throw new BusinessException("Phạm vi giảm giá không hợp lệ.");
        }
        if (!"PERCENT".equals(type) && !"AMOUNT".equals(type)) {
            throw new BusinessException("Loại giảm giá không hợp lệ.");
        }
        BigDecimal rawValue = parsePositiveDecimal(form.value(), "Giá trị giảm");
        if ("PERCENT".equals(type) && rawValue.compareTo(new BigDecimal("100")) > 0) {
            throw new BusinessException("Phần trăm giảm giá phải nằm trong khoảng lớn hơn 0 đến 100.");
        }

        BigDecimal orderSubtotal = orderGrossSubtotal(items);
        Map<String, Object> targetItem = null;
        BigDecimal targetGross = orderSubtotal;
        if ("ITEM".equals(scope)) {
            if (form.itemId() == null) {
                throw new BusinessException("Vui lòng chọn dòng sản phẩm cần giảm giá.");
            }
            targetItem = items.stream()
                    .filter(row -> PosSupport.id(row, "id") == form.itemId())
                    .findFirst()
                    .orElseThrow(() -> new BusinessException("Dòng sản phẩm không thuộc đơn hàng."));
            targetGross = itemGross(targetItem);
        }

        BigDecimal totalDiscount = "PERCENT".equals(type)
                ? targetGross.multiply(rawValue).divide(new BigDecimal("100"), 0, RoundingMode.HALF_UP).setScale(2)
                : rawValue.setScale(0, RoundingMode.HALF_UP).setScale(2);

        if (totalDiscount.signum() <= 0 || totalDiscount.compareTo(targetGross) > 0) {
            throw new BusinessException("Giá trị giảm không hợp lệ hoặc làm số tiền phải trả bị âm.");
        }


        String currentMode = currentDiscountMode(order, items);
        if (!"NONE".equals(currentMode) && !Boolean.TRUE.equals(form.confirmed())) {
            throw new BusinessException("Đơn hàng đang áp dụng ưu đãi khác. Vui lòng xác nhận thay thế (không cộng dồn).");
        }

        BigDecimal approvalBase = "ITEM".equals(scope) ? targetGross : orderSubtotal;
        BigDecimal cashierLimit = approvalBase.multiply(CASHIER_DISCOUNT_LIMIT_RATE)
                .setScale(0, RoundingMode.HALF_UP).setScale(2);
        Long approvedBy = null;
        if (totalDiscount.compareTo(cashierLimit) > 0) {
            approvedBy = verifyManagerApproval(form.managerUsername(), form.managerPassword());
        }

        clearDiscounts(orderId, items);
        if ("ORDER".equals(scope)) {
            allocateOrderDiscount(items, totalDiscount);
            db.orderDiscount(orderId, "DIRECT_ORDER", null, approvedBy);
        } else {
            BigDecimal lineTotal = targetGross.subtract(totalDiscount);
            db.updateItemPromotion(PosSupport.id(targetItem, "id"), (BigDecimal) targetItem.get("quantity"),
                    totalDiscount, lineTotal, null, null, null);
            db.orderDiscount(orderId, "DIRECT_ITEM", null, approvedBy);
        }
        recalculate(orderId);
    }

    @Transactional
    public void clearOrderDiscount(String username, long orderId) {
        var order = ownedOrder(username, orderId);
        editable(order);
        var items = db.items(orderId);
        clearDiscounts(orderId, items);
        recalculate(orderId);
    }

    private Long verifyManagerApproval(String managerUsername, String managerPassword) {
        String username = managerUsername == null ? "" : managerUsername.strip();
        String password = managerPassword == null ? "" : managerPassword;
        if (username.isEmpty() || password.isEmpty()) {
            throw new BusinessException("Khoản giảm vượt hạn mức 10% của Thu ngân. Cần Quản lý ca phê duyệt.");
        }
        var manager = db.account(username, true)
                .filter(acc -> "ACTIVE".equals(acc.get("status")) && "MANAGER".equals(acc.get("role_code")))
                .orElseThrow(() -> new BusinessException("Tài khoản phê duyệt không hợp lệ hoặc không có quyền Quản lý."));
        String hash = (String) manager.get("password_hash");
        if (password.isBlank()) {
            throw new BusinessException("Chưa nhận được mật khẩu Quản lý ca. Vui lòng nhập lại.");
        }
        if (hash == null || !passwordEncoder.matches(password, hash)) {
            throw new BusinessException("Mật khẩu phê duyệt của Quản lý ca không chính xác.");
        }
        return PosSupport.id(manager, "id");
    }

    private BigDecimal parsePositiveDecimal(String input, String label) {
        try {
            BigDecimal val = new BigDecimal(input == null ? "" : input.strip());
            if (val.signum() <= 0 || val.compareTo(new BigDecimal("9999999999999999")) > 0) {
                throw new NumberFormatException();
            }
            return val;
        } catch (NumberFormatException ex) {
            throw new BusinessException(label + " phải là số dương hợp lệ.");
        }
    }

    private BigDecimal itemGross(Map<String, Object> item) {
        return ((BigDecimal) item.get("quantity")).multiply((BigDecimal) item.get("unit_price"))
                .setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal orderGrossSubtotal(List<Map<String, Object>> items) {
        return items.stream().map(this::itemGross).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private boolean isAutoPromoAllowed(Map<String, Object> order, List<Map<String, Object>> items) {
        String mode = currentDiscountMode(order, items);
        return "NONE".equals(mode) || "AUTO_PROMO".equals(mode);
    }

    private String currentDiscountMode(Map<String, Object> order, List<Map<String, Object>> items) {
        Object rawMode = order.get("discount_mode");
        if (rawMode != null && !"NONE".equals(rawMode.toString())) {
            return rawMode.toString();
        }
        boolean hasPromo = items.stream().anyMatch(row ->
                row.get("promotion_id") != null || ((BigDecimal) row.get("discount_amount")).signum() != 0);
        return hasPromo ? "AUTO_PROMO" : "NONE";
    }

    private void clearDiscounts(long orderId, List<Map<String, Object>> items) {
        for (var item : items) {
            BigDecimal gross = itemGross(item);
            db.updateItemPromotion(PosSupport.id(item, "id"), (BigDecimal) item.get("quantity"),
                    BigDecimal.ZERO, gross, null, null, null);
        }
        db.orderDiscount(orderId, "NONE", null, null);
    }

    private void allocateOrderDiscount(List<Map<String, Object>> items, BigDecimal totalDiscount) {
        writeDiscountPlan(OrderDiscountAllocator.allocate(items, totalDiscount));
    }

    private void writeDiscountPlan(List<OrderDiscountAllocator.Allocation> plan) {
        for (var allocation : plan) {
            var item = allocation.item();
            db.updateItemPromotion(PosSupport.id(item, "id"), (BigDecimal) item.get("quantity"),
                    allocation.discount(), allocation.total(), null, null, null);
        }
    }

    private void validateStoredOrderPromotion(Map<String, Object> order, List<Map<String, Object>> items,
                                      java.sql.Timestamp now) {
        String code = (String) order.get("promotion_code_snapshot");
        var promo = db.promotionByCode(code).filter(p -> "ORDER".equals(p.get("apply_scope")))
                .orElseThrow(() -> new BusinessException("Mã khuyến mãi không còn khả dụng."));
        if (!"ENABLED".equals(promo.get("lifecycle_status"))
                || now.before((java.sql.Timestamp) promo.get("starts_at"))
                || !now.before((java.sql.Timestamp) promo.get("ends_at"))) {
            throw new BusinessException("Mã khuyến mãi đã hết hiệu lực.");
        }
        int minimum = promo.get("min_quantity") instanceof Number n ? n.intValue() : 0;
        BigDecimal quantity = items.stream().map(i -> (BigDecimal) i.get("quantity")).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (quantity.compareTo(BigDecimal.valueOf(minimum)) < 0) throw new BusinessException("Đơn hàng không còn đủ điều kiện áp dụng mã.");
        BigDecimal discount = orderGrossSubtotal(items).multiply((BigDecimal) promo.get("discount_percent"))
                .divide(new BigDecimal("100"), 0, RoundingMode.HALF_UP).setScale(2);
        for (var allocation : OrderDiscountAllocator.allocate(items, discount)) {
            var item = allocation.item();
            if (allocation.discount().compareTo((BigDecimal) item.get("discount_amount")) != 0
                    || allocation.total().compareTo((BigDecimal) item.get("line_total")) != 0) {
                throw new BusinessException("Mã khuyến mãi đã thay đổi. Vui lòng áp dụng lại và kiểm tra số tiền trước khi thanh toán.");
            }
        }
    }

    private void finishCartEdit(Map<String, Object> order) {
        String mode = String.valueOf(order.getOrDefault("discount_mode", "NONE"));
        long id = PosSupport.id(order, "id");
        if (isPromotionCodeMode(mode)) {
            var items = db.items(id);
            var promoOption = db.promotionByCode((String) order.get("promotion_code_snapshot"))
                    .filter(p -> "ORDER".equals(p.get("apply_scope")));
            List<OrderDiscountAllocator.Allocation> plan = null;
            try {
                if (promoOption.isPresent()) {
                    var promo = promoOption.get();
                    var now = PosSupport.now();
                    int min = promo.get("min_quantity") instanceof Number n ? n.intValue() : 0;
                    BigDecimal qty = items.stream().map(i -> (BigDecimal) i.get("quantity")).reduce(BigDecimal.ZERO, BigDecimal::add);
                    if ("ENABLED".equals(promo.get("lifecycle_status"))
                            && !now.before((java.sql.Timestamp) promo.get("starts_at"))
                            && now.before((java.sql.Timestamp) promo.get("ends_at"))
                            && qty.compareTo(BigDecimal.valueOf(min)) >= 0) {
                        BigDecimal amount = orderGrossSubtotal(items).multiply((BigDecimal) promo.get("discount_percent"))
                                .divide(new BigDecimal("100"), 0, RoundingMode.HALF_UP).setScale(2);
                        plan = OrderDiscountAllocator.allocate(items, amount);
                    }
                }
            } catch (BusinessException invalidPromotion) {
                // Editing the cart can remove the eligible product or the minimum order value.
            }
            if (plan != null) {
                writeDiscountPlan(plan);
            } else {
                clearDiscounts(id, items);
                refreshOrderPromotions(id, items, PosSupport.now());
            }
        } else if ("DIRECT_ORDER".equals(mode) || "DIRECT_ITEM".equals(mode)) {
            var items = db.items(id);
            clearDiscounts(id, items);
            refreshOrderPromotions(id, items, PosSupport.now());
        }
        recalculate(id);
    }

    /** Expired or disabled order promotions are removed; automatic product promotions are recalculated. */
    private boolean isPromotionCodeMode(String mode) {
        return "PROMOTION_CODE".equals(mode) || "COUPON".equals(mode);
    }

    private boolean removeUnavailableOrderPromotion(Map<String, Object> order, List<Map<String, Object>> items,
                                                     java.sql.Timestamp now) {
        String code = (String) order.get("promotion_code_snapshot");
        var promoOption = code == null ? java.util.Optional.<Map<String, Object>>empty()
                : db.promotionByCode(code).filter(p -> "ORDER".equals(p.get("apply_scope")));
        boolean unavailable = promoOption.isEmpty();
        if (promoOption.isPresent()) {
            var row = promoOption.get();
            unavailable = !"ENABLED".equals(row.get("lifecycle_status"))
                    || now.before((java.sql.Timestamp) row.get("starts_at"))
                    || !now.before((java.sql.Timestamp) row.get("ends_at"));
        }
        if (!unavailable) return false;
        long orderId = PosSupport.id(order, "id");
        clearDiscounts(orderId, items);
        refreshOrderPromotions(orderId, items, now);
        recalculate(orderId);
        return true;
    }

    private boolean refreshOrderPromotions(long orderId, List<Map<String, Object>> items, Object now) {
        boolean changed = false;
        for (var item : items) {
            long productId = PosSupport.id(item, "product_id");
            var promoOpt = db.activePromotionForProduct(productId, now);
            BigDecimal quantity = (BigDecimal) item.get("quantity");
            BigDecimal unitPrice = (BigDecimal) item.get("unit_price");
            BigDecimal gross = quantity.multiply(unitPrice).setScale(2, RoundingMode.HALF_UP);

            BigDecimal newDiscount = BigDecimal.ZERO;
            Long newPromoId = null;
            String newPromoCode = null;
            String newPromoName = null;

            if (promoOpt.isPresent()) {
                var promo = promoOpt.get();
                newPromoId = PosSupport.id(promo, "id");
                newPromoCode = (String) promo.get("code");
                newPromoName = (String) promo.get("name");
                BigDecimal percent = (BigDecimal) promo.get("discount_percent");
                newDiscount = gross.multiply(percent).divide(new BigDecimal("100"), 0, RoundingMode.HALF_UP).setScale(2);
            }
            BigDecimal newLineTotal = gross.subtract(newDiscount);

            Long oldPromoId = item.get("promotion_id") == null ? null : PosSupport.id(item, "promotion_id");
            BigDecimal oldDiscount = (BigDecimal) item.get("discount_amount");

            if (!java.util.Objects.equals(oldPromoId, newPromoId) || oldDiscount.compareTo(newDiscount) != 0) {
                db.updateItemPromotion(PosSupport.id(item, "id"), quantity, newDiscount, newLineTotal,
                        newPromoId, newPromoCode, newPromoName);
                changed = true;
            }
        }
        if (changed) {
            recalculate(orderId);
            return true;
        }
        var currentOrder = db.order(orderId, false).orElse(null);
        if (currentOrder != null) {
            BigDecimal sumDiscount = items.stream()
                    .map(row -> (BigDecimal) row.get("discount_amount"))
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal sumTotal = items.stream()
                    .map(row -> (BigDecimal) row.get("line_total"))
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            if (((BigDecimal) currentOrder.get("discount_amount")).compareTo(sumDiscount) != 0
                    || ((BigDecimal) currentOrder.get("total_amount")).compareTo(sumTotal) != 0) {
                recalculate(orderId);
                return true;
            }
        }
        return false;
    }

    private void checkTotals(Map<String, Object> order, List<Map<String, Object>> items) {
        BigDecimal subtotal = BigDecimal.ZERO;
        BigDecimal discount = BigDecimal.ZERO;
        BigDecimal total = BigDecimal.ZERO;
        for (var item : items) {
            BigDecimal gross = ((BigDecimal) item.get("quantity")).multiply((BigDecimal) item.get("unit_price"))
                    .setScale(2, RoundingMode.HALF_UP);
            BigDecimal reduction = (BigDecimal) item.get("discount_amount");
            BigDecimal line = (BigDecimal) item.get("line_total");
            if (gross.signum() <= 0 || reduction.signum() < 0 || reduction.compareTo(gross) > 0
                    || line.compareTo(gross.subtract(reduction)) != 0) {
                throw new BusinessException("Dữ liệu dòng hàng không hợp lệ, chưa thể thanh toán.");
            }
            subtotal = subtotal.add(gross);
            discount = discount.add(reduction);
            total = total.add(line);
        }
        if (subtotal.compareTo((BigDecimal) order.get("subtotal_amount")) != 0
                || discount.compareTo((BigDecimal) order.get("discount_amount")) != 0
                || total.compareTo((BigDecimal) order.get("total_amount")) != 0
                || total.compareTo(subtotal.subtract(discount)) != 0) {
            throw new BusinessException("Tổng đơn hàng không khớp các dòng, chưa thể thanh toán.");
        }
    }

    @Transactional
    public void fail(String username, long orderId, String method, String requestKey) {
        var order = ownedOrder(username, orderId);
        requireOpen(db.shift(PosSupport.id(order, "shift_id")).orElseThrow());
        String key = PosSupport.requestKey(requestKey);
        method(method);
        var replay = db.paymentByKey(key);
        if (replay.isPresent()) {
            var old = replay.get();
            if (PosSupport.id(old, "order_id") == orderId && "FAILED".equals(old.get("status")) && method.equals(old.get("method"))) {
                return;
            }
            throw new BusinessException("Mã yêu cầu đã được sử dụng.");
        }
        editable(order);
        db.createPayment(orderId, method, "FAILED", order.get("total_amount"), BigDecimal.ZERO, BigDecimal.ZERO,
                key, null, null, PosSupport.now());
    }

    @Transactional
    public Map<String, Object> invoice(String username, long id) {
        var actor = PosSupport.actor(db, username, null);
        var invoice = db.invoice(id).orElseThrow(() -> new BusinessException("Hóa đơn không tồn tại."));
        if (!"MANAGER".equals(actor.get("role_code")) && !"ADMIN".equals(actor.get("role_code"))
                && PosSupport.id(invoice, "issued_by") != PosSupport.id(actor, "id")) {
            throw new AccessDeniedException("Không có quyền xem hóa đơn này.");
        }
        invoice.put("items", db.items(PosSupport.id(invoice, "order_id")));
        return invoice;
    }
}

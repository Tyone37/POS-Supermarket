package pos.service;

import static pos.dto.Returns.Status.APPROVED;
import static pos.dto.Returns.Status.BANK_PAID;
import static pos.dto.Returns.Status.BANK_PENDING;
import static pos.dto.Returns.Status.CANCELLED;
import static pos.dto.Returns.Status.COMPLETED;
import static pos.dto.Returns.Status.DRAFT;
import static pos.service.ReturnAmounts.UNUSED;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import pos.dto.Returns;
import pos.dto.Returns.DraftInput;
import pos.dto.Returns.OriginalLine;
import pos.dto.Returns.Replacement;
import pos.dto.Returns.ReturnLine;
import pos.dto.Returns.Source;
import pos.dto.Returns.Used;
import pos.dto.ShiftInvoice;
import pos.entity.RefundPaymentEntity;
import pos.entity.ReturnItemEntity;
import pos.entity.ReturnReceiptEntity;
import pos.exception.BusinessException;
import pos.repository.PosRepository;
import pos.repository.ReturnRepository;

@Service
@Transactional(isolation = Isolation.READ_COMMITTED)
public class ReturnService {
    private static final String CASH = "CASH";
    private static final String BANK = "BANK_TRANSFER";
    private static final int REPLACEMENT_LIMIT = 30;
    private final ReturnRepository returns;
    private final PosRepository pos;
    private final Clock clock;

    public ReturnService(ReturnRepository returns, PosRepository pos, Clock clock) {
        this.returns = returns;
        this.pos = pos;
        this.clock = clock;
    }

    public record ReplacementSuggestion(String code, String name, String imageUrl) { }

    @Transactional(readOnly = true)
    public List<ReplacementSuggestion> suggestReplacements(String username, String query) {
        cashier(username, false);
        String term = PosSupport.normalized(query);
        if (term.isBlank() || term.length() > 200) return List.of();
        return pos.products(null).stream()
                .filter(row -> "ACTIVE".equals(row.get("status")))
                .filter(row -> PosSupport.normalized((String) row.get("name")).contains(term)
                        || PosSupport.normalized((String) row.get("code")).contains(term)
                        || PosSupport.normalized((String) row.get("barcode")).contains(term))
                .limit(8)
                .map(row -> new ReplacementSuggestion((String) row.get("code"), (String) row.get("name"),
                        (String) row.get("image_url")))
                .toList();
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Returns.Lookup lookup(String username, String number) {
        cashier(username, false);
        var invoice = returns.sourceByNumber(PosSupport.text(number, "Mã hóa đơn", 30)).orElseThrow(ReturnService::missingInvoice);
        eligible(invoice);
        return lookup(invoice);
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Returns.Lookup editLookup(String username, long invoiceId, long receiptId) {
        var receipt = owned(invoiceId, receiptId, cashier(username, false));
        requireEditable(receipt);
        var invoice = returns.sourceByNumber(returns.invoiceNumber(invoiceId)).orElseThrow(ReturnService::missingInvoice);
        eligible(invoice);
        return lookup(invoice);
    }

    private Returns.Lookup lookup(Source invoice) {
        var used = returns.completedLines(invoice.id());
        var lines = returns.originalLines(invoice.orderId()).stream()
                .map(original -> new Returns.AvailableLine(original,
                        original.quantity().subtract(used.getOrDefault(original.id(), UNUSED).quantity())))
                .toList();
        return new Returns.Lookup(invoice, lines);
    }

    @Transactional(readOnly = true)
    public List<Returns.Receipt> list(String username, boolean managerView) {
        var receipts = managerView ? managerQueue(username) : returns.cashierReceipts(cashier(username, false));
        return receipts.stream().map(this::summary).toList();
    }

    private List<ReturnReceiptEntity> managerQueue(String username) {
        manager(username, false);
        return returns.managerQueue();
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Returns.Detail detail(String username, long invoiceId, long receiptId, boolean managerView) {
        long actor = managerView ? manager(username, false) : cashier(username, false);
        var receipt = managerView ? receipt(invoiceId, receiptId) : owned(invoiceId, receiptId, actor);
        var invoice = returns.sourceByNumber(returns.invoiceNumber(invoiceId)).orElseThrow(ReturnService::missingInvoice);
        var lines = originalIndex(invoice);
        var returned = returns.items(receiptId).stream().map(item -> line(item, lines)).toList();
        boolean bankReview = managerView && receipt.status() == BANK_PENDING;
        return new Returns.Detail(summary(receipt), returned, returns.replacements(receiptId),
                bankReview, bankReview && Objects.equals(receipt.approvedBy(), actor));
    }

    public long create(String username, long invoiceId, DraftInput input) {
        Source invoice = lockInvoice(invoiceId);
        long cashier = cashier(username, true);
        String key = PosSupport.requestKey(input.requestKey());
        if (!invoice.number().equalsIgnoreCase(PosSupport.text(input.invoiceNo(), "Mã hóa đơn", 30))) {
            throw missingInvoice();
        }
        String fingerprint = fingerprint(input);
        var prior = returns.existing(invoiceId, cashier, key);
        if (prior.isPresent()) {
            if (!fingerprint.equals(prior.get().requestFingerprint())) {
                throw new BusinessException("Mã yêu cầu đã dùng cho nội dung khác. Vui lòng mở lại phiếu.");
            }
            return prior.get().getId();
        }
        eligible(invoice);
        long shiftId = openShiftForNewDraft(cashier);
        var plan = draft(invoice, input);
        var receipt = new ReturnReceiptEntity(PosSupport.number("PT-"), invoiceId, cashier, shiftId, key,
                fingerprint, now());
        applyDraft(receipt, plan);
        returns.save(receipt);
        returns.replaceLines(receipt.getId(), plan.returned(), plan.replacements());
        return receipt.getId();
    }

    public void edit(String username, long invoiceId, long receiptId, DraftInput input) {
        Source invoice = lockInvoice(invoiceId);
        var receipt = owned(invoiceId, receiptId, cashier(username, true));
        requireVersion(receipt, input.version());
        requireEditable(receipt);
        openShift(receipt.shiftId(), receipt.cashierId());
        eligible(invoice);
        var plan = draft(invoice, input);
        applyDraft(receipt, plan);
        returns.replaceLines(receiptId, plan.returned(), plan.replacements());
    }

    public void cancel(String username, long invoiceId, long receiptId, Integer version) {
        lockInvoice(invoiceId);
        var receipt = owned(invoiceId, receiptId, cashier(username, true));
        requireVersion(receipt, version);
        if (receipt.status() == CANCELLED) {
            return;
        }
        requireEditable(receipt);
        receipt.cancel();
    }

    public void approve(String username, long invoiceId, long receiptId, Integer version) {
        Source invoice = lockInvoice(invoiceId);
        long actor = manager(username, false);
        var receipt = receipt(invoiceId, receiptId);
        requireVersion(receipt, version);
        if (receipt.status() != DRAFT) {
            if (Objects.equals(receipt.approvedBy(), actor) && Objects.equals(receipt.approvedVersion(), version)) {
                return;
            }
            throw new BusinessException("Phiếu đã được xử lý. Vui lòng tải lại thông tin phiếu.");
        }
        var shift = lockCashierShift(receipt);
        manager(username, true);
        var work = revalidate(invoice, receipt);
        var settlement = settlement(receipt);
        boolean bankPending = settlement.bankRefund().signum() > 0;
        Timestamp now = now();
        if (bankPending) {
            requireCashAvailability(receipt, shift, settlement.cashRefund());
            reserve(work, now, 1);
        }
        receipt.approve(actor, now, bankPending);
        if (bankPending) {
            returns.openRefund(receipt, BANK, settlement.bankRefund(), now);
            if (settlement.cashRefund().signum() > 0) {
                returns.openRefund(receipt, CASH, settlement.cashRefund(), now);
            }
        }
    }

    public void reject(String username, long invoiceId, long receiptId, Integer version, String reason) {
        String rejectionReason = PosSupport.text(reason, "Lý do từ chối", 255);
        lockInvoice(invoiceId);
        long actor = manager(username, true);
        var receipt = receipt(invoiceId, receiptId);
        requireVersion(receipt, version);
        if (receipt.status() != DRAFT) {
            throw new BusinessException("Chỉ có thể từ chối phiếu đang chờ duyệt.");
        }
        receipt.reject(actor, now(), rejectionReason);
    }

    public void confirmBank(String username, long invoiceId, long receiptId, Integer version,
                            String bankReference, boolean verified) {
        lockInvoice(invoiceId);
        var receipt = receipt(invoiceId, receiptId);
        long actor = manager(username, false);
        requireApprovedVersion(receipt, version);
        String reference = bankReference(bankReference);
        if (receipt.status() == BANK_PAID || receipt.status() == COMPLETED) {
            if (!reference.equals(bankRefund(receipt).bankReference())) {
                throw new BusinessException("Phiếu đã xác nhận với mã giao dịch khác.");
            }
            return;
        }
        if (receipt.status() != BANK_PENDING || !verified) {
            throw new BusinessException("Chỉ xác nhận phiếu chờ hoàn khoản sau khi đã kiểm tra giao dịch.");
        }
        lockCashierShift(receipt);
        manager(username, true);
        if (returns.bankReferenceUsed(reference)) {
            throw new BusinessException("Mã giao dịch hoàn khoản đã dùng cho phiếu khác.");
        }
        bankRefund(receipt).confirm(actor, reference, now());
        // Commit the bank evidence before the cashier performs any remaining POS work.
        receipt.bankPaid();
    }

    public void releaseBank(String username, long invoiceId, long receiptId, Integer version, boolean noTransfer) {
        Source invoice = lockInvoice(invoiceId);
        var receipt = receipt(invoiceId, receiptId);
        long actor = manager(username, false);
        requireApprovedVersion(receipt, version);
        if (receipt.status() != BANK_PENDING || !noTransfer) {
            throw new BusinessException("Chỉ gỡ giữ chỗ khi đã xác minh chưa chuyển tiền.");
        }
        lockCashierShift(receipt);
        manager(username, true);
        Timestamp now = now();
        reserve(approvedWork(invoice, receipt), now, -1);
        bankRefund(receipt).fail(actor, now);
        if (settlement(receipt).cashRefund().signum() > 0) {
            cashReservation(receipt).fail(actor, now);
        }
        receipt.revise(receipt.reason(), receipt.returnAmount(), receipt.bankFunding(), receipt.replacementTotal());
    }

    public void finish(String username, long invoiceId, long receiptId, Integer version,
                       String cashReceived, boolean verified) {
        Source invoice = lockInvoice(invoiceId);
        long cashier = cashier(username, true);
        var receipt = owned(invoiceId, receiptId, cashier);
        requireVersion(receipt, version);
        if (receipt.status() == COMPLETED) {
            return;
        }
        if (!Objects.equals(receipt.approvedVersion(), version)
                || (receipt.status() != APPROVED && receipt.status() != BANK_PAID)) {
            throw new BusinessException("Phiên bản phiếu này chưa được duyệt hoặc đang chờ xác nhận chuyển khoản.");
        }
        var shift = openShift(receipt.shiftId(), cashier);
        var settlement = settlement(receipt);
        requireCashVerification(settlement, cashReceived, verified);
        boolean reserved = receipt.status() == BANK_PAID;
        var work = reserved ? approvedWork(invoice, receipt) : revalidate(invoice, receipt);
        Timestamp now = now();
        if (settlement.cashRefund().signum() > 0) {
            requireCashAvailability(receipt, shift, settlement.cashRefund());
            var cash = reserved ? cashReservation(receipt) : returns.openRefund(receipt, CASH, settlement.cashRefund(), now);
            cash.confirm(cashier, null, now);
        }
        complete(receipt, work, now, reserved);
    }

    private void complete(ReturnReceiptEntity receipt, Work work, Timestamp now, boolean reserved) {
        if (reserved) {
            reserve(work, now, -1);
        }
        work.items().forEach(item -> returns.restock(item, work.originals().get(item.orderItemId()), now));
        if (!work.replacements().isEmpty()) {
            issueReplacement(receipt, work, now);
        }
        receipt.complete(now);
    }

    private void issueReplacement(ReturnReceiptEntity receipt, Work work, Timestamp now) {
        var settlement = settlement(receipt);
        String key = "exchange:" + receipt.getId();
        long order = pos.createOrder(receipt.shiftId(), PosSupport.number("DH-"), key, now);
        for (var item : work.replacements()) {
            var snapshot = Map.<String, Object>of("id", item.productId(), "code", item.code(), "name", item.name(),
                    "barcode", item.barcode(), "unit_code", item.unit(), "sale_price", item.price());
            pos.createItem(order, snapshot, item.quantity(), BigDecimal.ZERO, item.amount(), null, null, null);
        }
        pos.totals(order, receipt.replacementTotal(), BigDecimal.ZERO, receipt.replacementTotal());
        for (var item : pos.invoiceItems(order)) {
            pos.deductStock(PosSupport.id(item, "product_id"), item.get("quantity"), now);
            pos.movement(item, now);
        }
        // The payment row is the cash leg. Exchange credit has its own settlement record.
        long payment = pos.createPayment(order, "EXCHANGE", "SUCCESS", settlement.cashDue(), settlement.cashDue(),
                BigDecimal.ZERO, key, null, receipt.cashierId(), now);
        pos.markPaid(order, now);
        long invoice = pos.createInvoice(order, payment, receipt.cashierId(), PosSupport.number("HD-"), now);
        returns.recordExchange(receipt.getId(), invoice, settlement);
    }

    private void reserve(Work work, Timestamp now, int direction) {
        for (var item : work.replacements()) {
            BigDecimal reserve = reservation(work, item);
            if (reserve.signum() > 0) {
                returns.adjustReservation(item.productId(), direction > 0 ? reserve : reserve.negate(), now);
            }
        }
    }

    private BigDecimal reservation(Work work, Replacement item) {
        return item.quantity().subtract(restockQuantity(work, item.productId())).max(BigDecimal.ZERO);
    }

    private BigDecimal restockQuantity(Work work, long productId) {
        return work.items().stream().filter(i -> work.originals().get(i.orderItemId()).productId() == productId)
                .map(ReturnItemEntity::quantity).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private Work revalidate(Source invoice, ReturnReceiptEntity receipt) {
        eligible(invoice);
        if (returns.bankInProgress(invoice.id())) {
            throw new BusinessException("Hóa đơn đang có phiếu hoàn khoản chờ hoàn tất.");
        }
        var work = approvedWork(invoice, receipt);
        var used = returns.completedLines(invoice.id());
        for (var item : work.items()) {
            var original = work.originals().get(item.orderItemId());
            BigDecimal current = ReturnAmounts.amount(original, used.getOrDefault(original.id(), UNUSED), item.quantity());
            if (current.compareTo(item.amount()) != 0) {
                throw new BusinessException("Giá trị trả đã thay đổi. Hãy chỉnh sửa phiếu và xin duyệt lại.");
            }
        }
        if (ReturnAmounts.bankFunding(invoice, used, receipt.returnAmount()).compareTo(receipt.bankFunding()) != 0) {
            throw new BusinessException("Số tiền theo phương thức hoàn đã thay đổi. Hãy xin duyệt lại.");
        }
        for (var item : work.replacements()) {
            var product = work.products().get(item.productId());
            if (!"ACTIVE".equals(product.get("status"))
                    || item.price().compareTo(money(product, "sale_price")) != 0
                    || !item.unit().equals(product.get("unit_code"))
                    || !item.barcode().equals(product.get("barcode"))
                    || !item.code().equals(product.get("code"))
                    || !item.name().equals(product.get("name"))
                    || item.quantity().stripTrailingZeros().scale() > PosSupport.id(product, "quantity_scale")) {
                throw new BusinessException("Sản phẩm đổi đã thay đổi. Hãy cập nhật phiếu và xin duyệt lại.");
            }
            BigDecimal available = money(product, "stock_quantity").subtract(money(product, "reserved_quantity"));
            if (available.compareTo(reservation(work, item)) < 0) {
                throw new BusinessException("Không đủ tồn kho cho sản phẩm đổi " + item.name() + ".");
            }
        }
        for (var product : work.products().entrySet()) {
            if (money(product.getValue(), "stock_quantity").add(restockQuantity(work, product.getKey()))
                    .compareTo(ReturnAmounts.MAX_QUANTITY) > 0) {
                throw new BusinessException("Số lượng nhập lại vượt giới hạn tồn kho.");
            }
        }
        return work;
    }

    private Work approvedWork(Source invoice, ReturnReceiptEntity receipt) {
        var originals = originalIndex(invoice);
        var items = returns.items(receipt.getId());
        var replacements = returns.replacements(receipt.getId());
        // Lock a shared set of products in SKU-ID order, matching regular checkout.
        var products = new TreeMap<Long, Map<String, Object>>();
        items.forEach(item -> products.put(originals.get(item.orderItemId()).productId(), null));
        replacements.forEach(item -> products.put(item.productId(), null));
        products.replaceAll((id, ignored) -> pos.product(id, true)
                .orElseThrow(() -> new BusinessException("Sản phẩm của phiếu không còn tồn tại.")));
        return new Work(originals, items, replacements, products);
    }

    private Draft draft(Source invoice, DraftInput input) {
        String reason = PosSupport.text(input.reason(), "Lý do trả / đổi", 255);
        var originals = originalIndex(invoice);
        var used = returns.completedLines(invoice.id());
        List<ReturnLine> returned = returned(input.lines(), originals, used);
        var replacements = replacements(input.replacements());
        BigDecimal refund = returned.stream().map(ReturnLine::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal replacementTotal = replacements.stream().map(Replacement::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (replacementTotal.compareTo(ReturnAmounts.MAX_MONEY) > 0) {
            throw new BusinessException("Tổng tiền sản phẩm đổi vượt giới hạn dữ liệu.");
        }
        return new Draft(reason, returned, replacements, refund, ReturnAmounts.bankFunding(invoice, used, refund),
                replacementTotal);
    }

    private List<ReturnLine> returned(List<Returns.LineInput> inputs, Map<Long, OriginalLine> originals,
                                      Map<Long, Used> used) {
        if (inputs == null || inputs.size() > originals.size()) {
            throw new BusinessException("Hãy chọn mặt hàng trên hóa đơn gốc.");
        }
        var selected = new ArrayList<ReturnLine>();
        var seen = new HashSet<Long>();
        for (var input : inputs) {
            if (input == null || blank(input.quantity())) {
                continue;
            }
            var original = originals.get(input.orderItemId());
            if (original == null || !seen.add(original.id())) {
                throw new BusinessException("Mặt hàng trả không hợp lệ hoặc bị trùng.");
            }
            int scale = Math.max(original.scale(), original.quantity().stripTrailingZeros().scale());
            BigDecimal quantity = PosSupport.quantity(input.quantity(), scale, "Số lượng trả");
            if (quantity.signum() == 0) {
                continue;
            }
            if (!Boolean.TRUE.equals(input.resale()) || !Boolean.TRUE.equals(input.sealed())
                    || !Boolean.TRUE.equals(input.unexpired())) {
                throw new BusinessException("Hàng trả phải đủ điều kiện bán lại, còn nguyên bao bì và còn hạn sử dụng.");
            }
            BigDecimal amount = ReturnAmounts.amount(original, used.getOrDefault(original.id(), UNUSED), quantity);
            selected.add(new ReturnLine(original, quantity, amount));
        }
        if (selected.isEmpty()) {
            throw new BusinessException("Chọn ít nhất một mặt hàng và số lượng muốn trả.");
        }
        return selected;
    }

    private List<Replacement> replacements(List<Returns.ReplacementInput> inputs) {
        if (inputs == null) {
            return List.of();
        }
        if (inputs.size() > REPLACEMENT_LIMIT) {
            throw new BusinessException("Một phiếu hỗ trợ tối đa 30 mặt hàng đổi.");
        }
        var selected = new ArrayList<Replacement>();
        var seen = new HashSet<Long>();
        for (var input : inputs) {
            if (input == null || (blank(input.code()) && blank(input.quantity()))) {
                continue;
            }
            String code = PosSupport.text(input.code(), "Mã sản phẩm hoặc mã vạch hàng đổi", 50);
            var found = pos.productsByCode(code);
            if (found.size() != 1) {
                throw new BusinessException("Không tìm thấy sản phẩm đổi đang bán theo mã " + code + ".");
            }
            var product = found.getFirst();
            long id = PosSupport.id(product, "id");
            BigDecimal quantity = PosSupport.quantity(input.quantity(), (int) PosSupport.id(product, "quantity_scale"), "Số lượng đổi");
            if (quantity.signum() <= 0 || !seen.add(id)) {
                throw new BusinessException("Sản phẩm đổi bị trùng hoặc có số lượng bằng 0.");
            }
            BigDecimal price = money(product, "sale_price");
            selected.add(new Replacement(id, (String) product.get("code"), (String) product.get("name"),
                    (String) product.get("barcode"), (String) product.get("unit_code"), quantity, price,
                    price.multiply(quantity).setScale(2, RoundingMode.HALF_UP)));
        }
        return selected;
    }

    private void applyDraft(ReturnReceiptEntity receipt, Draft draft) {
        receipt.revise(draft.reason(), draft.refund(), draft.bankFunding(), draft.replacementTotal());
    }

    private Source lockInvoice(long id) {
        return returns.lockSource(id).orElseThrow(ReturnService::missingInvoice);
    }

    private static BusinessException missingInvoice() {
        return new BusinessException("Không tìm thấy hóa đơn đã phát hành và thanh toán hợp lệ.");
    }

    private void eligible(Source invoice) {
        ReturnAmounts.requireWithinWindow(invoice, clock.instant());
        if (returns.unresolvedLegacyReturn(invoice.id())) {
            throw new BusinessException("Hóa đơn có phiếu trả cũ chưa đối soát được từng mặt hàng. Vui lòng liên hệ quản lý.");
        }
    }

    private Map<Long, OriginalLine> originalIndex(Source invoice) {
        return returns.originalLines(invoice.orderId()).stream().collect(Collectors.toMap(OriginalLine::id, Function.identity()));
    }

    private ReturnLine line(ReturnItemEntity item, Map<Long, OriginalLine> originals) {
        return new ReturnLine(originals.get(item.orderItemId()), item.quantity(), item.amount());
    }

    private static Returns.Settlement settlement(ReturnReceiptEntity receipt) {
        return ReturnAmounts.settle(receipt.returnAmount(), receipt.bankFunding(), receipt.replacementTotal());
    }

    private Returns.Receipt summary(ReturnReceiptEntity receipt) {
        long id = receipt.getId();
        String manager = receipt.approvedBy() == null ? null : returns.name(receipt.approvedBy());
        String rejectedByName = receipt.rejectedBy() == null ? null : returns.name(receipt.rejectedBy());
        var replacement = returns.exchange(id).map(exchange -> exchange.invoiceId()).orElse(null);
        var reference = returns.bankRefund(id).map(RefundPaymentEntity::bankReference).orElse(null);
        return new Returns.Receipt(id, receipt.invoiceId(), returns.invoiceNumber(receipt.invoiceId()), receipt.number(),
                returns.name(receipt.cashierId()), receipt.version(), receipt.status(), receipt.reason(),
                receipt.returnAmount(), receipt.replacementTotal(), settlement(receipt), replacement,
                receipt.approvedBy(), manager, reference, receipt.completedAt(),
                receipt.rejectionReason(), rejectedByName, receipt.rejectedAt());
    }

    private long openShiftForNewDraft(long cashier) {
        var employee = pos.employee(cashier)
                .orElseThrow(() -> new BusinessException("Tài khoản chưa có hồ sơ nhân viên đang hoạt động."));
        var shift = pos.latestShift(PosSupport.id(employee, "id"))
                .orElseThrow(() -> new BusinessException("Vui lòng mở ca trước khi lập phiếu trả / đổi hàng."));
        long id = PosSupport.id(shift, "id");
        openShift(id, cashier);
        return id;
    }

    private Map<String, Object> openShift(long id, long cashier) {
        var shift = pos.shift(id).orElseThrow(() -> new BusinessException("Ca của phiếu không tồn tại."));
        if (PosSupport.id(shift, "account_id") != cashier) {
            throw new AccessDeniedException("Phiếu không thuộc ca của thu ngân.");
        }
        if (!"OPEN".equals(shift.get("status"))) {
            throw new BusinessException("Ca của phiếu đã kết thúc. Hãy lập phiếu mới trong ca đang mở.");
        }
        return shift;
    }

    private Map<String, Object> lockCashierShift(ReturnReceiptEntity receipt) {
        pos.accountById(receipt.cashierId())
                .orElseThrow(() -> new BusinessException("Không tìm thấy thu ngân của phiếu."));
        return openShift(receipt.shiftId(), receipt.cashierId());
    }

    private ReturnReceiptEntity receipt(long invoiceId, long receiptId) {
        return returns.receipt(invoiceId, receiptId).orElseThrow(() -> new BusinessException("Không tìm thấy phiếu trả / đổi."));
    }

    private ReturnReceiptEntity owned(long invoiceId, long receiptId, long cashier) {
        var receipt = receipt(invoiceId, receiptId);
        if (!Objects.equals(receipt.cashierId(), cashier)) {
            throw new AccessDeniedException("Phiếu thuộc thu ngân khác.");
        }
        return receipt;
    }

    private void requireVersion(ReturnReceiptEntity receipt, Integer version) {
        if (!Objects.equals(receipt.version(), version)) {
            throw new BusinessException("Phiếu đã thay đổi. Vui lòng xem lại phiên bản hiện tại.");
        }
    }

    private void requireApprovedVersion(ReturnReceiptEntity receipt, Integer version) {
        requireVersion(receipt, version);
        if (!Objects.equals(receipt.approvedVersion(), version)) {
            throw new BusinessException("Phiên bản phiếu này chưa được quản lý duyệt.");
        }
    }

    private void requireEditable(ReturnReceiptEntity receipt) {
        if (receipt.status() != DRAFT && receipt.status() != APPROVED) {
            throw new BusinessException("Phiếu đã giữ chỗ hoàn khoản hoặc đã kết thúc.");
        }
    }

    private RefundPaymentEntity bankRefund(ReturnReceiptEntity receipt) {
        return returns.bankRefund(receipt.getId()).orElseThrow(() -> new BusinessException("Không tìm thấy khoản hoàn qua ngân hàng."));
    }

    private RefundPaymentEntity cashReservation(ReturnReceiptEntity receipt) {
        return returns.cashReservation(receipt.getId())
                .orElseThrow(() -> new BusinessException("Không tìm thấy khoản hoàn tiền mặt đã giữ."));
    }

    private void requireCashAvailability(ReturnReceiptEntity receipt, Map<String, Object> shift, BigDecimal refund) {
        if (refund.signum() <= 0) {
            return;
        }
        BigDecimal cashSales = pos.completedShiftInvoices(receipt.shiftId(), receipt.cashierId()).stream()
                .map(ShiftInvoice::cashAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal available = money(shift, "opening_cash").add(cashSales)
                .subtract(pos.completedCashRefunds(receipt.shiftId(), receipt.cashierId()))
                .subtract(pos.pendingCashRefunds(receipt.shiftId(), receipt.getId()));
        if (available.compareTo(refund) < 0) {
            throw new BusinessException("Tiền mặt khả dụng trong ca không đủ để hoàn khoản tiền mặt của phiếu.");
        }
    }

    private void requireCashVerification(Returns.Settlement settlement, String cashReceived, boolean verified) {
        if ((settlement.cashDue().signum() > 0 || settlement.cashRefund().signum() > 0) && !verified) {
            throw new BusinessException("Thu ngân phải xác nhận tiền mặt thực tế.");
        }
        if (settlement.cashDue().signum() > 0) {
            try {
                if (new BigDecimal(cashReceived == null ? "" : cashReceived.strip()).compareTo(settlement.cashDue()) == 0) {
                    return;
                }
            } catch (NumberFormatException ignored) {
                // Give the cashier the same correction for a missing, malformed or mismatched amount.
            }
            throw new BusinessException("Nhập đúng số tiền mặt chênh lệch của phiếu.");
        }
    }

    private String bankReference(String input) {
        String reference = PosSupport.text(input, "Mã giao dịch hoàn khoản", 100).toUpperCase(Locale.ROOT);
        if (!reference.matches("[A-Z0-9][A-Z0-9._/-]{0,99}")) {
            throw new BusinessException("Mã giao dịch chỉ gồm chữ, số và dấu . _ / -.");
        }
        return reference;
    }

    private long cashier(String username, boolean lock) {
        return PosSupport.id(PosSupport.actor(pos, username, "CASHIER", lock), "id");
    }

    private long manager(String username, boolean lock) {
        return PosSupport.id(PosSupport.actor(pos, username, "MANAGER", lock), "id");
    }

    private Timestamp now() {
        return Timestamp.from(clock.instant().truncatedTo(ChronoUnit.MILLIS));
    }

    private static BigDecimal money(Map<String, Object> row, String field) { return (BigDecimal) row.get(field); }
    private static boolean blank(String input) { return input == null || input.isBlank(); }

    private static String fingerprint(DraftInput input) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(input.toString().getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 required by Java", impossible);
        }
    }

    private record Draft(String reason, List<ReturnLine> returned, List<Replacement> replacements, BigDecimal refund,
                         BigDecimal bankFunding, BigDecimal replacementTotal) { }

    private record Work(Map<Long, OriginalLine> originals, List<ReturnItemEntity> items, List<Replacement> replacements,
                        Map<Long, Map<String, Object>> products) { }
}

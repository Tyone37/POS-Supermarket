package pos.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import pos.dto.ShiftInvoice;
import pos.dto.ShiftSummary;
import pos.exception.BusinessException;
import pos.repository.PosRepository;

@Service
public class ShiftService {
    private final PosRepository db;
    public ShiftService(PosRepository db) { this.db = db; }

    @Transactional
    public Optional<Map<String, Object>> current(String username) {
        var actor = PosSupport.actor(db, username, "CASHIER");
        return db.latestShift(employeeId(PosSupport.id(actor, "id")));
    }

    @Transactional
    public ShiftSummary summary(String username) {
        var actor = PosSupport.actor(db, username, "CASHIER");
        var shift = db.latestShift(employeeId(PosSupport.id(actor, "id"))).orElse(null);
        if (shift == null || !"OPEN".equals(shift.get("status"))) {
            return new ShiftSummary(shift, List.of(), BigDecimal.ZERO, BigDecimal.ZERO);
        }

        long shiftId = PosSupport.id(shift, "id");
        long accountId = PosSupport.id(actor, "id");
        var invoices = db.completedShiftInvoices(shiftId, accountId);
        BigDecimal grossRevenue = invoices.stream().map(ShiftInvoice::totalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal returned = db.completedShiftReturns(shiftId, accountId);
        BigDecimal revenue = grossRevenue.subtract(returned == null ? BigDecimal.ZERO : returned);
        BigDecimal cashRevenue = invoices.stream().map(ShiftInvoice::cashAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new ShiftSummary(shift, invoices, revenue, cashRevenue);
    }

    public List<Map<String, Object>> registers() { return db.registers(); }

    long employeeId(long account) {
        return PosSupport.id(db.employee(account)
                .orElseThrow(() -> new BusinessException("Tài khoản chưa có hồ sơ nhân viên đang hoạt động.")), "id");
    }

    @Transactional
    public long open(String username, Long register, String openingCash, String key) {
        var actor = PosSupport.actor(db, username, "CASHIER");
        long employee = employeeId(PosSupport.id(actor, "id"));
        BigDecimal cash = PosSupport.money(openingCash, "Tiền đầu ca");
        String request = PosSupport.requestKey(key);
        if (register == null) {
            throw new BusinessException("Vui lòng chọn quầy đang hoạt động.");
        }
        var lockedRegister = db.registerById(register, true);
        boolean activeRegister = lockedRegister.isPresent()
                ? "ACTIVE".equals(lockedRegister.get().get("status"))
                : db.registers().stream().anyMatch(row -> PosSupport.id(row, "id") == register);
        if (!activeRegister) {
            throw new BusinessException("Vui lòng chọn quầy đang hoạt động.");
        }
        var replay = db.shiftByKey(request);
        if (replay.isPresent()) {
            var shift = replay.get();
            if (PosSupport.id(shift, "employee_id") != employee || PosSupport.id(shift, "register_id") != register
                    || ((BigDecimal) shift.get("opening_cash")).compareTo(cash) != 0) {
                throw new BusinessException("Mã mở ca đã được dùng cho yêu cầu khác.");
            }
            return PosSupport.id(shift, "id");
        }
        var latest = db.latestShift(employee);
        if (latest.isPresent() && "OPEN".equals(latest.get().get("status"))) {
            return PosSupport.id(latest.get(), "id");
        }
        if (db.registerHasOpenShift(register)) {
            throw new BusinessException("Quầy này đang có ca làm việc chưa kết thúc. Vui lòng chọn quầy khác.");
        }
        return db.createShift(PosSupport.number("CA-"), employee, register, cash, request, PosSupport.now());
    }
}

package pos.service;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pos.exception.BusinessException;
import pos.repository.PosRepository;

@Service
public class RegisterService {
    private static final Set<String> ALLOWED_ROLES = Set.of("MANAGER", "ADMIN");
    private final PosRepository db;

    public RegisterService(PosRepository db) {
        this.db = db;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> list(String username) {
        requireManagerOrAdmin(username, false);
        return db.allRegisters();
    }

    @Transactional
    public long create(String username, String rawCode, String rawName) {
        requireManagerOrAdmin(username, true);
        String code = PosSupport.text(rawCode, "Mã quầy", 30).toUpperCase(Locale.ROOT);
        if (!code.matches("[A-Z0-9_-]{2,30}")) {
            throw new BusinessException("Mã quầy gồm 2–30 chữ không dấu, số hoặc dấu - _.");
        }
        String name = PosSupport.text(rawName, "Tên quầy", 100);
        if (db.registerCodeExists(code, null)) {
            throw new BusinessException("Mã quầy " + code + " đã tồn tại.");
        }
        return db.createRegister(code, name);
    }

    @Transactional
    public void rename(String username, long id, String rawName) {
        requireManagerOrAdmin(username, true);
        db.registerById(id, true)
                .orElseThrow(() -> new BusinessException("Quầy bán hàng không tồn tại."));
        String name = PosSupport.text(rawName, "Tên quầy", 100);
        db.updateRegisterName(id, name);
    }

    @Transactional
    public void changeStatus(String username, long id, String rawStatus) {
        requireManagerOrAdmin(username, true);
        var register = db.registerById(id, true)
                .orElseThrow(() -> new BusinessException("Quầy bán hàng không tồn tại."));
        String status = rawStatus == null ? "" : rawStatus.strip().toUpperCase(Locale.ROOT);
        if (!Set.of("ACTIVE", "INACTIVE").contains(status)) {
            throw new BusinessException("Trạng thái quầy không hợp lệ.");
        }
        if (status.equals(register.get("status"))) {
            return;
        }
        if ("INACTIVE".equals(status) && db.registerHasOpenShift(id)) {
            throw new BusinessException("Không thể tạm ngưng quầy đang có ca làm việc chưa kết thúc.");
        }
        db.changeRegisterStatus(id, status);
    }

    private void requireManagerOrAdmin(String username, boolean lock) {
        var account = db.account(username, lock)
                .orElseThrow(() -> new AccessDeniedException("Tài khoản không tồn tại."));
        if (!"ACTIVE".equals(account.get("status"))) {
            throw new AccessDeniedException("Tài khoản đã bị khóa.");
        }
        if (!ALLOWED_ROLES.contains(account.get("role_code"))) {
            throw new AccessDeniedException("Không có quyền quản lý quầy bán hàng.");
        }
    }
}

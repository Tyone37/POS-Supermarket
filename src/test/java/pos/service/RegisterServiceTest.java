package pos.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import pos.exception.BusinessException;
import pos.repository.PosRepository;

class RegisterServiceTest {
    private PosRepository db;
    private RegisterService service;

    @BeforeEach
    void setup() {
        db = mock(PosRepository.class);
        service = new RegisterService(db);
        when(db.account("manager", true))
                .thenReturn(Optional.of(Map.of("id", 2L, "status", "ACTIVE", "role_code", "MANAGER")));
        when(db.account("admin", true))
                .thenReturn(Optional.of(Map.of("id", 3L, "status", "ACTIVE", "role_code", "ADMIN")));
        when(db.account("cashier", true))
                .thenReturn(Optional.of(Map.of("id", 1L, "status", "ACTIVE", "role_code", "CASHIER")));
    }

    @Test
    void managerAndAdminCanCreateRegisterWithNormalizedUppercaseCode() {
        when(db.registerCodeExists("Q03", null)).thenReturn(false);
        when(db.createRegister("Q03", "Quầy 3")).thenReturn(3L);

        assertEquals(3L, service.create("manager", "q03", "Quầy 3"));
        assertEquals(3L, service.create("admin", "q03", "Quầy 3"));
    }

    @Test
    void rejectsDuplicateOrInvalidCode() {
        when(db.registerCodeExists("Q01", null)).thenReturn(true);
        assertThrows(BusinessException.class, () -> service.create("manager", "Q01", "Quầy 1"));
        assertThrows(BusinessException.class, () -> service.create("admin", "Q 03!", "Quầy 3"));
    }

    @Test
    void blocksDeactivatingRegisterWithOpenShift() {
        when(db.registerById(1L, true))
                .thenReturn(Optional.of(Map.of("id", 1L, "code", "Q01", "name", "Quầy 1", "status", "ACTIVE")));
        when(db.registerHasOpenShift(1L)).thenReturn(true);

        assertThrows(BusinessException.class, () -> service.changeStatus("manager", 1L, "INACTIVE"));
        verify(db, never()).changeRegisterStatus(1L, "INACTIVE");
    }

    @Test
    void cashierCannotManageRegisters() {
        assertThrows(AccessDeniedException.class, () -> service.create("cashier", "Q03", "Quầy 3"));
    }
}

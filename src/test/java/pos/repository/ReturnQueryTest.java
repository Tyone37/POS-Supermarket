package pos.repository;

import java.math.BigDecimal;
import java.util.List;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import org.hibernate.SessionFactory;
import org.hibernate.cfg.Configuration;
import org.hibernate.dialect.MySQLDialect;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import pos.entity.*;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Validates HQL semantics only. JDBC metadata, DDL and query execution are disabled. */
class ReturnQueryTest {
    private static SessionFactory sessions;
    private final EntityManager em = mock(EntityManager.class);

    @BeforeAll
    static void metadataWithoutDatabase() {
        var config = new Configuration()
                .setProperty("hibernate.dialect", MySQLDialect.class.getName())
                .setProperty("hibernate.boot.allow_jdbc_metadata_access", "false")
                .setProperty("hibernate.hbm2ddl.auto", "none");
        for (var type : List.of(InvoiceEntity.class, OrderEntity.class, OrderItemEntity.class,
                PaymentEntity.class, ShiftEntity.class, EmployeeEntity.class, UnitEntity.class,
                ReturnReceiptEntity.class, ReturnItemEntity.class, ReturnReplacementEntity.class,
                RefundPaymentEntity.class, ExchangeSettlementEntity.class)) {
            config.addAnnotatedClass(type);
        }
        sessions = config.buildSessionFactory();
    }

    @AfterAll
    static void closeMetadata() {
        if (sessions != null) sessions.close();
    }

    @BeforeEach
    @SuppressWarnings({"unchecked", "rawtypes"})
    void validateBeforeReturningMockRows() {
        when(em.createQuery(anyString(), any(Class.class))).thenAnswer(call -> {
            String hql = call.getArgument(0);
            Class<?> resultType = call.getArgument(1);
            try (var session = sessions.openSession()) {
                session.createQuery(hql, resultType);
            }
            TypedQuery query = mock(TypedQuery.class, RETURNS_SELF);
            when(query.getResultList()).thenReturn(List.of());
            when(query.getSingleResult()).thenReturn(BigDecimal.ZERO);
            return query;
        });
    }

    @Test
    void returnLookupsAndQueuesUseMappedPropertiesAndConstructorTypes() {
        var repo = new ReturnRepository(em);
        repo.sourceByNumber("HD-1");
        repo.originalLines(1);
        repo.completedLines(1);
        repo.unresolvedLegacyReturn(1);
        repo.bankInProgress(1);
        repo.existing(1, 1, "request");
        repo.cashierReceipts(1);
        repo.managerQueue();
        repo.items(1);
        repo.replacements(1);
        repo.bankRefund(1);
        repo.cashReservation(1);
        repo.bankReferenceUsed("BANK-1");
    }

    @Test
    void drawerQueriesAcceptExchangeCashLegAndPendingRefunds() {
        var repo = new PosRepository(em);
        repo.completedShiftInvoices(1, 1);
        repo.completedCashRefunds(1, 1);
        repo.pendingCashRefunds(1, 2);
        repo.returnNeedsBankResolution(1);
    }
}

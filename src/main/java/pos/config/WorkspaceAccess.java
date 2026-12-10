package pos.config;

import java.util.List;

/** Ordered role rules shared by Spring Security and the authorization reference screen. */
public enum WorkspaceAccess {
    DASHBOARD("Xem tổng quan vận hành", List.of("MANAGER"), "/dashboard"),
    ACCOUNTS("Tạo và khóa tài khoản", List.of("ADMIN"), "/accounts", "/accounts/**"),
    PERMISSIONS("Xem ma trận phân quyền", List.of("ADMIN"), "/permissions"),
    PRODUCTS("Quản lý sản phẩm", List.of("MANAGER"), "/products", "/products/**"),
    SHIFT_HISTORY("Xem lịch sử ca", List.of("MANAGER", "ADMIN"), "/shifts/history", "/shifts/history/**"),
    REGISTERS("Quản lý quầy bán hàng", List.of("MANAGER", "ADMIN"), "/registers", "/registers/**"),
    ORDERS("Tra cứu đơn của mọi thu ngân", List.of("MANAGER"), "/orders", "/orders/**"),
    PROMOTIONS("Quản lý khuyến mãi", List.of("MANAGER"), "/promotions", "/promotions/**"),
    REPORTS("Xem báo cáo và đối chiếu hóa đơn nguồn", List.of("MANAGER"), "/reports", "/reports/**"),
    RETURN_APPROVALS("Duyệt, từ chối và đối soát phiếu trả/đổi", List.of("MANAGER"),
            "/returns/approvals", "/returns/approvals/**"),
    RETURNS("Lập và xử lý phiếu trả/đổi của mình", List.of("CASHIER"), "/returns", "/returns/**"),
    SALES("Bán hàng, thanh toán và thao tác ca của mình", List.of("CASHIER"),
            "/shifts", "/shifts/**", "/sales", "/sales/**"),
    INVOICES("Tra cứu, xem và in hóa đơn theo phạm vi vai trò", List.of("CASHIER", "MANAGER", "ADMIN"),
            "/invoices", "/invoices/**");

    private final String label;
    private final List<String> roles;
    private final String[] paths;

    WorkspaceAccess(String label, List<String> roles, String... paths) {
        this.label = label;
        this.roles = roles;
        this.paths = paths;
    }

    public String label() { return label; }
    public boolean allows(String role) { return roles.contains(role); }
    String[] roles() { return roles.toArray(String[]::new); }
    String[] paths() { return paths.clone(); }
}

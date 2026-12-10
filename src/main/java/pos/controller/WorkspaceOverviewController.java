package pos.controller;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import pos.config.WorkspaceAccess;
import pos.service.DashboardService;

@Controller
public class WorkspaceOverviewController {
    private final DashboardService dashboard;

    public WorkspaceOverviewController(DashboardService dashboard) {
        this.dashboard = dashboard;
    }

    @ModelAttribute
    void layout(Authentication authentication, Model model) {
        var authorities = authentication.getAuthorities().stream().map(Object::toString).toList();
        model.addAttribute("canCashier", authorities.contains("ROLE_CASHIER"));
        model.addAttribute("canManager", authorities.contains("ROLE_MANAGER"));
        model.addAttribute("canAdmin", authorities.contains("ROLE_ADMIN"));
    }

    @GetMapping("/dashboard")
    public String dashboard(Model model) {
        model.addAttribute("overview", dashboard.overview());
        return "pos/dashboard";
    }

    @GetMapping("/permissions")
    public String permissions(Model model) {
        model.addAttribute("accessRules", WorkspaceAccess.values());
        return "pos/permissions";
    }
}

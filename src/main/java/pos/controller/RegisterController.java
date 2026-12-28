package pos.controller;

import jakarta.servlet.http.HttpServletResponse;
import java.security.Principal;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import pos.exception.BusinessException;
import pos.service.RegisterService;

@Controller
public class RegisterController {
    private final RegisterService registers;

    public RegisterController(RegisterService registers) {
        this.registers = registers;
    }

    @ModelAttribute
    void common(Model model, Principal principal) {
        model.addAttribute("username", principal == null ? "" : principal.getName());
        if (principal instanceof Authentication auth) {
            var roles = auth.getAuthorities().stream().map(Object::toString).toList();
            model.addAttribute("canCashier", roles.contains("ROLE_CASHIER"));
            model.addAttribute("canManager", roles.contains("ROLE_MANAGER"));
            model.addAttribute("canAdmin", roles.contains("ROLE_ADMIN"));
        }
    }

    @GetMapping("/registers")
    public String list(Principal actor, Model model) {
        var rows = registers.list(actor.getName());
        long activeCount = rows.stream().filter(r -> "ACTIVE".equals(r.get("status"))).count();
        long openShiftCount = rows.stream().filter(r -> Boolean.TRUE.equals(r.get("open_shift"))).count();
        model.addAttribute("registers", rows);
        model.addAttribute("totalRegisters", rows.size());
        model.addAttribute("activeRegisters", activeCount);
        model.addAttribute("openShiftRegisters", openShiftCount);
        return "pos/registers";
    }

    @PostMapping("/registers")
    public String create(Principal actor,
                         @RequestParam(defaultValue = "") String code,
                         @RequestParam(defaultValue = "") String name,
                         Model model, HttpServletResponse response, RedirectAttributes flash) {
        try {
            registers.create(actor.getName(), code, name);
            flash.addFlashAttribute("message", "Đã thêm quầy bán hàng mới. Thu ngân có thể chọn khi mở ca.");
            return "redirect:/registers";
        } catch (BusinessException | DataIntegrityViolationException ex) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            model.addAttribute("error", ex instanceof BusinessException ? ex.getMessage()
                    : "Mã quầy đã tồn tại.");
            model.addAttribute("createCode", code);
            model.addAttribute("createName", name);
            model.addAttribute("openCreateModal", true);
            return list(actor, model);
        }
    }

    @PostMapping("/registers/{id}/rename")
    public String rename(Principal actor, @PathVariable long id,
                         @RequestParam(defaultValue = "") String name,
                         RedirectAttributes flash) {
        try {
            registers.rename(actor.getName(), id, name);
            flash.addFlashAttribute("message", "Đã cập nhật tên quầy bán hàng.");
        } catch (BusinessException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/registers";
    }

    @PostMapping("/registers/{id}/status")
    public String status(Principal actor, @PathVariable long id,
                         @RequestParam(defaultValue = "") String status,
                         RedirectAttributes flash) {
        try {
            registers.changeStatus(actor.getName(), id, status);
            flash.addFlashAttribute("message", "ACTIVE".equalsIgnoreCase(status)
                    ? "Đã kích hoạt lại quầy bán hàng."
                    : "Đã tạm ngưng quầy bán hàng.");
        } catch (BusinessException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/registers";
    }
}

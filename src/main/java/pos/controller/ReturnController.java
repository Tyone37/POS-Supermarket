package pos.controller;

import java.security.Principal;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import pos.dto.Returns;
import pos.dto.Returns.DraftInput;
import pos.dto.Returns.LineInput;
import pos.dto.Returns.ReplacementInput;
import pos.exception.BusinessException;
import pos.service.ReturnService;

@Controller
public class ReturnController {
    private static final String CASHIER = "/returns";
    private static final String MANAGER = "/returns/approvals";
    private final ReturnService returns;

    public ReturnController(ReturnService returns) {
        this.returns = returns;
    }

    @ModelAttribute
    void navigation(Authentication user, Model model) {
        model.addAttribute("username", user.getName());
        model.addAttribute("canCashier", user.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_CASHIER")));
        model.addAttribute("canManager", user.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_MANAGER")));
        model.addAttribute("canAdmin", false);
    }

    @GetMapping(CASHIER)
    public String cashierHome(Principal cashier, @RequestParam(required = false) String invoiceNo, Model model) {
        model.addAttribute("receipts", returns.list(cashier.getName(), false));
        model.addAttribute("invoiceNo", invoiceNo);
        if (invoiceNo != null) {
            try {
                var lookup = returns.lookup(cashier.getName(), invoiceNo);
                fillDraft(model, lookup, new DraftInput(UUID.randomUUID().toString(), lookup.invoice().number(), null,
                        null, List.of(), List.of()), null);
            } catch (BusinessException ex) {
                model.addAttribute("error", ex.getMessage());
            }
        }
        return "pos/returns";
    }

    @GetMapping(CASHIER + "/replacement-products")
    @ResponseBody
    public List<ReturnService.ReplacementSuggestion> replacementProducts(Principal cashier,
                                                                        @RequestParam(defaultValue = "") String q) {
        return returns.suggestReplacements(cashier.getName(), q);
    }

    @GetMapping(MANAGER)
    public String managerHome(Principal manager, Model model) {
        model.addAttribute("receipts", returns.list(manager.getName(), true));
        model.addAttribute("approvalView", true);
        return "pos/returns";
    }

    @GetMapping(CASHIER + "/{invoiceId}/{receiptId}")
    public String cashierDetail(Principal cashier, @PathVariable long invoiceId, @PathVariable long receiptId, Model model) {
        model.addAttribute("detail", returns.detail(cashier.getName(), invoiceId, receiptId, false));
        return "pos/return-detail";
    }

    @GetMapping(MANAGER + "/{invoiceId}/{receiptId}")
    public String managerDetail(Principal manager, @PathVariable long invoiceId, @PathVariable long receiptId, Model model) {
        model.addAttribute("detail", returns.detail(manager.getName(), invoiceId, receiptId, true));
        model.addAttribute("approvalView", true);
        return "pos/return-detail";
    }

    @GetMapping(CASHIER + "/{invoiceId}/{receiptId}/edit")
    public String editForm(Principal cashier, @PathVariable long invoiceId, @PathVariable long receiptId, Model model) {
        var lookup = returns.editLookup(cashier.getName(), invoiceId, receiptId);
        var detail = returns.detail(cashier.getName(), invoiceId, receiptId, false);
        var lines = detail.returned().stream().map(line -> new LineInput(line.original().id(),
                line.quantity().stripTrailingZeros().toPlainString(), true, true, true)).toList();
        var replacements = detail.replacements().stream().map(line -> new ReplacementInput(line.code(),
                line.quantity().stripTrailingZeros().toPlainString())).toList();
        fillDraft(model, lookup, new DraftInput(null, lookup.invoice().number(), detail.receipt().version(),
                detail.receipt().reason(), lines, replacements), receiptId);
        return "pos/returns";
    }

    @PostMapping(CASHIER + "/{invoiceId}")
    public String create(Principal cashier, @PathVariable long invoiceId, @ModelAttribute DraftInput form,
                         BindingResult binding, RedirectAttributes flash, Model model) {
        try {
            validate(binding);
            long id = returns.create(cashier.getName(), invoiceId, form);
            flash.addFlashAttribute("message", "Đã gửi phiếu cho quản lý duyệt.");
            return redirect(CASHIER, invoiceId, id);
        } catch (BusinessException ex) {
            model.addAttribute("error", ex.getMessage());
            model.addAttribute("invoiceNo", form.invoiceNo());
            model.addAttribute("receipts", returns.list(cashier.getName(), false));
            try {
                fillDraft(model, returns.lookup(cashier.getName(), form.invoiceNo()), form, null);
            } catch (BusinessException ignored) {
                // The lookup can become unavailable while a cashier is filling in the form.
            }
            return "pos/returns";
        }
    }

    @PostMapping(CASHIER + "/{invoiceId}/{receiptId}/edit")
    public String edit(Principal cashier, @PathVariable long invoiceId, @PathVariable long receiptId,
                       @ModelAttribute DraftInput form, BindingResult binding, RedirectAttributes flash) {
        return transition(CASHIER, invoiceId, receiptId, flash, "Đã cập nhật phiếu. Quản lý cần duyệt phiên bản mới.", () -> {
            validate(binding);
            returns.edit(cashier.getName(), invoiceId, receiptId, form);
        });
    }

    @PostMapping(CASHIER + "/{invoiceId}/{receiptId}/cancel")
    public String cancel(Principal cashier, @PathVariable long invoiceId, @PathVariable long receiptId,
                         @RequestParam Integer version, RedirectAttributes flash) {
        return transition(CASHIER, invoiceId, receiptId, flash, "Đã hủy phiếu.", () ->
                returns.cancel(cashier.getName(), invoiceId, receiptId, version));
    }

    @PostMapping(CASHIER + "/{invoiceId}/{receiptId}/complete")
    public String complete(Principal cashier, @PathVariable long invoiceId, @PathVariable long receiptId,
                           @RequestParam Integer version, @RequestParam(required = false) String cashReceived,
                           @RequestParam(defaultValue = "false") boolean verified, RedirectAttributes flash) {
        return transition(CASHIER, invoiceId, receiptId, flash, "Đã hoàn tất phiếu trả / đổi.", () ->
                returns.finish(cashier.getName(), invoiceId, receiptId, version, cashReceived, verified));
    }

    @PostMapping(MANAGER + "/{invoiceId}/{receiptId}/approve")
    public String approve(Principal manager, @PathVariable long invoiceId, @PathVariable long receiptId,
                          @RequestParam Integer version, RedirectAttributes flash) {
        return transition(MANAGER, invoiceId, receiptId, flash, "Đã duyệt phiên bản phiếu.", () ->
                returns.approve(manager.getName(), invoiceId, receiptId, version));
    }

    @PostMapping(MANAGER + "/{invoiceId}/{receiptId}/reject")
    public String reject(Principal manager, @PathVariable long invoiceId, @PathVariable long receiptId,
                         @RequestParam Integer version, @RequestParam(defaultValue = "") String rejectionReason,
                         RedirectAttributes flash) {
        return transition(MANAGER, invoiceId, receiptId, flash, "Đã từ chối phiếu trả / đổi.", () ->
                returns.reject(manager.getName(), invoiceId, receiptId, version, rejectionReason));
    }

    @PostMapping(MANAGER + "/{invoiceId}/{receiptId}/confirm-bank")
    public String confirmBank(Principal manager, @PathVariable long invoiceId, @PathVariable long receiptId,
                              @RequestParam Integer version, @RequestParam String bankReference,
                              @RequestParam(defaultValue = "false") boolean verified, RedirectAttributes flash) {
        return transition(MANAGER, invoiceId, receiptId, flash, "Đã ghi nhận giao dịch hoàn khoản.", () ->
                returns.confirmBank(manager.getName(), invoiceId, receiptId, version, bankReference, verified));
    }

    @PostMapping(MANAGER + "/{invoiceId}/{receiptId}/release-bank")
    public String releaseBank(Principal manager, @PathVariable long invoiceId, @PathVariable long receiptId,
                              @RequestParam Integer version, @RequestParam(defaultValue = "false") boolean verified,
                              RedirectAttributes flash) {
        return transition(MANAGER, invoiceId, receiptId, flash, "Đã gỡ giữ chỗ. Quản lý cần duyệt lại phiếu.", () ->
                returns.releaseBank(manager.getName(), invoiceId, receiptId, version, verified));
    }

    private void fillDraft(Model model, Returns.Lookup lookup, DraftInput form, Long receiptId) {
        var lines = form.lines() == null ? List.<LineInput>of() : form.lines();
        var replacements = form.replacements() == null ? List.<ReplacementInput>of() : form.replacements();
        model.addAttribute("lookup", lookup);
        model.addAttribute("draft", form);
        model.addAttribute("editingId", receiptId);
        model.addAttribute("lineInputs", lines.stream().filter(line -> line != null && line.orderItemId() != null)
                .collect(Collectors.toMap(LineInput::orderItemId, Function.identity(), (first, second) -> first)));
        model.addAttribute("replacementInputs", replacements.isEmpty()
                ? List.of(new ReplacementInput(null, null)) : replacements.stream().filter(java.util.Objects::nonNull).toList());
        model.addAttribute("draftAction", CASHIER + "/" + lookup.invoice().id() + (receiptId == null ? "" : "/" + receiptId + "/edit"));
    }

    private void validate(BindingResult binding) {
        if (binding.hasErrors()) {
            throw new BusinessException("Số lượng hoặc dữ liệu phiếu chưa hợp lệ. Vui lòng kiểm tra lại.");
        }
    }

    private String transition(String base, long invoiceId, long receiptId, RedirectAttributes flash,
                              String message, Runnable mutation) {
        try {
            mutation.run();
            flash.addFlashAttribute("message", message);
        } catch (BusinessException ex) {
            flash.addFlashAttribute("error", ex.getMessage());
        }
        return redirect(base, invoiceId, receiptId);
    }

    private String redirect(String base, long invoiceId, long receiptId) {
        return "redirect:" + base + "/" + invoiceId + "/" + receiptId;
    }
}

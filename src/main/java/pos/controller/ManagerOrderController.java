package pos.controller;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.time.LocalDate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import pos.dto.ManagerOrders;
import pos.repository.ManagerOrderRepository;
import pos.repository.ShiftHistoryRepository;

@Controller
public class ManagerOrderController {
    private static final int PAGE_SIZE = 25;
    private final ManagerOrderRepository orders;
    private final ShiftHistoryRepository shifts;

    public ManagerOrderController(ManagerOrderRepository orders, ShiftHistoryRepository shifts) {
        this.orders = orders;
        this.shifts = shifts;
    }

    @ModelAttribute
    void layout(Model model) {
        model.addAttribute("canCashier", false);
        model.addAttribute("canManager", true);
        model.addAttribute("canAdmin", false);
    }

    @GetMapping("/orders")
    public String search(@Valid @ModelAttribute("filter") ManagerOrders.Filter filter, BindingResult errors,
                         @RequestParam(defaultValue = "0") int page, Model model, HttpServletResponse response) {
        model.addAttribute("cashiers", shifts.cashiers());
        validateDate(filter.getFromDate(), "fromDate", errors);
        validateDate(filter.getToDate(), "toDate", errors);
        if (filter.getFromDate() != null && filter.getToDate() != null
                && filter.getFromDate().isAfter(filter.getToDate())) {
            errors.rejectValue("toDate", "orders.dateRange", "Ngày kết thúc phải bằng hoặc sau ngày bắt đầu.");
        }
        if (page < 0 || page > Integer.MAX_VALUE / PAGE_SIZE) {
            errors.reject("orders.page", "Số trang không hợp lệ.");
        }
        if (errors.hasErrors()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            return "pos/manager-orders";
        }
        var rows = orders.search(filter, page * PAGE_SIZE, PAGE_SIZE + 1);
        model.addAttribute("orders", rows.stream().limit(PAGE_SIZE).toList());
        model.addAttribute("page", page);
        model.addAttribute("hasNext", rows.size() > PAGE_SIZE);
        return "pos/manager-orders";
    }

    private void validateDate(LocalDate date, String field, BindingResult errors) {
        if (date != null && (date.getYear() < 1000 || date.getYear() > 9999)) {
            errors.rejectValue(field, "orders.dateLimit", "Năm phải nằm trong khoảng 1000 đến 9999.");
        }
    }

    @GetMapping("/orders/{id}")
    public String detail(@PathVariable long id, Model model) {
        model.addAttribute("detail", orders.detail(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy đơn hàng.")));
        return "pos/manager-order-detail";
    }
}

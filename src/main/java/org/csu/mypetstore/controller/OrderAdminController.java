package org.csu.mypetstore.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.csu.mypetstore.entity.SalesOrder;
import org.csu.mypetstore.service.OrderAdminService;
import org.csu.mypetstore.support.ParamCheck;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Set;

/**
 * 全站订单查询与发货。管理员不能改金额、明细、凭证，也不能任选目标状态。
 */
@Controller
public class OrderAdminController {

private static final String STATUS_ALL = "ALL";
private static final Set<String> STATUSES = Set.of(STATUS_ALL,
                                                   OrderAdminService.STATUS_PENDING_PAYMENT, OrderAdminService.STATUS_PAID,
                                                   OrderAdminService.STATUS_SHIPPED, OrderAdminService.STATUS_COMPLETED,
                                                   OrderAdminService.STATUS_CANCELLED);

private static final int PAGE_SIZE = 10;

private final OrderAdminService orderAdminService;

public OrderAdminController(OrderAdminService orderAdminService) {
    this.orderAdminService = orderAdminService;
}

@GetMapping("/orders")
public String list(@RequestParam(required = false) String status,
                   @RequestParam(required = false) String orderNo,
                   @RequestParam(required = false) Long page,
                   @RequestParam(required = false) Long pageSize,
                   Model model) {
    String appliedStatus = ParamCheck.whitelist(status, STATUS_ALL, STATUSES,
                                                "订单状态参数不合法");
    String appliedOrderNo = ParamCheck.orderNo(orderNo);
    long currentPage = ParamCheck.page(page);
    long currentSize = ParamCheck.pageSize(pageSize, PAGE_SIZE);
    
    Page<SalesOrder> result = orderAdminService.search(
            STATUS_ALL.equals(appliedStatus) ? null : appliedStatus,
            appliedOrderNo, currentPage, currentSize);
    
    model.addAttribute("page", result);
    model.addAttribute("statusLabels", OrderAdminService.STATUS_LABELS);
    model.addAttribute("status", appliedStatus);
    model.addAttribute("orderNo", appliedOrderNo);
    model.addAttribute("pageSize", result.getSize());
    model.addAttribute("beyondLastPage", result.getPages() > 0 && currentPage > result.getPages());
    return "orders";
}

@GetMapping("/orders/{id}")
public String detail(@PathVariable Long id, Model model) {
    SalesOrder order = orderAdminService.find(id)
                                        .orElseThrow(() -> ParamCheck.notFound("订单不存在"));
    model.addAttribute("order", order);
    model.addAttribute("statusLabels", OrderAdminService.STATUS_LABELS);
    model.addAttribute("items", orderAdminService.items(id));
    model.addAttribute("buyer", orderAdminService.buyer(order.getUserId()).orElse(null));
    return "order-detail";
}

@PostMapping("/orders/{id}/ship")
public String ship(@PathVariable Long id, RedirectAttributes redirect) {
    String error = orderAdminService.ship(id);
    redirect.addFlashAttribute(error == null ? "notice" : "error", error == null ? "已发货" : error);
    return "redirect:/orders/" + id;
}

}

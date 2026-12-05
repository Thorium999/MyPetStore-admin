package org.csu.mypetstore.controller;

import org.csu.mypetstore.service.CategoryAdminService;
import org.csu.mypetstore.service.ProductAdminService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 控制台：只给功能入口与真实数据量，不放原型里的销售额、会员数这类假统计。
 */
@Controller
public class ConsoleController {

private final CategoryAdminService categoryAdminService;
private final ProductAdminService productAdminService;

public ConsoleController(CategoryAdminService categoryAdminService,
                         ProductAdminService productAdminService) {
    this.categoryAdminService = categoryAdminService;
    this.productAdminService = productAdminService;
}

@GetMapping("/main")
public String console(Model model) {
    model.addAttribute("topCategories", categoryAdminService.listTops().size());
    model.addAttribute("secondCategories", categoryAdminService.listAll().stream()
                                                               .filter(c -> c.getParentId() != null)
                                                               .count());
    model.addAttribute("onSale", productAdminService.countByStatus(ProductAdminService.STATUS_ON_SALE));
    model.addAttribute("draft", productAdminService.countByStatus(ProductAdminService.STATUS_DRAFT));
    return "main";
}

}

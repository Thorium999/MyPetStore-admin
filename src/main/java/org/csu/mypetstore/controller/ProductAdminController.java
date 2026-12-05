package org.csu.mypetstore.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.csu.mypetstore.entity.Product;
import org.csu.mypetstore.service.CategoryAdminService;
import org.csu.mypetstore.service.ProductAdminService;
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
 * 商品维护：列表筛选、新增（默认下架）、编辑（版本校验）、上下架、增量补货。
 */
@Controller
public class ProductAdminController {

private static final String STATUS_ALL = "ALL";
private static final Set<String> STATUSES =
        Set.of(STATUS_ALL, ProductAdminService.STATUS_DRAFT, ProductAdminService.STATUS_ON_SALE);

private final ProductAdminService productAdminService;
private final CategoryAdminService categoryAdminService;

public ProductAdminController(ProductAdminService productAdminService,
                              CategoryAdminService categoryAdminService) {
    this.productAdminService = productAdminService;
    this.categoryAdminService = categoryAdminService;
}

@GetMapping("/products")
public String list(@RequestParam(required = false) Long categoryId,
                   @RequestParam(required = false) String keyword,
                   @RequestParam(required = false) String status,
                   @RequestParam(required = false) Long page,
                   @RequestParam(required = false) Long pageSize,
                   Model model) {
    String appliedStatus = ParamCheck.whitelist(status, STATUS_ALL, STATUSES,
                                                "商品状态只能是 ALL、DRAFT 或 ON_SALE");
    String appliedKeyword = ParamCheck.keyword(keyword);
    long currentPage = ParamCheck.page(page);
    long currentSize = ParamCheck.pageSize(pageSize, ProductAdminService.DEFAULT_PAGE_SIZE);
    
    Page<Product> result = productAdminService.search(categoryId,
                                                      appliedKeyword, STATUS_ALL.equals(appliedStatus) ? null : appliedStatus,
                                                      currentPage, currentSize);
    
    model.addAttribute("page", result);
    model.addAttribute("categoryId", categoryId);
    model.addAttribute("keyword", appliedKeyword);
    model.addAttribute("status", appliedStatus);
    model.addAttribute("pageSize", result.getSize());
    model.addAttribute("tops", categoryAdminService.listTops());
    model.addAttribute("seconds", categoryAdminService.listAll().stream()
                                                      .filter(c -> c.getParentId() != null).toList());
    model.addAttribute("beyondLastPage", result.getPages() > 0 && currentPage > result.getPages());
    return "products";
}

@GetMapping("/products/new")
public String createForm(Model model) {
    model.addAttribute("tops", categoryAdminService.listTops());
    model.addAttribute("seconds", categoryAdminService.listAll().stream()
                                                      .filter(c -> c.getParentId() != null).toList());
    return "product-form";
}

@PostMapping("/products")
public String create(@RequestParam(required = false) String sku,
                     @RequestParam(required = false) String name,
                     @RequestParam(required = false) Long categoryId,
                     @RequestParam(required = false) String price,
                     @RequestParam(required = false) Integer stock,
                     @RequestParam(required = false) String summary,
                     @RequestParam(required = false) String description,
                     @RequestParam(required = false) String coverImage,
                     @RequestParam(required = false) Integer sortOrder,
                     RedirectAttributes redirect) {
    String error = productAdminService.create(sku, name, categoryId, price, stock,
                                              summary, description, coverImage, sortOrder);
    if (error != null) {
        redirect.addFlashAttribute("error", error);
        redirect.addFlashAttribute("sku", sku);
        redirect.addFlashAttribute("name", name);
        redirect.addFlashAttribute("categoryId", categoryId);
        redirect.addFlashAttribute("price", price);
        redirect.addFlashAttribute("stock", stock);
        redirect.addFlashAttribute("summary", summary);
        redirect.addFlashAttribute("description", description);
        redirect.addFlashAttribute("coverImage", coverImage);
        redirect.addFlashAttribute("sortOrder", sortOrder);
        return "redirect:/products/new";
    }
    redirect.addFlashAttribute("notice", "商品已新增（默认下架），资料齐全后可上架");
    return "redirect:/products";
}

@GetMapping("/products/{id}/edit")
public String editForm(@PathVariable Long id, Model model, RedirectAttributes redirect) {
    Product product = productAdminService.find(id);
    if (product == null) {
        redirect.addFlashAttribute("error", "商品不存在");
        return "redirect:/products";
    }
    model.addAttribute("product", product);
    model.addAttribute("tops", categoryAdminService.listTops());
    model.addAttribute("seconds", categoryAdminService.listAll().stream()
                                                      .filter(c -> c.getParentId() != null).toList());
    return "product-edit";
}

@PostMapping("/products/{id}")
public String update(@PathVariable Long id,
                     @RequestParam(required = false) String name,
                     @RequestParam(required = false) Long categoryId,
                     @RequestParam(required = false) String price,
                     @RequestParam(required = false) String summary,
                     @RequestParam(required = false) String description,
                     @RequestParam(required = false) String coverImage,
                     @RequestParam(required = false) Integer sortOrder,
                     @RequestParam(required = false) Long version,
                     RedirectAttributes redirect) {
    String error = productAdminService.update(id, name, categoryId, price,
                                              summary, description, coverImage, sortOrder, version);
    if (error != null) {
        redirect.addFlashAttribute("error", error);
        // 动态拼接的 redirect 视图名，IDE 无法静态解析（运行期没问题）
        return "redirect:/products/" + id + "/edit";
    }
    redirect.addFlashAttribute("notice", "商品已保存");
    return "redirect:/products/" + id + "/edit";
}

@PostMapping("/products/{id}/status")
public String toggleStatus(@PathVariable Long id,
                           @RequestParam(required = false) Long version,
                           RedirectAttributes redirect) {
    String error = productAdminService.toggleStatus(id, version);
    redirect.addFlashAttribute(error == null ? "notice" : "error",
                               error == null ? "商品状态已切换" : error);
    return "redirect:/products";
}

@PostMapping("/products/{id}/restock")
public String restock(@PathVariable Long id,
                      @RequestParam(required = false) Integer quantity,
                      RedirectAttributes redirect) {
    String error = productAdminService.restock(id, quantity);
    redirect.addFlashAttribute(error == null ? "notice" : "error",
                               error == null ? "补货成功" : error);
    return "redirect:/products/" + id + "/edit";
}

}

package org.csu.mypetstore.controller;

import org.csu.mypetstore.entity.Category;
import org.csu.mypetstore.service.CategoryAdminService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * 分类维护：两级结构，编码与父子关系创建后不可改。
 */
@Controller
public class CategoryAdminController {

private final CategoryAdminService categoryAdminService;

public CategoryAdminController(CategoryAdminService categoryAdminService) {
    this.categoryAdminService = categoryAdminService;
}

@GetMapping("/categories")
public String list(Model model) {
    var all = categoryAdminService.listAll();
    model.addAttribute("tops", categoryAdminService.listTops());
    model.addAttribute("childrenByParent", all.stream()
                                              .filter(c -> c.getParentId() != null)
                                              .collect(java.util.stream.Collectors.groupingBy(
                                                      org.csu.mypetstore.entity.Category::getParentId)));
    return "categories";
}

@GetMapping("/categories/new")
public String createForm(@RequestParam(required = false) Long parentId, Model model) {
    model.addAttribute("tops", categoryAdminService.listTops());
    model.addAttribute("parentId", parentId);
    return "category-form";
}

@PostMapping("/categories")
public String create(@RequestParam(required = false) String code,
                     @RequestParam(required = false) String name,
                     @RequestParam(required = false) Long parentId,
                     @RequestParam(required = false) Integer sortOrder,
                     @RequestParam(required = false) String kind,
                     RedirectAttributes redirect) {
    String error = categoryAdminService.create(code, name, parentId, sortOrder, kind);
    if (error != null) {
        redirect.addFlashAttribute("error", error);
        redirect.addFlashAttribute("code", code);
        redirect.addFlashAttribute("name", name);
        redirect.addFlashAttribute("sortOrder", sortOrder);
        redirect.addFlashAttribute("kind", kind);
        return parentId == null ? "redirect:/categories/new" : "redirect:/categories/new?parentId=" + parentId;
    }
    redirect.addFlashAttribute("notice", "分类已新增");
    return "redirect:/categories";
}

@GetMapping("/categories/{id}/edit")
public String editForm(@PathVariable Long id, Model model, RedirectAttributes redirect) {
    Category category = categoryAdminService.find(id);
    if (category == null) {
        redirect.addFlashAttribute("error", "分类不存在");
        return "redirect:/categories";
    }
    model.addAttribute("category", category);
    return "category-edit";
}

@PostMapping("/categories/{id}")
public String update(@PathVariable Long id,
                     @RequestParam(required = false) String name,
                     @RequestParam(required = false) Integer sortOrder,
                     RedirectAttributes redirect) {
    String error = categoryAdminService.update(id, name, sortOrder);
    if (error != null) {
        redirect.addFlashAttribute("error", error);
        // 动态拼出来的 redirect 视图名，IDE 解析不了是正常的（运行期按字符串处理）
        return "redirect:/categories/" + id + "/edit";
    }
    redirect.addFlashAttribute("notice", "分类已保存");
    return "redirect:/categories";
}

@PostMapping("/categories/{id}/delete")
public String delete(@PathVariable Long id, RedirectAttributes redirect) {
    String error = categoryAdminService.delete(id);
    redirect.addFlashAttribute(error == null ? "notice" : "error", error == null ? "分类已删除" : error);
    return "redirect:/categories";
}

}

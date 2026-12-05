package org.csu.mypetstore.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.csu.mypetstore.entity.Category;
import org.csu.mypetstore.entity.Product;
import org.csu.mypetstore.mapper.CategoryMapper;
import org.csu.mypetstore.mapper.ProductMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 分类维护：固定两级，编码与父关系创建后不可变，删除受引用约束。
 * 返回 null 表示成功，否则是给管理员看的错误文案。
 */
@Service
public class CategoryAdminService {

private static final int CODE_MAX = 32;
private static final int NAME_MAX = 50;

private final CategoryMapper categoryMapper;
private final ProductMapper productMapper;

public CategoryAdminService(CategoryMapper categoryMapper, ProductMapper productMapper) {
    this.categoryMapper = categoryMapper;
    this.productMapper = productMapper;
}

public List<Category> listAll() {
    return categoryMapper.selectList(Wrappers.<Category>lambdaQuery()
                                             .orderByAsc(Category::getParentId)
                                             .orderByAsc(Category::getSortOrder)
                                             .orderByAsc(Category::getId));
}

public List<Category> listTops() {
    return categoryMapper.selectList(Wrappers.<Category>lambdaQuery()
                                             .isNull(Category::getParentId)
                                             .orderByAsc(Category::getSortOrder)
                                             .orderByAsc(Category::getId));
}

public List<Category> listChildren(Long parentId) {
    return categoryMapper.selectList(Wrappers.<Category>lambdaQuery()
                                             .eq(Category::getParentId, parentId)
                                             .orderByAsc(Category::getSortOrder)
                                             .orderByAsc(Category::getId));
}

public Category find(Long id) {
    return id == null ? null : categoryMapper.selectById(id);
}

@Transactional
public String create(String code, String name, Long parentId, Integer sortOrder) {
    String cleanCode = trim(code);
    String cleanName = trim(name);
    int order = sortOrder == null ? 0 : sortOrder;

    if (cleanCode.isEmpty() || cleanCode.length() > CODE_MAX)
        return "编码不能为空，且不超过 " + CODE_MAX + " 个字符";
    if (cleanName.isEmpty() || cleanName.length() > NAME_MAX)
        return "名称不能为空，且不超过 " + NAME_MAX + " 个字符";
    if (order < 0)
        return "排序不能为负数";

    if (parentId != null) {
        Category parent = categoryMapper.selectById(parentId);
        if (parent == null)
            return "上级分类不存在";
        if (parent.getParentId() != null)
            return "只支持两级分类，不能在二级分类下再建";
    }

    long sameCode = categoryMapper.selectCount(Wrappers.<Category>lambdaQuery()
                                                       .eq(Category::getCode, cleanCode));
    if (sameCode > 0)
        return "编码已被占用（不区分大小写）";

    long sameName = categoryMapper.selectCount(Wrappers.<Category>lambdaQuery()
                                                        .eq(Category::getName, cleanName)
                                                        .eq(parentId == null, Category::getParentId, null)
                                                        .eq(parentId != null, Category::getParentId, parentId));
    if (sameName > 0)
        return parentId == null ? "已有一级分类使用这个名称" : "同一上级下已有同名分类";

    Category category = new Category();
    category.setCode(cleanCode);
    category.setName(cleanName);
    category.setParentId(parentId);
    category.setSortOrder(order);
    categoryMapper.insert(category);
    return null;
}

/** 只允许改名称与排序：编码、父分类不参与更新。 */
@Transactional
public String update(Long id, String name, Integer sortOrder) {
    Category category = categoryMapper.selectById(id);
    if (category == null)
        return "分类不存在";

    String cleanName = trim(name);
    int order = sortOrder == null ? 0 : sortOrder;
    if (cleanName.isEmpty() || cleanName.length() > NAME_MAX)
        return "名称不能为空，且不超过 " + NAME_MAX + " 个字符";
    if (order < 0)
        return "排序不能为负数";

    long sameName = categoryMapper.selectCount(Wrappers.<Category>lambdaQuery()
                                                        .eq(Category::getName, cleanName)
                                                        .ne(Category::getId, id)
                                                        .eq(category.getParentId() == null,
                                                            Category::getParentId, null)
                                                        .eq(category.getParentId() != null,
                                                            Category::getParentId, category.getParentId()));
    if (sameName > 0)
        return "同级下已有同名分类";

    category.setName(cleanName);
    category.setSortOrder(order);
    categoryMapper.updateById(category);
    return null;
}

@Transactional
public String delete(Long id) {
    Category category = categoryMapper.selectById(id);
    if (category == null)
        return "分类不存在";

    long children = categoryMapper.selectCount(Wrappers.<Category>lambdaQuery()
                                                         .eq(Category::getParentId, id));
    if (children > 0)
        return "该分类下还有子分类，不能删除";

    long products = productMapper.selectCount(Wrappers.<Product>lambdaQuery()
                                                        .eq(Product::getCategoryId, id));
    if (products > 0)
        return "该分类下还有商品（含已下架），不能删除";

    categoryMapper.deleteById(id);
    return null;
}

private String trim(String value) {
    return value == null ? "" : value.trim();
}

}

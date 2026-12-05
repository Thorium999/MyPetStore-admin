package org.csu.mypetstore.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.csu.mypetstore.entity.Category;
import org.csu.mypetstore.entity.Product;
import org.csu.mypetstore.mapper.CategoryMapper;
import org.csu.mypetstore.mapper.ProductMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/**
 * 商品维护：新增默认下架、SKU 不可改、编辑按版本校验、库存只走增量补货。
 * 返回 null 表示成功，否则是错误文案。
 */
@Service
public class ProductAdminService {

public static final String STATUS_DRAFT = "DRAFT";
public static final String STATUS_ON_SALE = "ON_SALE";

public static final int DEFAULT_PAGE_SIZE = 10;

private static final int SKU_MAX = 40;
private static final int NAME_MAX = 120;
private static final int SUMMARY_MAX = 500;
private static final int COVER_MAX = 255;
private static final BigDecimal PRICE_MAX = new BigDecimal("9999999999.99");

private final ProductMapper productMapper;
private final CategoryMapper categoryMapper;

public ProductAdminService(ProductMapper productMapper, CategoryMapper categoryMapper) {
    this.productMapper = productMapper;
    this.categoryMapper = categoryMapper;
}

public Page<Product> search(Long categoryId, String keyword, String status, long page, long pageSize) {
    // 传一级分类时，把它的二级分类一起算进来
    List<Long> scopedIds = null;
    if (categoryId != null) {
        Category category = categoryMapper.selectById(categoryId);
        if (category != null && category.getParentId() == null) {
            scopedIds = categoryMapper.selectList(Wrappers.<Category>lambdaQuery()
                                                          .eq(Category::getParentId, categoryId))
                                      .stream().map(Category::getId).toList();
            if (scopedIds.isEmpty())
                scopedIds = List.of(-1L);
        }
    }

    var query = Wrappers.<Product>lambdaQuery()
                        .eq(categoryId != null && scopedIds == null, Product::getCategoryId, categoryId)
                        .in(scopedIds != null, Product::getCategoryId, scopedIds)
                        .like(keyword != null && !keyword.isBlank(), Product::getName, keyword)
                        .eq(status != null, Product::getStatus, status)
                        .orderByDesc(Product::getUpdatedAt)
                        .orderByDesc(Product::getId);
    return productMapper.selectPage(new Page<>(page, pageSize), query);
}

public long countByStatus(String status) {
    return productMapper.selectCount(Wrappers.<Product>lambdaQuery()
                                              .eq(Product::getStatus, status));
}

public Product find(Long id) {
    return id == null ? null : productMapper.selectById(id);
}

public List<Category> categoryOptions() {
    return categoryMapper.selectList(Wrappers.<Category>lambdaQuery()
                                             .isNotNull(Category::getParentId)
                                             .orderByAsc(Category::getParentId)
                                             .orderByAsc(Category::getSortOrder));
}

@Transactional
public String create(String sku, String name, Long categoryId, String price, Integer stock,
                     String summary, String description, String coverImage, Integer sortOrder) {
    String cleanSku = trim(sku);
    String cleanName = trim(name);

    if (cleanSku.isEmpty() || cleanSku.length() > SKU_MAX)
        return "SKU 不能为空，且不超过 " + SKU_MAX + " 个字符";
    if (cleanName.isEmpty() || cleanName.length() > NAME_MAX)
        return "商品名不能为空，且不超过 " + NAME_MAX + " 个字符";

    String categoryError = checkSecondLevelCategory(categoryId);
    if (categoryError != null)
        return categoryError;

    BigDecimal cleanPrice = parsePrice(price);
    if (cleanPrice == null)
        return "价格必须是大于 0、最多两位小数的数字";
    if (stock == null || stock < 0)
        return "初始库存必须是非负整数";

    String otherError = checkText(summary, description, coverImage, sortOrder);
    if (otherError != null)
        return otherError;

    long sameSku = productMapper.selectCount(Wrappers.<Product>lambdaQuery()
                                                       .eq(Product::getSku, cleanSku));
    if (sameSku > 0)
        return "SKU 已存在";

    Product product = new Product();
    product.setSku(cleanSku);
    product.setName(cleanName);
    product.setCategoryId(categoryId);
    product.setPrice(cleanPrice);
    product.setStock(stock);
    product.setSummary(blankToNull(summary));
    product.setDescription(blankToNull(description));
    product.setCoverImage(trim(coverImage));
    product.setSortOrder(sortOrder == null ? 0 : sortOrder);
    // 新增一律先下架，资料齐全后再显式上架
    product.setStatus(STATUS_DRAFT);
    product.setVersion(0L);
    productMapper.insert(product);
    return null;
}

/** 编辑：SKU 与库存不参与，库存只走补货；按 version 做乐观锁。 */
@Transactional
public String update(Long id, String name, Long categoryId, String price,
                     String summary, String description, String coverImage,
                     Integer sortOrder, Long version) {
    Product product = productMapper.selectById(id);
    if (product == null)
        return "商品不存在";

    String cleanName = trim(name);
    if (cleanName.isEmpty() || cleanName.length() > NAME_MAX)
        return "商品名不能为空，且不超过 " + NAME_MAX + " 个字符";

    String categoryError = checkSecondLevelCategory(categoryId);
    if (categoryError != null)
        return categoryError;

    BigDecimal cleanPrice = parsePrice(price);
    if (cleanPrice == null)
        return "价格必须是大于 0、最多两位小数的数字";

    String otherError = checkText(summary, description, coverImage, sortOrder);
    if (otherError != null)
        return otherError;

    int affected = productMapper.update(null, Wrappers.<Product>lambdaUpdate()
                                                       .set(Product::getName, cleanName)
                                                       .set(Product::getCategoryId, categoryId)
                                                       .set(Product::getPrice, cleanPrice)
                                                       .set(Product::getSummary, blankToNull(summary))
                                                       .set(Product::getDescription, blankToNull(description))
                                                       .set(Product::getCoverImage, trim(coverImage))
                                                       .set(Product::getSortOrder, sortOrder == null ? 0 : sortOrder)
                                                       .setSql("version = version + 1")
                                                       .eq(Product::getId, id)
                                                       .eq(Product::getVersion, version));
    return affected == 0 ? "商品已发生变化，请刷新后重试" : null;
}

/** 上下架：状态切换同样维护版本。 */
@Transactional
public String toggleStatus(Long id, Long version) {
    Product product = productMapper.selectById(id);
    if (product == null)
        return "商品不存在";

    String target = STATUS_ON_SALE.equals(product.getStatus()) ? STATUS_DRAFT : STATUS_ON_SALE;
    if (STATUS_ON_SALE.equals(target) && (product.getPrice() == null
            || product.getPrice().compareTo(BigDecimal.ZERO) <= 0
            || product.getCoverImage() == null || product.getCoverImage().isBlank()))
        return "上架前需要有效价格与封面图";

    int affected = productMapper.update(null, Wrappers.<Product>lambdaUpdate()
                                                       .set(Product::getStatus, target)
                                                       .setSql("version = version + 1")
                                                       .eq(Product::getId, id)
                                                       .eq(version != null, Product::getVersion, version));
    return affected == 0 ? "商品已发生变化，请刷新后重试" : null;
}

/** 增量补货：在数据库最新库存上加，不做"把页面旧值当绝对值"的写法。 */
@Transactional
public String restock(Long id, Integer quantity) {
    Product product = productMapper.selectById(id);
    if (product == null)
        return "商品不存在";
    if (quantity == null || quantity <= 0)
        return "补货数量必须是正整数";

    long target = (long) (product.getStock() == null ? 0 : product.getStock()) + quantity;
    if (target > Integer.MAX_VALUE - 1)
        return "补货后库存超出可表示范围";

    productMapper.update(null, Wrappers.<Product>lambdaUpdate()
                                        .setSql("stock = stock + " + quantity + ", version = version + 1")
                                        .eq(Product::getId, id));
    return null;
}

private String checkSecondLevelCategory(Long categoryId) {
    if (categoryId == null)
        return "请选择二级分类";
    Category category = categoryMapper.selectById(categoryId);
    if (category == null)
        return "分类不存在";
    if (category.getParentId() == null)
        return "商品只能挂在二级分类下";
    return null;
}

private String checkText(String summary, String description, String coverImage, Integer sortOrder) {
    if (summary != null && summary.trim().length() > SUMMARY_MAX)
        return "简介不能超过 " + SUMMARY_MAX + " 个字符";
    if (coverImage == null || coverImage.isBlank() || coverImage.trim().length() > COVER_MAX)
        return "封面路径不能为空，且不超过 " + COVER_MAX + " 个字符";
    if (sortOrder != null && sortOrder < 0)
        return "排序不能为负数";
    return null;
}

private BigDecimal parsePrice(String price) {
    if (price == null || price.isBlank())
        return null;
    try {
        BigDecimal value = new BigDecimal(price.trim());
        if (value.compareTo(BigDecimal.ZERO) <= 0 || value.compareTo(PRICE_MAX) > 0)
            return null;
        if (value.stripTrailingZeros().scale() > 2)
            return null;
        return value.setScale(2);
    } catch (NumberFormatException e) {
        return null;
    }
}

private String blankToNull(String value) {
    String clean = trim(value);
    return clean.isEmpty() ? null : clean;
}

private String trim(String value) {
    return value == null ? "" : value.trim();
}

}

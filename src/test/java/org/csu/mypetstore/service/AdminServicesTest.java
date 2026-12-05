package org.csu.mypetstore.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.csu.mypetstore.entity.Category;
import org.csu.mypetstore.entity.Product;
import org.csu.mypetstore.entity.SalesOrder;
import org.csu.mypetstore.mapper.CategoryMapper;
import org.csu.mypetstore.mapper.ProductMapper;
import org.csu.mypetstore.mapper.SalesOrderMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 管理端核心规则：分类层级与引用、商品默认下架与版本冲突、补货增量、只有 PAID 能发货。
 * 整类 @Transactional，跑完回滚。
 */
@SpringBootTest
@Transactional
class AdminServicesTest {

@Autowired
private CategoryAdminService categoryAdminService;
@Autowired
private ProductAdminService productAdminService;
@Autowired
private OrderAdminService orderAdminService;
@Autowired
private CategoryMapper categoryMapper;
@Autowired
private ProductMapper productMapper;
@Autowired
private SalesOrderMapper orderMapper;

@Test
void categoryRules() {
    assertThat(categoryAdminService.create("TEST-TOP", "测试大类", null, 0, null)).isNull();
    assertThat(categoryAdminService.create("test-top", "重复", null, 0, null)).contains("编码已被占用");
    
    Category top = categoryMapper.selectOne(Wrappers.<Category>lambdaQuery().eq(Category::getCode, "TEST-TOP"));
    
    // 二级必须带类型，且编码会自动补后缀
    assertThat(categoryAdminService.create("TEST-SUB", "测试子类", top.getId(), 0, null))
            .contains("请选择分类类型");
    assertThat(categoryAdminService.create("TEST-SUB", "测试子类", top.getId(), 0, "PETS")).isNull();
    Category sub = categoryMapper.selectOne(Wrappers.<Category>lambdaQuery().eq(Category::getCode, "TEST-SUB_PETS"));
    assertThat(categoryAdminService.listChildren(top.getId()))
            .as("实际插入的子分类：%s", categoryAdminService.listChildren(top.getId())
                                                           .stream().map(Category::getCode).toList())
            .isNotEmpty();
    assertThat(sub).as("编码应自动补 _PETS 后缀，实际子分类：%s",
                       categoryAdminService.listChildren(top.getId())
                                           .stream().map(Category::getCode).toList())
                   .isNotNull();
    
    // 同一个上级下同类型只能一个，否则用户端"宠物/用品"就分不清
    assertThat(categoryAdminService.create("ANOTHER", "又一个宠物", top.getId(), 0, "PETS"))
            .contains("已经有宠物分类");
    // 后缀与类型冲突要拒绝
    assertThat(categoryAdminService.create("TEST-SUB_PETS", "冲突", top.getId(), 0, "SUPPLIES"))
            .contains("后缀与所选类型不一致");
    
    // 不允许第三级
    assertThat(categoryAdminService.create("TEST-SUB-SUB", "三级", sub.getId(), 0, "PETS"))
            .contains("只支持两级");
    
    // 有子分类不能删
    assertThat(categoryAdminService.delete(top.getId())).contains("还有子分类");
    
    // 有商品引用不能删，包括下架商品
    assertThat(productAdminService.create("TEST-SKU", "商品", sub.getId(), "9.90", 1,
                                          null, null, "images/products/default.jpg", 0)).isNull();
    assertThat(categoryAdminService.delete(sub.getId())).contains("还有商品");
}

@Test
void productCreatedAsDraftAndVersionChecked() {
    Category sub = firstSecondLevel();
    assertThat(productAdminService.create("TEST-VER", "版本测试", sub.getId(), "12.50", 3,
                                          "简介", "详情", "images/products/default.jpg", 0)).isNull();
    
    Product created = productMapper.selectOne(Wrappers.<Product>lambdaQuery().eq(Product::getSku, "TEST-VER"));
    assertThat(created.getStatus()).isEqualTo(ProductAdminService.STATUS_DRAFT);
    assertThat(created.getVersion()).isZero();
    
    // 旧版本能改一次
    assertThat(productAdminService.update(created.getId(), "改名", sub.getId(), "13.50",
                                          null, null, "images/products/default.jpg", 0, created.getVersion())).isNull();
    
    // 同一版本再提交必然冲突
    assertThat(productAdminService.update(created.getId(), "再改", sub.getId(), "14.50",
                                          null, null, "images/products/default.jpg", 0, created.getVersion()))
            .contains("商品已发生变化");
    
    Product after = productMapper.selectById(created.getId());
    assertThat(after.getName()).isEqualTo("改名");
    assertThat(after.getPrice()).isEqualByComparingTo("13.50");
}

@Test
void restockIsIncremental() {
    Category sub = firstSecondLevel();
    productAdminService.create("TEST-STOCK", "补货测试", sub.getId(), "5.00", 10,
                               null, null, "images/products/default.jpg", 0);
    Product product = productMapper.selectOne(Wrappers.<Product>lambdaQuery().eq(Product::getSku, "TEST-STOCK"));
    
    assertThat(productAdminService.restock(product.getId(), 3)).isNull();
    assertThat(productMapper.selectById(product.getId()).getStock()).isEqualTo(13);
    assertThat(productAdminService.restock(product.getId(), 0)).contains("正整数");
}

@Test
void onlyPaidOrderCanShip() {
    SalesOrder paid = orderMapper.selectOne(Wrappers.<SalesOrder>lambdaQuery()
                                                    .eq(SalesOrder::getStatus, OrderAdminService.STATUS_PAID)
                                                    .last("LIMIT 1"));
    assertThat(orderAdminService.ship(paid.getId())).isNull();
    SalesOrder shipped = orderMapper.selectById(paid.getId());
    assertThat(shipped.getStatus()).isEqualTo(OrderAdminService.STATUS_SHIPPED);
    assertThat(shipped.getShippedAt()).isNotNull();
    
    assertThat(orderAdminService.ship(paid.getId())).contains("已发货");
    
    SalesOrder pending = orderMapper.selectOne(Wrappers.<SalesOrder>lambdaQuery()
                                                       .eq(SalesOrder::getStatus,
                                                           OrderAdminService.STATUS_PENDING_PAYMENT)
                                                       .last("LIMIT 1"));
    assertThat(orderAdminService.ship(pending.getId())).contains("还未支付");
}

private Category firstSecondLevel() {
    return categoryMapper.selectOne(Wrappers.<Category>lambdaQuery()
                                            .isNotNull(Category::getParentId)
                                            .last("LIMIT 1"));
}

}

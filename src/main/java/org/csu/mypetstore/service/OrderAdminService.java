package org.csu.mypetstore.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.csu.mypetstore.entity.SalesOrder;
import org.csu.mypetstore.entity.SalesOrderItem;
import org.csu.mypetstore.entity.User;
import org.csu.mypetstore.mapper.SalesOrderItemMapper;
import org.csu.mypetstore.mapper.SalesOrderMapper;
import org.csu.mypetstore.mapper.UserMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * 全站订单查询与发货。只能查、只能把 PAID 推成 SHIPPED，不能改金额、明细或凭证。
 */
@Service
public class OrderAdminService {

public static final String STATUS_PAID = "PAID";
public static final String STATUS_SHIPPED = "SHIPPED";
public static final String STATUS_COMPLETED = "COMPLETED";
public static final String STATUS_CANCELLED = "CANCELLED";
public static final String STATUS_PENDING_PAYMENT = "PENDING_PAYMENT";

/** 状态中文名：模板和文案共用，避免页面上写死映射表 */
public static final java.util.Map<String, String> STATUS_LABELS = java.util.Map.of(
        STATUS_PENDING_PAYMENT, "待付款",
        STATUS_PAID, "待发货",
        STATUS_SHIPPED, "已发货",
        STATUS_COMPLETED, "已完成",
        STATUS_CANCELLED, "已取消");

private final SalesOrderMapper orderMapper;
private final SalesOrderItemMapper orderItemMapper;
private final UserMapper userMapper;

public OrderAdminService(SalesOrderMapper orderMapper, SalesOrderItemMapper orderItemMapper,
                         UserMapper userMapper) {
    this.orderMapper = orderMapper;
    this.orderItemMapper = orderItemMapper;
    this.userMapper = userMapper;
}

public Page<SalesOrder> search(String status, String orderNo, long page, long pageSize) {
    var query = Wrappers.<SalesOrder>lambdaQuery()
                        .eq(status != null, SalesOrder::getStatus, status)
                        .eq(orderNo != null && !orderNo.isBlank(), SalesOrder::getOrderNo, orderNo)
                        .orderByDesc(SalesOrder::getCreatedAt)
                        .orderByDesc(SalesOrder::getId);
    return orderMapper.selectPage(new Page<>(page, pageSize), query);
}

public Optional<SalesOrder> find(Long id) {
    return Optional.ofNullable(orderMapper.selectById(id));
}

public List<SalesOrderItem> items(Long orderId) {
    return orderItemMapper.selectList(Wrappers.<SalesOrderItem>lambdaQuery()
                                              .eq(SalesOrderItem::getOrderId, orderId)
                                              .orderByAsc(SalesOrderItem::getId));
}

public Optional<User> buyer(Long userId) {
    return Optional.ofNullable(userMapper.selectById(userId));
}

/**
 * 发货：条件 UPDATE 保证只有 PAID 能转 SHIPPED，重复发货不会改写首次发货时间。
 */
@Transactional
public String ship(Long orderId) {
    SalesOrder order = orderMapper.selectById(orderId);
    if (order == null)
        return "订单不存在";
    
    int affected = orderMapper.update(null, Wrappers.<SalesOrder>lambdaUpdate()
                                                    .set(SalesOrder::getStatus, STATUS_SHIPPED)
                                                    .set(SalesOrder::getShippedAt, LocalDateTime.now())
                                                    .eq(SalesOrder::getId, orderId)
                                                    .eq(SalesOrder::getStatus, STATUS_PAID));
    if (affected == 0)
        return switch (order.getStatus()) {
            case STATUS_SHIPPED -> "该订单已发货";
            case STATUS_COMPLETED -> "该订单已完成";
            case STATUS_CANCELLED -> "该订单已取消，不能发货";
            case STATUS_PENDING_PAYMENT -> "该订单还未支付，不能发货";
            default -> "当前状态不可发货";
        };
    return null;
}

}

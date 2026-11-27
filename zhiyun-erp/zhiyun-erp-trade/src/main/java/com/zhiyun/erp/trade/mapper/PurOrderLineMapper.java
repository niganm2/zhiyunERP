package com.zhiyun.erp.trade.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zhiyun.erp.trade.entity.PurOrderLine;

/**
 * 采购订单明细 Mapper：明细按 orderId 批量查询、批量插入、按 orderId 删除。
 */
public interface PurOrderLineMapper extends BaseMapper<PurOrderLine> {
}

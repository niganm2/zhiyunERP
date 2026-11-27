package com.zhiyun.erp.trade.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zhiyun.erp.trade.entity.SalOutboundLine;
import org.apache.ibatis.annotations.Mapper;

/**
 * 销售出库单明细 Mapper：明细全量替换时先按 outbound_id 删除再批量插入。
 */
@Mapper
public interface SalOutboundLineMapper extends BaseMapper<SalOutboundLine> {
}

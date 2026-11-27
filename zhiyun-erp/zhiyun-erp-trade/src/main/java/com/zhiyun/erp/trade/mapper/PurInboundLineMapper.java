package com.zhiyun.erp.trade.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zhiyun.erp.trade.entity.PurInboundLine;

/**
 * 采购入库单明细 Mapper，明细全量替换时为物理删除。
 */
public interface PurInboundLineMapper extends BaseMapper<PurInboundLine> {
}

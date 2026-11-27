package com.zhiyun.erp.platform.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zhiyun.erp.platform.entity.BomLine;

/**
 * BOM 明细 Mapper。
 * 明细按 bom_id 批量查询、批量插入、批量删除，全部使用 BaseMapper 的内置方法。
 */
public interface BomLineMapper extends BaseMapper<BomLine> {
}

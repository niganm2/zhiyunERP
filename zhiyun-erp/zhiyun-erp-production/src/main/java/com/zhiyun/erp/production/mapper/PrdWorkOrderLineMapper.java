package com.zhiyun.erp.production.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zhiyun.erp.production.entity.PrdWorkOrderLine;
import org.apache.ibatis.annotations.Mapper;

/**
 * 工单用料明细 Mapper。
 */
@Mapper
public interface PrdWorkOrderLineMapper extends BaseMapper<PrdWorkOrderLine> {
}

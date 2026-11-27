package com.zhiyun.erp.trade.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zhiyun.erp.trade.entity.SalOrder;
import org.apache.ibatis.annotations.Mapper;

/**
 * 销售订单主表 Mapper：单表 CRUD 由 MyBatis-Plus 提供，复杂统计写在 XML 中。
 */
@Mapper
public interface SalOrderMapper extends BaseMapper<SalOrder> {
}

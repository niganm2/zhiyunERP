package com.zhiyun.erp.inventory.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zhiyun.erp.inventory.entity.InvReservation;
import org.apache.ibatis.annotations.Mapper;

/**
 * 库存预占 Mapper：行级唯一键 (biz_type, biz_doc_no, line_no) 兜底幂等。
 */
@Mapper
public interface InvReservationMapper extends BaseMapper<InvReservation> {
}

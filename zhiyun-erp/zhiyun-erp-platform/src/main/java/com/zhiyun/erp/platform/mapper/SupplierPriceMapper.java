package com.zhiyun.erp.platform.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zhiyun.erp.platform.entity.SupplierPrice;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Param;

/**
 * 供应商价格 Mapper。
 */
public interface SupplierPriceMapper extends BaseMapper<SupplierPrice> {

    /**
     * 物理删除供应商价格。
     * md_supplier_price 上有唯一键 (supplier_id, material_id, effective_date)，
     * 若走 @TableLogic 逻辑删除，已删行仍占用唯一键，会导致同一供应商 + 物料 + 生效日期无法再次新增。
     * 历史价格在 MRP 建议中已冗余保存，故此处直接物理删除。
     */
    @Delete("DELETE FROM md_supplier_price WHERE id = #{id}")
    int deletePhysically(@Param("id") Long id);
}

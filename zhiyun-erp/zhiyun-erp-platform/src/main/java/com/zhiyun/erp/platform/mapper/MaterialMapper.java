package com.zhiyun.erp.platform.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zhiyun.erp.platform.entity.Material;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 物料表 Mapper。
 * 由 PlatformApplication 上的 @MapperScan 统一注册，无需 @Mapper 注解。
 */
public interface MaterialMapper extends BaseMapper<Material> {

    /**
     * 统计物料被 BOM 引用的次数：
     * 既包括作为子件（md_bom_line.material_id），也包括作为父件/产出物料（md_bom.material_id）。
     * 删除物料前调用，> 0 则拒绝删除。
     */
    @Select("""
            SELECT (SELECT COUNT(*) FROM md_bom_line WHERE material_id = #{materialId})
                 + (SELECT COUNT(*) FROM md_bom WHERE material_id = #{materialId} AND deleted = 0)
            """)
    int countBomRef(@Param("materialId") Long materialId);
}

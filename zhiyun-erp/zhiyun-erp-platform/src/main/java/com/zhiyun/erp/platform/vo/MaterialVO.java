package com.zhiyun.erp.platform.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 物料列表 / 详情返回体。
 * 在表字段基础上补充分类名称、单位名称，避免前端二次查询。
 */
@Data
public class MaterialVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键，输出为字符串（全局 Jackson 处理） */
    private Long id;

    /** 物料编码 */
    private String materialCode;

    /** 物料名称 */
    private String materialName;

    /** 分类 ID */
    private Long categoryId;

    /** 分类名称，由 md_material_category 拼装 */
    private String categoryName;

    /** 单位 ID */
    private Long unitId;

    /** 单位名称，由 md_unit 拼装 */
    private String unitName;

    /** 物料类型：1 原材料 2 半成品 3 成品 4 外购件 */
    private Integer materialType;

    /** 规格型号 */
    private String spec;

    /** 安全库存 */
    private BigDecimal safetyStock;

    /** 移动加权平均成本，只读 */
    private BigDecimal avgCost;

    /** 标准成本 */
    private BigDecimal standardCost;

    /** 状态：1 启用 0 停用 */
    private Integer status;

    /** 乐观锁版本号，修改时必须原样回传 */
    private Integer version;

    /** 备注 */
    private String remark;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;
}

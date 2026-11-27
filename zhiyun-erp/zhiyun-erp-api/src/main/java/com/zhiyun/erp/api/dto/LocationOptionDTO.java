package com.zhiyun.erp.api.dto;

import lombok.Data;

/**
 * 货位下拉精简信息，采购入库单按仓库过滤货位时使用。
 */
@Data
public class LocationOptionDTO {

    /** 货位主键（雪花 ID，序列化为字符串） */
    private Long id;

    /** 所属仓库 ID，前端联动过滤用 */
    private Long warehouseId;

    /** 货位编码 */
    private String locationCode;

    /** 货位名称 */
    private String locationName;

    /** 状态：1 启用 0 停用 */
    private Integer status;
}

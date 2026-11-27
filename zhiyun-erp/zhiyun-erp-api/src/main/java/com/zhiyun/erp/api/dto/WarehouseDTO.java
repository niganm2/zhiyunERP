package com.zhiyun.erp.api.dto;

import lombok.Data;

/**
 * 仓库精简信息，采购入库单选择仓库时展示与选择用。
 */
@Data
public class WarehouseDTO {

    /** 仓库主键（雪花 ID，序列化为字符串） */
    private Long id;

    /** 仓库编码 */
    private String warehouseCode;

    /** 仓库名称 */
    private String warehouseName;

    /** 仓库地址 */
    private String address;

    /** 仓库负责人 */
    private String manager;

    /** 状态：1 启用 0 停用 */
    private Integer status;
}

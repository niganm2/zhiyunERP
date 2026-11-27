package com.zhiyun.erp.api.dto;

import lombok.Data;

import java.util.List;

/**
 * 启用 BOM 选项：供生产服务 MRP 运算按物料快速查找 BOM 并逐层展开。
 * 同一产出物料只返回一条（生效日期最新、ID 最大的启用版本）。
 */
@Data
public class BomOptionDTO {

    /** BOM 编码 */
    private String bomCode;

    /** 产出物料（父件）ID */
    private Long materialId;

    /** BOM 版本号 */
    private String bomVersion;

    /** 子件明细 */
    private List<BomLineOptionDTO> lines;
}

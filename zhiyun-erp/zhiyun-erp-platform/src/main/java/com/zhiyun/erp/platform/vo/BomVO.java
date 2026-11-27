package com.zhiyun.erp.platform.vo;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * BOM 展示对象。
 * 列表页只填头部字段与 lineCount（明细条数），lines 为 null；
 * 详情页额外填充 lines，前端可据此展示主从结构。
 */
@Data
public class BomVO {

    /** 主键 */
    private Long id;

    /** BOM 编码 */
    private String bomCode;

    /** 产出物料 ID */
    private Long materialId;

    /** 产出物料编码 */
    private String materialCode;

    /** 产出物料名称 */
    private String materialName;

    /** 产出物料计量单位 */
    private String unitName;

    /** 版本号 */
    private String bomVersion;

    /** 生效日期 */
    private LocalDate effectiveDate;

    /** 状态：1 启用 0 停用 */
    private Integer status;

    /** 备注 */
    private String remark;

    /** 明细行数，列表页用于展示「共 N 个子件」 */
    private Integer lineCount;

    /** 明细行，仅详情接口返回 */
    private List<BomLineVO> lines;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;
}

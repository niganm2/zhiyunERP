package com.zhiyun.erp.production.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 生产工单出参：列表只返回头部（lines 为 null），详情返回物料名称与用料明细。
 */
@Data
public class WorkOrderVO {

    /** 主键 */
    private Long id;

    /** 工单号 */
    private String woNo;

    /** 产出物料 ID */
    private Long materialId;

    /** 产出物料编码（Feign 补齐） */
    private String materialCode;

    /** 产出物料名称（Feign 补齐） */
    private String materialName;

    /** 产出物料规格（Feign 补齐） */
    private String spec;

    /** 产出物料单位（Feign 补齐） */
    private String unitName;

    /** 计划生产数量 */
    private BigDecimal planQty;

    /** 已完工入库数量 */
    private BigDecimal finishedQty;

    /** 未完工数量 = 计划数量 − 已完工数量 */
    private BigDecimal remainQty;

    /** 计划开工日期 */
    private LocalDate planStart;

    /** 计划完工日期 */
    private LocalDate planEnd;

    /** 实际开工时间 */
    private LocalDateTime actualStart;

    /** 实际完工时间 */
    private LocalDateTime actualEnd;

    /** 状态：0 草稿 / 1 已下达 / 2 生产中 / 3 已完工 / 4 已关闭 */
    private Integer status;

    /** 备注 */
    private String remark;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 用料明细行数：列表页展示，避免加载全部明细 */
    private Integer lineCount;

    /** 用料明细：仅详情接口返回 */
    private List<WorkOrderLineVO> lines;
}

package com.zhiyun.erp.production.vo;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 生产领料单出参：列表只返回头部（lines 为 null），详情返回明细。
 */
@Data
public class IssueVO {

    /** 主键 */
    private Long id;

    /** 领料单号 */
    private String issueNo;

    /** 来源工单 ID */
    private Long workOrderId;

    /** 来源工单号（Feign / 本服务补齐） */
    private String workOrderNo;

    /** 产出物料名称：列表上直接看出领料用于生产什么 */
    private String productName;

    /** 领料仓库 ID */
    private Long warehouseId;

    /** 仓库编码（Feign 补齐） */
    private String warehouseCode;

    /** 仓库名称（Feign 补齐） */
    private String warehouseName;

    /** 领料日期 */
    private LocalDate issueDate;

    /** 状态：0 草稿 / 1 已领料 */
    private Integer status;

    /** 备注 */
    private String remark;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 明细行数：列表页展示 */
    private Integer lineCount;

    /** 领料明细：仅详情接口返回 */
    private List<IssueLineVO> lines;
}

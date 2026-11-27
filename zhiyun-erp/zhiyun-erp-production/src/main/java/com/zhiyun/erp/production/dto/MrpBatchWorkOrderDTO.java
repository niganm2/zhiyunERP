package com.zhiyun.erp.production.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;

/**
 * MRP 生产建议批量转生产工单入参。
 * 每个建议生成一张独立工单，计划数量取建议数量，计划日期与备注整批共用。
 */
@Data
public class MrpBatchWorkOrderDTO {

    /** 选中的 MRP 生产建议行 ID 列表，至少一条 */
    @NotEmpty(message = "请至少选择一条生产建议")
    private List<Long> suggestionIds;

    /** 计划开工日期；为空默认取当天 */
    private LocalDate planStart;

    /** 计划完工日期；为空默认计划开工日期 + 7 天 */
    private LocalDate planEnd;

    /** 备注；为空时写入「MRP 批量转单生成」 */
    @Size(max = 255, message = "备注不能超过 255 个字符")
    private String remark;
}

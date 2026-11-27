package com.zhiyun.erp.trade.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;

/**
 * 采购订单新增 / 修改入参：头部字段 + 明细全量列表。
 * 修改时明细按「全量替换」处理，前端需把完整明细一起提交；
 * 合计数量与合计金额不接收前端值，由后端根据明细计算，避免金额被篡改。
 */
@Data
public class PurOrderSaveDTO {

    /** 主键；新增时为空，修改时必填 */
    private Long id;

    /** 供应商 ID，必须是启用状态的供应商 */
    @NotNull(message = "供应商不能为空")
    private Long supplierId;

    /** 下单日期 */
    @NotNull(message = "下单日期不能为空")
    private LocalDate orderDate;

    /** 期望到货日期，可为空 */
    private LocalDate expectDate;

    /** 备注 */
    @Size(max = 255, message = "备注不能超过 255 个字符")
    private String remark;

    /** 明细行，至少一行；@Valid 保证每个子行都会执行自身校验 */
    @NotEmpty(message = "采购订单至少需要一行明细")
    @Valid
    private List<PurOrderLineSaveDTO> lines;
}

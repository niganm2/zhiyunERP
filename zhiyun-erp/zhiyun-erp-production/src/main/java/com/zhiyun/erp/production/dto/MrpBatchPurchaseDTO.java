package com.zhiyun.erp.production.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;

/**
 * MRP 采购建议批量转采购订单入参。
 * 选中的多条采购建议合并为一张采购订单（多明细行），供应商与日期整单共用。
 */
@Data
public class MrpBatchPurchaseDTO {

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

    /** 明细行：每条对应一条 MRP 采购建议，至少一行 */
    @NotEmpty(message = "请至少选择一条采购建议")
    @Valid
    private List<MrpBatchPurchaseLineDTO> lines;
}

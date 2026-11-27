package com.zhiyun.erp.production.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;

/**
 * MRP 采购建议按供应商分组批量转单入参。
 * 供应商、单价、税率由 MRP 运算时回填到建议行，此处只需选择建议与整单日期。
 */
@Data
public class MrpSupplierBatchPurchaseDTO {

    /** 选中的 MRP 采购建议行 ID 列表，至少一条 */
    @NotEmpty(message = "请至少选择一条采购建议")
    private List<Long> suggestionIds;

    /** 下单日期，同一批内各供应商采购订单共用 */
    @NotNull(message = "下单日期不能为空")
    private LocalDate orderDate;

    /** 期望到货日期，可为空 */
    private LocalDate expectDate;

    /** 备注 */
    @Size(max = 255, message = "备注不能超过 255 个字符")
    private String remark;
}

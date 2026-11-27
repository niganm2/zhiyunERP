package com.zhiyun.erp.production.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 领料明细入参：一行表示本次从某个货位领用某物料多少数量。
 */
@Data
public class IssueLineSaveDTO {

    /** 来源工单用料行 ID：必须属于本单工单，且领用数量不得超过该行剩余需求 */
    @NotNull(message = "来源工单用料行不能为空")
    private Long sourceLineId;

    /** 领用物料 ID，必须与来源工单用料行的物料一致 */
    @NotNull(message = "领用物料不能为空")
    private Long materialId;

    /** 本次领用数量，必须大于 0 */
    @NotNull(message = "领用数量不能为空")
    @DecimalMin(value = "0.0001", message = "领用数量必须大于 0")
    @DecimalMax(value = "999999999.9999", message = "领用数量不能超过 999999999.9999")
    private BigDecimal qty;

    /** 领料货位 ID，可为空表示不指定（由库存按物料 + 仓库匹配） */
    private Long locationId;
}

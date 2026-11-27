package com.zhiyun.erp.trade.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;

/**
 * 销售出库单新增 / 修改入参。
 * 客户与来源单号由后端按来源销售订单补齐；合计由后端按明细汇总。
 */
@Data
public class SalOutboundSaveDTO {

    /** 主键；新增时为空，修改时必填 */
    private Long id;

    /** 来源销售订单 ID：出库明细来源行必须属于该订单 */
    @NotNull(message = "来源销售订单不能为空")
    private Long sourceOrderId;

    /** 发货仓库 ID，必须是启用状态的仓库 */
    @NotNull(message = "发货仓库不能为空")
    private Long warehouseId;

    /** 出库日期 */
    @NotNull(message = "出库日期不能为空")
    private LocalDate outboundDate;

    /** 备注 */
    @Size(max = 255, message = "备注不能超过 255 个字符")
    private String remark;

    /** 明细行，至少一行 */
    @NotEmpty(message = "出库单至少需要一行明细")
    @Valid
    private List<SalOutboundLineSaveDTO> lines;
}

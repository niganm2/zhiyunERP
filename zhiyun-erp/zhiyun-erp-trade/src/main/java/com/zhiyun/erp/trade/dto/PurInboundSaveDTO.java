package com.zhiyun.erp.trade.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;

/**
 * 采购入库单新增 / 修改入参：头部字段 + 明细全量列表。
 * 供应商与来源单号由后端按来源采购订单补齐，不接收前端值；
 * 合计数量与合计金额同理，由后端根据明细计算，避免被篡改。
 */
@Data
public class PurInboundSaveDTO {

    /** 主键；新增时为空，修改时必填 */
    private Long id;

    /** 来源采购订单 ID，必须是已审核且未关闭的采购订单 */
    @NotNull(message = "来源采购订单不能为空")
    private Long sourceOrderId;

    /** 收货仓库 ID，必须是启用状态的仓库 */
    @NotNull(message = "收货仓库不能为空")
    private Long warehouseId;

    /** 入库日期 */
    @NotNull(message = "入库日期不能为空")
    private LocalDate inboundDate;

    /** 备注 */
    @Size(max = 255, message = "备注不能超过 255 个字符")
    private String remark;

    /** 明细行，至少一行；@Valid 保证每个子行都会执行自身校验 */
    @NotEmpty(message = "采购入库单至少需要一行明细")
    @Valid
    private List<PurInboundLineSaveDTO> lines;
}

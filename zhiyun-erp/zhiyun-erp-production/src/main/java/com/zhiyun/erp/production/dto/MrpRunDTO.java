package com.zhiyun.erp.production.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;

/**
 * MRP 运算入参。
 * 需求来源固定为「已审核 / 部分出库销售订单的未发货明细」，此处只控制范围与扣减口径。
 */
@Data
public class MrpRunDTO {

    /** 运算日期：作为本次运算的业务日期，同时作为转生产工单的默认计划开工日期 */
    @NotNull(message = "运算日期不能为空")
    private LocalDate planDate;

    /** 需求截止日期：只纳入交货日期不晚于该日期的销售订单；为空表示不限 */
    private LocalDate dateTo;

    /** 是否扣减库存：true 时用库存可用量冲抵毛需求；为空默认 true */
    private Boolean useStock;

    /** 是否扣减已预占量：true 时可用量 = 现有量 − 锁库量；为空默认 true */
    private Boolean useReserved;
}

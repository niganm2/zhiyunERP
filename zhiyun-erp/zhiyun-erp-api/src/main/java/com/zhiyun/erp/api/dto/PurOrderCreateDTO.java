package com.zhiyun.erp.api.dto;

import lombok.Data;

import java.util.List;

/**
 * 跨服务创建采购订单入参（生产服务 MRP 批量转采购单时调用交易服务）。
 * 日期统一用 yyyy-MM-dd 字符串传输，避免 Feign 对 LocalDate 的参数编码差异。
 */
@Data
public class PurOrderCreateDTO {

    /** 供应商 ID，必须是启用状态的供应商 */
    private Long supplierId;

    /** 下单日期，格式 yyyy-MM-dd */
    private String orderDate;

    /** 期望到货日期，格式 yyyy-MM-dd，可为空 */
    private String expectDate;

    /** 备注 */
    private String remark;

    /** 明细行，至少一行 */
    private List<PurOrderCreateLineDTO> lines;
}

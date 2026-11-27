package com.zhiyun.erp.api.client;

import com.zhiyun.erp.api.dto.PurOrderBriefDTO;
import com.zhiyun.erp.api.dto.PurOrderCreateDTO;
import com.zhiyun.erp.api.dto.SalesDemandDTO;
import com.zhiyun.erp.common.api.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

/**
 * 交易服务（erp-trade）的跨服务调用契约。
 * 当前暴露 MRP 所需的销售订单未发货需求查询，以及 MRP 批量转采购单所需的采购订单创建 / 回查。
 */
@FeignClient(name = "erp-trade", contextId = "tradeClient")
public interface TradeClient {

    /**
     * 查询已审核 / 部分出库销售订单的未发货需求行。
     * dateTo 传 yyyy-MM-dd 字符串（Feign 对 LocalDate 的默认编码格式与 Spring MVC 解析不一致，故用字符串）；
     * 为空表示不限交货日期。
     */
    @GetMapping("/api/trade/sales/order/mrp-demand")
    Result<List<SalesDemandDTO>> listSalesDemand(@RequestParam(value = "dateTo", required = false) String dateTo);

    /**
     * 创建采购订单草稿，返回采购订单主键。
     * 明细至少一行，供应商与物料必须在交易服务侧校验通过。
     */
    @PostMapping("/api/trade/purchase/order")
    Result<Long> createPurOrder(@RequestBody PurOrderCreateDTO dto);

    /**
     * 查询采购订单详情，仅取订单号等简要信息（MRP 转单后回写建议行）。
     */
    @GetMapping("/api/trade/purchase/order/{id}")
    Result<PurOrderBriefDTO> getPurOrder(@PathVariable("id") Long id);
}

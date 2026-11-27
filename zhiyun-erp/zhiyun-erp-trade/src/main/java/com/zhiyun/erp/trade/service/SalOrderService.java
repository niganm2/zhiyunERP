package com.zhiyun.erp.trade.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhiyun.erp.api.client.InventoryClient;
import com.zhiyun.erp.api.client.PlatformClient;
import com.zhiyun.erp.api.dto.CustomerDTO;
import com.zhiyun.erp.api.dto.MaterialOptionDTO;
import com.zhiyun.erp.api.dto.SalesDemandDTO;
import com.zhiyun.erp.api.dto.StockReleaseRequest;
import com.zhiyun.erp.api.dto.StockReserveLineDTO;
import com.zhiyun.erp.api.dto.StockReserveRequest;
import com.zhiyun.erp.api.dto.WarehouseDTO;
import com.zhiyun.erp.common.api.PageResult;
import com.zhiyun.erp.common.api.Result;
import com.zhiyun.erp.common.api.ResultCode;
import com.zhiyun.erp.common.exception.BusinessException;
import com.zhiyun.erp.trade.dto.SalOrderLineSaveDTO;
import com.zhiyun.erp.trade.dto.SalOrderQuery;
import com.zhiyun.erp.trade.dto.SalOrderSaveDTO;
import com.zhiyun.erp.trade.entity.SalOrder;
import com.zhiyun.erp.trade.entity.SalOrderLine;
import com.zhiyun.erp.trade.mapper.SalOrderLineMapper;
import com.zhiyun.erp.trade.mapper.SalOrderMapper;
import com.zhiyun.erp.trade.vo.SalOrderLineVO;
import com.zhiyun.erp.trade.vo.SalOrderVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 销售订单服务：单号生成、明细全量替换、状态机流转、信用额度校验、主数据 Feign 补齐。
 *
 * 状态机：0 草稿 → 1 已审核 → 2 部分出库 → 3 已完成；1/2 可关闭为 4。
 * 只有草稿允许修改和删除，审核后明细锁定，避免已出库单据被篡改。
 */
@Service
@RequiredArgsConstructor
public class SalOrderService {

    /** 草稿：可编辑、可删除、可审核 */
    private static final int STATUS_DRAFT = 0;

    /** 已审核：明细锁定，等待出库 */
    private static final int STATUS_AUDITED = 1;

    /** 部分出库：至少一行已发货，尚未全部发完 */
    private static final int STATUS_PARTIAL_OUTBOUND = 2;

    /** 已完成：全部明细发完，终态 */
    private static final int STATUS_COMPLETED = 3;

    /** 已关闭：人工终止，终态 */
    private static final int STATUS_CLOSED = 4;

    /** 当前阶段未接入登录，创建人 / 更新人固定为 0 */
    private static final Long CURRENT_USER_ID = 0L;

    /** 库存预占业务类型：销售订单 */
    private static final int RESERVE_BIZ_TYPE = 1;

    private final SalOrderMapper salOrderMapper;
    private final SalOrderLineMapper salOrderLineMapper;
    private final PlatformClient platformClient;
    private final InventoryClient inventoryClient;
    private final DocNoService docNoService;

    /**
     * 分页查询销售订单。
     * 明细行数用一次 IN 查询后在内存分组统计，避免 N+1；客户名称由 Feign 批量补齐。
     */
    public PageResult<SalOrderVO> page(SalOrderQuery query) {
        Page<SalOrder> page = new Page<>(query.getPageNo(), query.getPageSize());

        LambdaQueryWrapper<SalOrder> wrapper = new LambdaQueryWrapper<SalOrder>()
                .like(StringUtils.hasText(query.getKeyword()), SalOrder::getOrderNo, query.getKeyword())
                .eq(query.getCustomerId() != null, SalOrder::getCustomerId, query.getCustomerId())
                .eq(query.getStatus() != null, SalOrder::getStatus, query.getStatus())
                .ge(query.getDateFrom() != null, SalOrder::getOrderDate, query.getDateFrom())
                .le(query.getDateTo() != null, SalOrder::getOrderDate, query.getDateTo())
                .orderByDesc(SalOrder::getOrderDate)
                .orderByDesc(SalOrder::getCreateTime);

        salOrderMapper.selectPage(page, wrapper);

        List<SalOrder> records = page.getRecords();
        if (records.isEmpty()) {
            return PageResult.of(0, page.getCurrent(), page.getSize(), List.of());
        }

        List<Long> orderIds = records.stream().map(SalOrder::getId).toList();
        Map<Long, Long> lineCountMap = countLines(orderIds);
        Map<Long, CustomerDTO> customerMap = loadCustomerMap();

        List<SalOrderVO> vos = records.stream()
                .map(order -> toVO(order, customerMap, lineCountMap.getOrDefault(order.getId(), 0L)))
                .toList();

        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), vos);
    }

    /**
     * 查询订单详情：头部 + 明细，客户与物料信息由 Feign 补齐。
     */
    public SalOrderVO getDetail(Long id) {
        SalOrder order = salOrderMapper.selectById(id);
        if (order == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "销售订单不存在");
        }

        List<SalOrderLine> lines = salOrderLineMapper.selectList(new LambdaQueryWrapper<SalOrderLine>()
                .eq(SalOrderLine::getOrderId, id)
                .orderByAsc(SalOrderLine::getLineNo));

        Map<Long, CustomerDTO> customerMap = loadCustomerMap();
        Map<Long, MaterialOptionDTO> materialMap = loadMaterialMap();

        SalOrderVO vo = toVO(order, customerMap, (long) lines.size());
        vo.setLines(lines.stream().map(line -> toLineVO(line, materialMap)).toList());
        return vo;
    }

    /**
     * 查询 MRP 独立需求：已审核 / 部分出库销售订单的未发货明细。
     * 只统计 未发货数量 > 0 的行；dateTo 非空时按交货日期过滤（未填交货日期的订单也纳入）。
     */
    public List<SalesDemandDTO> listMrpDemand(LocalDate dateTo) {
        LambdaQueryWrapper<SalOrder> wrapper = new LambdaQueryWrapper<SalOrder>()
                .in(SalOrder::getStatus, STATUS_AUDITED, STATUS_PARTIAL_OUTBOUND);
        if (dateTo != null) {
            // 交货日期为空的订单无法判断交期，保守纳入需求，避免漏算
            wrapper.and(w -> w.isNull(SalOrder::getDeliveryDate)
                    .or()
                    .le(SalOrder::getDeliveryDate, dateTo));
        }
        wrapper.orderByAsc(SalOrder::getDeliveryDate).orderByAsc(SalOrder::getOrderNo);

        List<SalOrder> orders = salOrderMapper.selectList(wrapper);
        if (orders.isEmpty()) {
            return List.of();
        }

        Map<Long, SalOrder> orderMap = orders.stream()
                .collect(Collectors.toMap(SalOrder::getId, Function.identity(), (a, b) -> a));
        List<SalOrderLine> lines = salOrderLineMapper.selectList(new LambdaQueryWrapper<SalOrderLine>()
                .in(SalOrderLine::getOrderId, orderMap.keySet())
                .orderByAsc(SalOrderLine::getOrderId)
                .orderByAsc(SalOrderLine::getLineNo));

        List<SalesDemandDTO> demands = new ArrayList<>();
        for (SalOrderLine line : lines) {
            BigDecimal shipped = line.getShippedQty() == null ? BigDecimal.ZERO : line.getShippedQty();
            BigDecimal remain = line.getQty().subtract(shipped);
            if (remain.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }
            SalOrder order = orderMap.get(line.getOrderId());
            SalesDemandDTO dto = new SalesDemandDTO();
            dto.setOrderNo(order.getOrderNo());
            dto.setMaterialId(line.getMaterialId());
            dto.setRemainQty(remain);
            dto.setDeliveryDate(order.getDeliveryDate());
            demands.add(dto);
        }
        return demands;
    }

    /**
     * 新增销售订单：生成单号、校验主数据、后端计算金额，头部与明细在同一事务内写入。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long save(SalOrderSaveDTO dto) {
        Map<Long, CustomerDTO> customerMap = loadCustomerMap();
        if (!customerMap.containsKey(dto.getCustomerId())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "客户不存在或已停用");
        }
        validateLines(dto.getLines(), loadMaterialMap());

        SalOrder order = new SalOrder();
        order.setOrderNo(docNoService.nextSalesOrderNo());
        order.setCustomerId(dto.getCustomerId());
        order.setOrderDate(dto.getOrderDate());
        order.setDeliveryDate(dto.getDeliveryDate());
        order.setStatus(STATUS_DRAFT);
        // 信用校验标记：草稿未校验，审核时按客户额度校验后置 1
        order.setCreditCheckFlag(0);
        order.setRemark(dto.getRemark() == null ? "" : dto.getRemark());
        order.setCreateBy(CURRENT_USER_ID);
        order.setUpdateBy(CURRENT_USER_ID);
        fillTotals(order, dto.getLines());

        salOrderMapper.insert(order);
        insertLines(order.getId(), dto.getLines());

        return order.getId();
    }

    /**
     * 修改销售订单：只有草稿可改，明细全量替换，合计金额重新计算。
     * 条件里带 status=0，防止「编辑时订单刚被审核」造成的并发覆盖。
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(SalOrderSaveDTO dto) {
        if (dto.getId() == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "销售订单 ID 不能为空");
        }
        SalOrder order = salOrderMapper.selectById(dto.getId());
        if (order == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "销售订单不存在");
        }
        if (order.getStatus() != STATUS_DRAFT) {
            throw new BusinessException(ResultCode.CONFLICT, "只有草稿状态可以修改");
        }

        Map<Long, CustomerDTO> customerMap = loadCustomerMap();
        if (!customerMap.containsKey(dto.getCustomerId())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "客户不存在或已停用");
        }
        validateLines(dto.getLines(), loadMaterialMap());

        SalOrder header = new SalOrder();
        fillTotals(header, dto.getLines());
        int rows = salOrderMapper.update(null, new LambdaUpdateWrapper<SalOrder>()
                .eq(SalOrder::getId, dto.getId())
                .eq(SalOrder::getStatus, STATUS_DRAFT)
                .set(SalOrder::getCustomerId, dto.getCustomerId())
                .set(SalOrder::getOrderDate, dto.getOrderDate())
                .set(SalOrder::getDeliveryDate, dto.getDeliveryDate())
                .set(SalOrder::getRemark, dto.getRemark() == null ? "" : dto.getRemark())
                .set(SalOrder::getTotalQty, header.getTotalQty())
                .set(SalOrder::getTotalAmount, header.getTotalAmount())
                .set(SalOrder::getUpdateBy, CURRENT_USER_ID));
        if (rows == 0) {
            throw new BusinessException(ResultCode.CONFLICT, "订单状态已变化，请刷新后重试");
        }

        salOrderLineMapper.delete(new LambdaQueryWrapper<SalOrderLine>()
                .eq(SalOrderLine::getOrderId, dto.getId()));
        insertLines(dto.getId(), dto.getLines());
    }

    /**
     * 审核销售订单：0 → 1，同时做信用额度校验与库存预占（可选）。
     * 信用规则：客户信用额度 > 0 且订单合计金额超过额度时拒绝审核；额度为 0 视为不限额。
     * 预占规则：allowShortage=true 时跳过库存预占，允许缺货下单；
     * 否则审核时按发货仓库对每行明细做库存预占（Feign 调库存服务），
     * 仓库级可用量不足则整单拒绝审核；预占成功后才把订单置为已审核。
     * 无论是否预占，都必须指定有效的发货仓库。
     * 审核时按当前明细重算合计，并用 status=0 条件更新防并发重复审核。
     */
    @Transactional(rollbackFor = Exception.class)
    public void audit(Long id, Long warehouseId, Boolean allowShortage) {
        SalOrder order = salOrderMapper.selectById(id);
        if (order == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "销售订单不存在");
        }
        if (order.getStatus() != STATUS_DRAFT) {
            throw new BusinessException(ResultCode.CONFLICT, "只有草稿状态可以审核");
        }

        List<SalOrderLine> lines = salOrderLineMapper.selectList(new LambdaQueryWrapper<SalOrderLine>()
                .eq(SalOrderLine::getOrderId, id));
        BigDecimal totalQty = lines.stream()
                .map(SalOrderLine::getQty)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalAmount = lines.stream()
                .map(SalOrderLine::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        totalAmount = totalAmount.setScale(2, RoundingMode.HALF_UP);

        // 信用额度校验：超额度直接拒绝，避免坏账风险；额度 0 表示不限额
        Map<Long, CustomerDTO> customerMap = loadCustomerMap();
        CustomerDTO customer = customerMap.get(order.getCustomerId());
        if (customer == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "客户不存在或已停用");
        }
        BigDecimal creditLimit = customer.getCreditLimit() == null ? BigDecimal.ZERO : customer.getCreditLimit();
        if (creditLimit.compareTo(BigDecimal.ZERO) > 0 && totalAmount.compareTo(creditLimit) > 0) {
            throw new BusinessException(ResultCode.CONFLICT,
                    "订单金额 " + totalAmount + " 超过客户信用额度 " + creditLimit + "，禁止审核");
        }

        // 累计信用额度校验：同一客户未结清订单（已审核 1 / 部分出库 2）金额合计 + 本次订单
        // 超过额度也拒绝；草稿、已完成、已关闭不计入。额度为 0 继续跳过。
        if (creditLimit.compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal existingAmount = salOrderMapper.selectList(new LambdaQueryWrapper<SalOrder>()
                            .eq(SalOrder::getCustomerId, order.getCustomerId())
                            .in(SalOrder::getStatus, STATUS_AUDITED, STATUS_PARTIAL_OUTBOUND)
                            .ne(SalOrder::getId, order.getId())
                            .eq(SalOrder::getDeleted, 0))
                    .stream()
                    .map(o -> o.getTotalAmount() == null ? BigDecimal.ZERO : o.getTotalAmount())
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal totalObligation = existingAmount.add(totalAmount);
            if (totalObligation.compareTo(creditLimit) > 0) {
                throw new BusinessException(ResultCode.CONFLICT,
                        "客户未结清订单合计 " + existingAmount.setScale(2, RoundingMode.HALF_UP)
                                + " + 本单 " + totalAmount + " = "
                                + totalObligation.setScale(2, RoundingMode.HALF_UP)
                                + "，超过信用额度 " + creditLimit + "，禁止审核");
            }
        }

        // 仓库校验：无论是否预占都必须有有效仓库
        if (warehouseId == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "审核时必须选择发货仓库");
        }
        if (!loadWarehouseMap().containsKey(warehouseId)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "发货仓库不存在或已停用");
        }

        // 库存预占：allowShortage=true 时跳过预占，允许缺货下单
        if (!Boolean.TRUE.equals(allowShortage)) {
            StockReserveRequest reserveRequest = new StockReserveRequest();
            reserveRequest.setBizType(RESERVE_BIZ_TYPE);
            reserveRequest.setBizDocNo(order.getOrderNo());
            reserveRequest.setWarehouseId(warehouseId);
            reserveRequest.setLines(lines.stream().map(line -> {
                StockReserveLineDTO l = new StockReserveLineDTO();
                l.setLineNo(line.getLineNo());
                l.setMaterialId(line.getMaterialId());
                l.setQty(line.getQty());
                return l;
            }).toList());
            Result<Void> reserveResult = inventoryClient.reserve(reserveRequest);
            if (reserveResult == null || reserveResult.getCode() != 200) {
                throw new BusinessException(ResultCode.CONFLICT,
                        "库存预占失败：" + (reserveResult == null ? "库存服务无响应" : reserveResult.getMessage()));
            }
        }

        // 允许缺货时在备注里打标，便于后续排查
        String finalRemark = order.getRemark() == null ? "" : order.getRemark();
        if (Boolean.TRUE.equals(allowShortage)) {
            finalRemark = finalRemark + " [允许缺货]";
        }

        int rows = salOrderMapper.update(null, new LambdaUpdateWrapper<SalOrder>()
                .eq(SalOrder::getId, id)
                .eq(SalOrder::getStatus, STATUS_DRAFT)
                .set(SalOrder::getStatus, STATUS_AUDITED)
                .set(SalOrder::getWarehouseId, warehouseId)
                .set(SalOrder::getCreditCheckFlag, 1)
                .set(SalOrder::getTotalQty, totalQty.setScale(4, RoundingMode.HALF_UP))
                .set(SalOrder::getTotalAmount, totalAmount)
                .set(SalOrder::getRemark, finalRemark)
                .set(SalOrder::getUpdateBy, CURRENT_USER_ID));
        if (rows == 0) {
            throw new BusinessException(ResultCode.CONFLICT, "订单状态已变化，请刷新后重试");
        }
    }

    /**
     * 关闭销售订单：1 / 2 → 4。
     * 草稿应走删除而非关闭，已完成是终态，均不允许关闭。
     * 关闭时按订单上保存的发货仓库整单释放剩余库存预占（已核销的行不受影响）。
     * 允许缺货下单（allowShortage=true）的订单未做预占，release 会返回无记录，这里跳过 release 直接关单。
     */
    @Transactional(rollbackFor = Exception.class)
    public void close(Long id) {
        SalOrder order = salOrderMapper.selectById(id);
        if (order == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "销售订单不存在");
        }

        // 允许缺货下单的订单未做库存预占，无需 release
        boolean allowShortageOrder = order.getRemark() != null
                && order.getRemark().contains("[允许缺货]");

        if (!allowShortageOrder) {
            if (order.getWarehouseId() == null || order.getWarehouseId() == 0L) {
                throw new BusinessException(ResultCode.CONFLICT, "订单缺少发货仓库，无法释放预占");
            }
            // 先释放预占：失败则整单不关闭；释放成功但状态更新失败会整体回滚
            StockReleaseRequest releaseRequest = new StockReleaseRequest();
            releaseRequest.setBizType(RESERVE_BIZ_TYPE);
            releaseRequest.setBizDocNo(order.getOrderNo());
            releaseRequest.setWarehouseId(order.getWarehouseId());
            Result<Void> releaseResult = inventoryClient.release(releaseRequest);
            if (releaseResult == null || releaseResult.getCode() != 200) {
                throw new BusinessException(ResultCode.CONFLICT,
                        "预占释放失败：" + (releaseResult == null ? "库存服务无响应" : releaseResult.getMessage()));
            }
        }

        int rows = salOrderMapper.update(null, new LambdaUpdateWrapper<SalOrder>()
                .eq(SalOrder::getId, id)
                .in(SalOrder::getStatus, STATUS_AUDITED, STATUS_PARTIAL_OUTBOUND)
                .set(SalOrder::getStatus, STATUS_CLOSED)
                .set(SalOrder::getUpdateBy, CURRENT_USER_ID));
        if (rows == 0) {
            throw new BusinessException(ResultCode.CONFLICT, "只有已审核或部分出库的订单可以关闭");
        }
    }

    /**
     * 删除销售订单：只有草稿可删。
     * 主表走 @TableLogic 逻辑删除留痕，明细表无 deleted 列，直接物理删除。
     */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        SalOrder order = salOrderMapper.selectById(id);
        if (order == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "销售订单不存在");
        }
        if (order.getStatus() != STATUS_DRAFT) {
            throw new BusinessException(ResultCode.CONFLICT, "只有草稿状态可以删除");
        }

        salOrderMapper.deleteById(id);
        salOrderLineMapper.delete(new LambdaQueryWrapper<SalOrderLine>()
                .eq(SalOrderLine::getOrderId, id));
    }

    /**
     * 按当前页订单 ID 批量统计明细行数，一次查询后在内存分组，避免 N+1。
     */
    private Map<Long, Long> countLines(List<Long> orderIds) {
        List<SalOrderLine> lines = salOrderLineMapper.selectList(new LambdaQueryWrapper<SalOrderLine>()
                .select(SalOrderLine::getOrderId)
                .in(SalOrderLine::getOrderId, orderIds));
        return lines.stream().collect(Collectors.groupingBy(SalOrderLine::getOrderId, Collectors.counting()));
    }

    /**
     * 拉取启用客户，转成 id → DTO 的映射，供页面展示补名称与审核时做信用校验。
     */
    private Map<Long, CustomerDTO> loadCustomerMap() {
        Result<List<CustomerDTO>> result = platformClient.listCustomerOptions();
        if (result == null || result.getData() == null) {
            return Map.of();
        }
        return result.getData().stream()
                .collect(Collectors.toMap(CustomerDTO::getId, Function.identity(), (a, b) -> a));
    }

    /**
     * 拉取启用仓库，转成 id → DTO 的映射，供审核 / 关闭时校验发货仓库。
     */
    private Map<Long, WarehouseDTO> loadWarehouseMap() {
        Result<List<WarehouseDTO>> result = platformClient.listWarehouseOptions();
        if (result == null || result.getData() == null) {
            return Map.of();
        }
        return result.getData().stream()
                .collect(Collectors.toMap(WarehouseDTO::getId, Function.identity(), (a, b) -> a));
    }

    /**
     * 拉取启用物料，转成 id → DTO 的映射，供校验物料状态和展示物料信息。
     */
    private Map<Long, MaterialOptionDTO> loadMaterialMap() {
        Result<List<MaterialOptionDTO>> result = platformClient.listMaterialOptions();
        if (result == null || result.getData() == null) {
            return Map.of();
        }
        return result.getData().stream()
                .collect(Collectors.toMap(MaterialOptionDTO::getId, Function.identity(), (a, b) -> a));
    }

    /**
     * 明细行校验：不能重复、物料必须存在且启用。
     */
    private void validateLines(List<SalOrderLineSaveDTO> lines, Map<Long, MaterialOptionDTO> materialMap) {
        Set<Long> materialIds = new HashSet<>();
        for (SalOrderLineSaveDTO line : lines) {
            if (!materialIds.add(line.getMaterialId())) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "明细中存在重复物料");
            }
            if (!materialMap.containsKey(line.getMaterialId())) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "物料不存在或已停用：" + line.getMaterialId());
            }
        }
    }

    /**
     * 计算合计：行金额 = 数量 × 单价（四舍五入 2 位），合计数量保留 4 位、合计金额保留 2 位。
     * 金额只由后端计算，前端传什么金额都不采信。
     */
    private void fillTotals(SalOrder order, List<SalOrderLineSaveDTO> lines) {
        BigDecimal totalQty = BigDecimal.ZERO;
        BigDecimal totalAmount = BigDecimal.ZERO;
        for (SalOrderLineSaveDTO line : lines) {
            BigDecimal amount = line.getQty().multiply(line.getPrice()).setScale(2, RoundingMode.HALF_UP);
            totalQty = totalQty.add(line.getQty());
            totalAmount = totalAmount.add(amount);
        }
        order.setTotalQty(totalQty.setScale(4, RoundingMode.HALF_UP));
        order.setTotalAmount(totalAmount.setScale(2, RoundingMode.HALF_UP));
    }

    /**
     * 批量插入明细：行号按提交顺序从 1 递增，已出库数量初始为 0。
     */
    private void insertLines(Long orderId, List<SalOrderLineSaveDTO> lines) {
        int lineNo = 1;
        for (SalOrderLineSaveDTO dto : lines) {
            SalOrderLine line = new SalOrderLine();
            line.setOrderId(orderId);
            line.setMaterialId(dto.getMaterialId());
            line.setQty(dto.getQty());
            line.setPrice(dto.getPrice());
            line.setTaxRate(dto.getTaxRate());
            line.setAmount(dto.getQty().multiply(dto.getPrice()).setScale(2, RoundingMode.HALF_UP));
            line.setShippedQty(BigDecimal.ZERO);
            line.setLineNo(lineNo++);
            salOrderLineMapper.insert(line);
        }
    }

    /**
     * 主表实体转 VO，并用客户映射补齐编码与名称。
     */
    private SalOrderVO toVO(SalOrder order, Map<Long, CustomerDTO> customerMap, long lineCount) {
        SalOrderVO vo = new SalOrderVO();
        vo.setId(order.getId());
        vo.setOrderNo(order.getOrderNo());
        vo.setCustomerId(order.getCustomerId());
        vo.setOrderDate(order.getOrderDate());
        vo.setDeliveryDate(order.getDeliveryDate());
        vo.setWarehouseId(order.getWarehouseId());
        vo.setTotalQty(order.getTotalQty());
        vo.setTotalAmount(order.getTotalAmount());
        vo.setCreditCheckFlag(order.getCreditCheckFlag());
        vo.setStatus(order.getStatus());
        vo.setRemark(order.getRemark());
        vo.setCreateTime(order.getCreateTime());
        vo.setLineCount((int) lineCount);

        CustomerDTO customer = customerMap.get(order.getCustomerId());
        if (customer != null) {
            vo.setCustomerCode(customer.getCustomerCode());
            vo.setCustomerName(customer.getCustomerName());
        }
        WarehouseDTO warehouse = loadWarehouseMap().get(order.getWarehouseId());
        if (warehouse != null) {
            vo.setWarehouseName(warehouse.getWarehouseName());
        }
        return vo;
    }

    /**
     * 明细实体转 VO，并用物料映射补齐编码、名称、规格、单位。
     */
    private SalOrderLineVO toLineVO(SalOrderLine line, Map<Long, MaterialOptionDTO> materialMap) {
        SalOrderLineVO vo = new SalOrderLineVO();
        vo.setId(line.getId());
        vo.setOrderId(line.getOrderId());
        vo.setMaterialId(line.getMaterialId());
        vo.setQty(line.getQty());
        vo.setPrice(line.getPrice());
        vo.setTaxRate(line.getTaxRate());
        vo.setAmount(line.getAmount());
        vo.setShippedQty(line.getShippedQty());
        vo.setLineNo(line.getLineNo());

        MaterialOptionDTO material = materialMap.get(line.getMaterialId());
        if (material != null) {
            vo.setMaterialCode(material.getMaterialCode());
            vo.setMaterialName(material.getMaterialName());
            vo.setSpec(material.getSpec());
            vo.setUnitName(material.getUnitName());
        }
        return vo;
    }
}

package com.zhiyun.erp.trade.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhiyun.erp.api.client.PlatformClient;
import com.zhiyun.erp.api.dto.MaterialOptionDTO;
import com.zhiyun.erp.api.dto.SupplierDTO;
import com.zhiyun.erp.common.api.PageResult;
import com.zhiyun.erp.common.api.Result;
import com.zhiyun.erp.common.api.ResultCode;
import com.zhiyun.erp.common.exception.BusinessException;
import com.zhiyun.erp.trade.dto.PurOrderLineSaveDTO;
import com.zhiyun.erp.trade.dto.PurOrderQuery;
import com.zhiyun.erp.trade.dto.PurOrderSaveDTO;
import com.zhiyun.erp.trade.entity.PurOrder;
import com.zhiyun.erp.trade.entity.PurOrderLine;
import com.zhiyun.erp.trade.mapper.PurOrderLineMapper;
import com.zhiyun.erp.trade.mapper.PurOrderMapper;
import com.zhiyun.erp.trade.vo.PurOrderLineVO;
import com.zhiyun.erp.trade.vo.PurOrderVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 采购订单服务：单号生成、明细全量替换、状态机流转、主数据 Feign 补齐。
 *
 * 状态机：0 草稿 → 1 已审核 → 2 部分入库 → 3 已完成；1/2 可关闭为 4。
 * 只有草稿允许修改和删除，审核后明细锁定，避免已入库单据被篡改。
 */
@Service
@RequiredArgsConstructor
public class PurOrderService {

    /** 草稿：可编辑、可删除、可审核 */
    private static final int STATUS_DRAFT = 0;

    /** 已审核：明细锁定，等待入库 */
    private static final int STATUS_AUDITED = 1;

    /** 部分入库：至少一行已到货，尚未全部到货 */
    private static final int STATUS_PARTIAL_INBOUND = 2;

    /** 已完成：全部明细到货，终态 */
    private static final int STATUS_COMPLETED = 3;

    /** 已关闭：人工终止，终态 */
    private static final int STATUS_CLOSED = 4;

    /** 当前阶段未接入登录，创建人 / 更新人固定为 0 */
    private static final Long CURRENT_USER_ID = 0L;

    private final PurOrderMapper purOrderMapper;
    private final PurOrderLineMapper purOrderLineMapper;
    private final PlatformClient platformClient;
    private final DocNoService docNoService;

    /**
     * 分页查询采购订单。
     * 明细行数用一次 IN 查询后在内存分组统计，避免 N+1；供应商名称由 Feign 批量补齐。
     */
    public PageResult<PurOrderVO> page(PurOrderQuery query) {
        Page<PurOrder> page = new Page<>(query.getPageNo(), query.getPageSize());

        LambdaQueryWrapper<PurOrder> wrapper = new LambdaQueryWrapper<PurOrder>()
                // 单号模糊匹配，条件为空时不拼接该条件
                .like(StringUtils.hasText(query.getKeyword()), PurOrder::getOrderNo, query.getKeyword())
                .eq(query.getSupplierId() != null, PurOrder::getSupplierId, query.getSupplierId())
                .eq(query.getStatus() != null, PurOrder::getStatus, query.getStatus())
                .ge(query.getDateFrom() != null, PurOrder::getOrderDate, query.getDateFrom())
                .le(query.getDateTo() != null, PurOrder::getOrderDate, query.getDateTo())
                // 下单日期倒序，同一天按创建时间倒序，最新单据在最前
                .orderByDesc(PurOrder::getOrderDate)
                .orderByDesc(PurOrder::getCreateTime);

        purOrderMapper.selectPage(page, wrapper);

        List<PurOrder> records = page.getRecords();
        if (records.isEmpty()) {
            return PageResult.of(0, page.getCurrent(), page.getSize(), List.of());
        }

        // 当前页所有订单 ID，后续批量统计明细行数和批量补供应商
        List<Long> orderIds = records.stream().map(PurOrder::getId).toList();
        Map<Long, Long> lineCountMap = countLines(orderIds);
        Map<Long, SupplierDTO> supplierMap = loadSupplierMap();

        List<PurOrderVO> vos = records.stream()
                .map(order -> toVO(order, supplierMap, lineCountMap.getOrDefault(order.getId(), 0L)))
                .toList();

        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), vos);
    }

    /**
     * 查询订单详情：头部 + 明细，供应商与物料信息由 Feign 补齐。
     */
    public PurOrderVO getDetail(Long id) {
        PurOrder order = purOrderMapper.selectById(id);
        if (order == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "采购订单不存在");
        }

        List<PurOrderLine> lines = purOrderLineMapper.selectList(new LambdaQueryWrapper<PurOrderLine>()
                .eq(PurOrderLine::getOrderId, id)
                .orderByAsc(PurOrderLine::getLineNo));

        Map<Long, SupplierDTO> supplierMap = loadSupplierMap();
        Map<Long, MaterialOptionDTO> materialMap = loadMaterialMap();

        PurOrderVO vo = toVO(order, supplierMap, (long) lines.size());
        vo.setLines(lines.stream().map(line -> toLineVO(line, materialMap)).toList());
        return vo;
    }

    /**
     * 新增采购订单：生成单号、校验主数据、后端计算金额，头部与明细在同一事务内写入。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long save(PurOrderSaveDTO dto) {
        Map<Long, SupplierDTO> supplierMap = loadSupplierMap();
        if (!supplierMap.containsKey(dto.getSupplierId())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "供应商不存在或已停用");
        }
        validateLines(dto.getLines(), loadMaterialMap());

        PurOrder order = new PurOrder();
        // 单号由 Redis INCR 生成，不依赖数据库自增，多实例并发安全
        order.setOrderNo(docNoService.nextPurchaseOrderNo());
        order.setSupplierId(dto.getSupplierId());
        order.setOrderDate(dto.getOrderDate());
        order.setExpectDate(dto.getExpectDate());
        order.setStatus(STATUS_DRAFT);
        // 数据库该列 NOT NULL 默认空串，显式置空避免插入 null
        order.setRemark(dto.getRemark() == null ? "" : dto.getRemark());
        order.setCreateBy(CURRENT_USER_ID);
        order.setUpdateBy(CURRENT_USER_ID);
        fillTotals(order, dto.getLines());

        purOrderMapper.insert(order);
        insertLines(order.getId(), dto.getLines());

        return order.getId();
    }

    /**
     * 修改采购订单：只有草稿可改，明细全量替换，合计金额重新计算。
     * 条件里带 status=0，防止「编辑时订单刚被审核」造成的并发覆盖。
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(PurOrderSaveDTO dto) {
        if (dto.getId() == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "采购订单 ID 不能为空");
        }
        PurOrder order = purOrderMapper.selectById(dto.getId());
        if (order == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "采购订单不存在");
        }
        if (order.getStatus() != STATUS_DRAFT) {
            throw new BusinessException(ResultCode.CONFLICT, "只有草稿状态可以修改");
        }

        Map<Long, SupplierDTO> supplierMap = loadSupplierMap();
        if (!supplierMap.containsKey(dto.getSupplierId())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "供应商不存在或已停用");
        }
        validateLines(dto.getLines(), loadMaterialMap());

        // 用 UpdateWrapper 显式 set，保证 expectDate 被清空时也能写回 null
        PurOrder header = new PurOrder();
        fillTotals(header, dto.getLines());
        int rows = purOrderMapper.update(null, new LambdaUpdateWrapper<PurOrder>()
                .eq(PurOrder::getId, dto.getId())
                .eq(PurOrder::getStatus, STATUS_DRAFT)
                .set(PurOrder::getSupplierId, dto.getSupplierId())
                .set(PurOrder::getOrderDate, dto.getOrderDate())
                .set(PurOrder::getExpectDate, dto.getExpectDate())
                .set(PurOrder::getRemark, dto.getRemark() == null ? "" : dto.getRemark())
                .set(PurOrder::getTotalQty, header.getTotalQty())
                .set(PurOrder::getTotalAmount, header.getTotalAmount())
                .set(PurOrder::getUpdateBy, CURRENT_USER_ID));
        if (rows == 0) {
            throw new BusinessException(ResultCode.CONFLICT, "订单状态已变化，请刷新后重试");
        }

        // 明细全量替换：先删旧行再插新行，避免逐行 diff 的复杂度
        purOrderLineMapper.delete(new LambdaQueryWrapper<PurOrderLine>()
                .eq(PurOrderLine::getOrderId, dto.getId()));
        insertLines(dto.getId(), dto.getLines());
    }

    /**
     * 审核采购订单：0 → 1。
     * 审核时按当前明细重算合计，并用 status=0 条件更新防并发重复审核。
     */
    @Transactional(rollbackFor = Exception.class)
    public void audit(Long id) {
        PurOrder order = purOrderMapper.selectById(id);
        if (order == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "采购订单不存在");
        }
        if (order.getStatus() != STATUS_DRAFT) {
            throw new BusinessException(ResultCode.CONFLICT, "只有草稿状态可以审核");
        }

        List<PurOrderLine> lines = purOrderLineMapper.selectList(new LambdaQueryWrapper<PurOrderLine>()
                .eq(PurOrderLine::getOrderId, id));
        BigDecimal totalQty = lines.stream()
                .map(PurOrderLine::getQty)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalAmount = lines.stream()
                .map(PurOrderLine::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        int rows = purOrderMapper.update(null, new LambdaUpdateWrapper<PurOrder>()
                .eq(PurOrder::getId, id)
                .eq(PurOrder::getStatus, STATUS_DRAFT)
                .set(PurOrder::getStatus, STATUS_AUDITED)
                .set(PurOrder::getTotalQty, totalQty.setScale(4, RoundingMode.HALF_UP))
                .set(PurOrder::getTotalAmount, totalAmount.setScale(2, RoundingMode.HALF_UP))
                .set(PurOrder::getUpdateBy, CURRENT_USER_ID));
        if (rows == 0) {
            throw new BusinessException(ResultCode.CONFLICT, "订单状态已变化，请刷新后重试");
        }
    }

    /**
     * 关闭采购订单：1 / 2 → 4。
     * 草稿应走删除而非关闭，已完成是终态，均不允许关闭。
     */
    public void close(Long id) {
        PurOrder order = purOrderMapper.selectById(id);
        if (order == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "采购订单不存在");
        }

        int rows = purOrderMapper.update(null, new LambdaUpdateWrapper<PurOrder>()
                .eq(PurOrder::getId, id)
                .in(PurOrder::getStatus, STATUS_AUDITED, STATUS_PARTIAL_INBOUND)
                .set(PurOrder::getStatus, STATUS_CLOSED)
                .set(PurOrder::getUpdateBy, CURRENT_USER_ID));
        if (rows == 0) {
            throw new BusinessException(ResultCode.CONFLICT, "只有已审核或部分入库的订单可以关闭");
        }
    }

    /**
     * 删除采购订单：只有草稿可删。
     * 主表走 @TableLogic 逻辑删除留痕，明细表无 deleted 列，直接物理删除。
     */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        PurOrder order = purOrderMapper.selectById(id);
        if (order == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "采购订单不存在");
        }
        if (order.getStatus() != STATUS_DRAFT) {
            throw new BusinessException(ResultCode.CONFLICT, "只有草稿状态可以删除");
        }

        purOrderMapper.deleteById(id);
        purOrderLineMapper.delete(new LambdaQueryWrapper<PurOrderLine>()
                .eq(PurOrderLine::getOrderId, id));
    }

    /**
     * 按当前页订单 ID 批量统计明细行数，一次查询后在内存分组，避免逐单 count 造成 N+1。
     */
    private Map<Long, Long> countLines(List<Long> orderIds) {
        List<PurOrderLine> lines = purOrderLineMapper.selectList(new LambdaQueryWrapper<PurOrderLine>()
                // 只取 order_id 一列，减少网络与内存开销
                .select(PurOrderLine::getOrderId)
                .in(PurOrderLine::getOrderId, orderIds));
        return lines.stream().collect(Collectors.groupingBy(PurOrderLine::getOrderId, Collectors.counting()));
    }

    /**
     * 拉取启用供应商，转成 id → DTO 的映射，供页面展示时补名称。
     */
    private Map<Long, SupplierDTO> loadSupplierMap() {
        Result<List<SupplierDTO>> result = platformClient.listSupplierOptions();
        if (result == null || result.getData() == null) {
            return Map.of();
        }
        return result.getData().stream()
                .collect(Collectors.toMap(SupplierDTO::getId, Function.identity(), (a, b) -> a));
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
    private void validateLines(List<PurOrderLineSaveDTO> lines, Map<Long, MaterialOptionDTO> materialMap) {
        Set<Long> materialIds = new HashSet<>();
        for (PurOrderLineSaveDTO line : lines) {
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
    private void fillTotals(PurOrder order, List<PurOrderLineSaveDTO> lines) {
        BigDecimal totalQty = BigDecimal.ZERO;
        BigDecimal totalAmount = BigDecimal.ZERO;
        for (PurOrderLineSaveDTO line : lines) {
            BigDecimal amount = line.getQty().multiply(line.getPrice()).setScale(2, RoundingMode.HALF_UP);
            totalQty = totalQty.add(line.getQty());
            totalAmount = totalAmount.add(amount);
        }
        order.setTotalQty(totalQty.setScale(4, RoundingMode.HALF_UP));
        order.setTotalAmount(totalAmount.setScale(2, RoundingMode.HALF_UP));
    }

    /**
     * 批量插入明细：行号按提交顺序从 1 递增，已入库数量初始为 0。
     */
    private void insertLines(Long orderId, List<PurOrderLineSaveDTO> lines) {
        int lineNo = 1;
        for (PurOrderLineSaveDTO dto : lines) {
            PurOrderLine line = new PurOrderLine();
            line.setOrderId(orderId);
            line.setMaterialId(dto.getMaterialId());
            line.setQty(dto.getQty());
            line.setPrice(dto.getPrice());
            line.setTaxRate(dto.getTaxRate());
            line.setAmount(dto.getQty().multiply(dto.getPrice()).setScale(2, RoundingMode.HALF_UP));
            line.setReceivedQty(BigDecimal.ZERO);
            line.setLineNo(lineNo++);
            purOrderLineMapper.insert(line);
        }
    }

    /**
     * 主表实体转 VO，并用供应商映射补齐编码与名称。
     */
    private PurOrderVO toVO(PurOrder order, Map<Long, SupplierDTO> supplierMap, long lineCount) {
        PurOrderVO vo = new PurOrderVO();
        vo.setId(order.getId());
        vo.setOrderNo(order.getOrderNo());
        vo.setSupplierId(order.getSupplierId());
        vo.setOrderDate(order.getOrderDate());
        vo.setExpectDate(order.getExpectDate());
        vo.setTotalQty(order.getTotalQty());
        vo.setTotalAmount(order.getTotalAmount());
        vo.setStatus(order.getStatus());
        vo.setRemark(order.getRemark());
        vo.setCreateTime(order.getCreateTime());
        vo.setLineCount((int) lineCount);

        SupplierDTO supplier = supplierMap.get(order.getSupplierId());
        if (supplier != null) {
            vo.setSupplierCode(supplier.getSupplierCode());
            vo.setSupplierName(supplier.getSupplierName());
        }
        return vo;
    }

    /**
     * 明细实体转 VO，并用物料映射补齐编码、名称、规格、单位。
     */
    private PurOrderLineVO toLineVO(PurOrderLine line, Map<Long, MaterialOptionDTO> materialMap) {
        PurOrderLineVO vo = new PurOrderLineVO();
        vo.setId(line.getId());
        vo.setOrderId(line.getOrderId());
        vo.setMaterialId(line.getMaterialId());
        vo.setQty(line.getQty());
        vo.setPrice(line.getPrice());
        vo.setTaxRate(line.getTaxRate());
        vo.setAmount(line.getAmount());
        vo.setReceivedQty(line.getReceivedQty());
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

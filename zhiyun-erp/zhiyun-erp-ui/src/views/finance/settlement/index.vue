<template>
  <el-card shadow="never" class="page-card">
    <el-tabs v-model="activeTab">
      <!-- ============ Tab 1: 收付款单 ============ -->
      <el-tab-pane label="收付款单" name="settlement">
        <el-form :inline="true">
          <el-form-item label="单号">
            <el-input v-model="sq.keyword" placeholder="收付款单号" clearable style="width: 180px"
              @keyup.enter="loadSettle(1)" />
          </el-form-item>
          <el-form-item label="类型">
            <el-select v-model="sq.settleType" placeholder="全部" clearable style="width: 120px">
              <el-option v-for="(v, k) in SETTLE_TYPE" :key="k" :label="v.label" :value="Number(k)" />
            </el-select>
          </el-form-item>
          <el-form-item label="状态">
            <el-select v-model="sq.status" placeholder="全部" clearable style="width: 120px">
              <el-option v-for="(v, k) in SETTLEMENT_STATUS" :key="k" :label="v.label" :value="Number(k)" />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-button type="primary" @click="loadSettle(1)">查询</el-button>
            <el-button @click="resetSettle">重置</el-button>
          </el-form-item>
        </el-form>
        <div class="toolbar">
          <el-button type="primary" @click="openSettleForm()">新增收付款单</el-button>
        </div>
        <el-table :data="settleRows" v-loading="settleLoading" border stripe>
          <el-table-column prop="settleNo" label="单号" width="170" />
          <el-table-column label="类型" width="80" align="center">
            <template #default="{ row }">
              <el-tag :type="SETTLE_TYPE[row.settleType as keyof typeof SETTLE_TYPE]?.type" disable-transitions>
                {{ SETTLE_TYPE[row.settleType as keyof typeof SETTLE_TYPE]?.label }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="往来方" min-width="180" show-overflow-tooltip>
            <template #default="{ row }">{{ partnerNameOf(row.partnerId, row.settleType) }}</template>
          </el-table-column>
          <el-table-column prop="settleDate" label="日期" width="110" />
          <el-table-column label="金额(元)" width="120" align="right">
            <template #default="{ row }">{{ Number(row.amount).toFixed(2) }}</template>
          </el-table-column>
          <el-table-column prop="method" label="方式" width="90" align="center" />
          <el-table-column prop="remark" label="备注" min-width="150" show-overflow-tooltip />
          <el-table-column label="状态" width="90" align="center">
            <template #default="{ row }">
              <el-tag :type="SETTLEMENT_STATUS[row.status as keyof typeof SETTLEMENT_STATUS]?.type" disable-transitions>
                {{ SETTLEMENT_STATUS[row.status as keyof typeof SETTLEMENT_STATUS]?.label }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="260" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" size="small" @click="openSettleForm(row)">编辑</el-button>
              <el-button v-if="row.status === 0" link type="success" size="small" @click="onConfirmSettle(row)">确认</el-button>
              <el-button v-if="row.status !== 2 && row.status !== 3" link type="warning" size="small" @click="onCancelSettle(row)">作废</el-button>
              <el-button v-if="row.status === 0" link type="danger" size="small" @click="onDeleteSettle(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
        <el-pagination class="pager" background layout="total, sizes, prev, pager, next" :total="settleTotal"
          v-model:current-page="sq.pageNo" v-model:page-size="sq.pageSize" :page-sizes="[10, 20, 50]"
          @current-change="loadSettle()" @size-change="loadSettle(1)" />
      </el-tab-pane>

      <!-- ============ Tab 2: 应收单 ============ -->
      <el-tab-pane label="应收单" name="receivable">
        <el-form :inline="true">
          <el-form-item label="单号">
            <el-input v-model="rq.keyword" placeholder="应收单号" clearable style="width: 180px"
              @keyup.enter="loadAR(1)" />
          </el-form-item>
          <el-form-item label="客户">
            <el-select v-model="rq.customerId" placeholder="全部" clearable filterable style="width: 200px">
              <el-option v-for="c in customerOpts" :key="c.id" :label="`${c.customerCode} ${c.customerName}`"
                :value="c.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="状态">
            <el-select v-model="rq.status" placeholder="全部" clearable style="width: 120px">
              <el-option v-for="(v, k) in RECEIVABLE_STATUS" :key="k" :label="v.label" :value="Number(k)" />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-button type="primary" @click="loadAR(1)">查询</el-button>
            <el-button @click="resetAR">重置</el-button>
          </el-form-item>
        </el-form>
        <div class="toolbar">
          <el-button type="primary" @click="openARForm()">新增应收单</el-button>
        </div>
        <el-table :data="arRows" v-loading="arLoading" border stripe>
          <el-table-column prop="arNo" label="单号" width="170" />
          <el-table-column label="客户" min-width="180" show-overflow-tooltip>
            <template #default="{ row }">{{ customerNameOf(row.customerId) }}</template>
          </el-table-column>
          <el-table-column prop="sourceDocNo" label="来源单号" width="150">
            <template #default="{ row }">{{ row.sourceDocNo || '-' }}</template>
          </el-table-column>
          <el-table-column prop="dueDate" label="到期日" width="110" />
          <el-table-column label="应收金额" width="110" align="right">
            <template #default="{ row }">{{ Number(row.amount).toFixed(2) }}</template>
          </el-table-column>
          <el-table-column label="已收金额" width="110" align="right">
            <template #default="{ row }">{{ Number(row.receivedAmount).toFixed(2) }}</template>
          </el-table-column>
          <el-table-column label="待收余额" width="110" align="right">
            <template #default="{ row }">
              <span :style="{ color: Number(row.balanceAmount) > 0 ? '#e6a23c' : '#67c23a' }">
                {{ Number(row.balanceAmount).toFixed(2) }}
              </span>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="90" align="center">
            <template #default="{ row }">
              <el-tag :type="RECEIVABLE_STATUS[row.status as keyof typeof RECEIVABLE_STATUS]?.type" disable-transitions>
                {{ RECEIVABLE_STATUS[row.status as keyof typeof RECEIVABLE_STATUS]?.label }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="230" fixed="right">
            <template #default="{ row }">
              <el-button v-if="row.status === 0" link type="primary" size="small" @click="openARForm(row)">编辑</el-button>
              <el-button v-if="row.status !== 2 && row.status !== 3" link type="warning" size="small" @click="onVoidAR(row)">作废</el-button>
              <el-button v-if="row.status === 0" link type="danger" size="small" @click="onDeleteAR(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
        <el-pagination class="pager" background layout="total, sizes, prev, pager, next" :total="arTotal"
          v-model:current-page="rq.pageNo" v-model:page-size="rq.pageSize" :page-sizes="[10, 20, 50]"
          @current-change="loadAR()" @size-change="loadAR(1)" />
      </el-tab-pane>

      <!-- ============ Tab 3: 应付单 ============ -->
      <el-tab-pane label="应付单" name="payable">
        <el-form :inline="true">
          <el-form-item label="单号">
            <el-input v-model="pq.keyword" placeholder="应付单号" clearable style="width: 180px"
              @keyup.enter="loadAP(1)" />
          </el-form-item>
          <el-form-item label="供应商">
            <el-select v-model="pq.supplierId" placeholder="全部" clearable filterable style="width: 200px">
              <el-option v-for="s in supplierOpts" :key="s.id" :label="`${s.supplierCode} ${s.supplierName}`"
                :value="s.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="状态">
            <el-select v-model="pq.status" placeholder="全部" clearable style="width: 120px">
              <el-option v-for="(v, k) in PAYABLE_STATUS" :key="k" :label="v.label" :value="Number(k)" />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-button type="primary" @click="loadAP(1)">查询</el-button>
            <el-button @click="resetAP">重置</el-button>
          </el-form-item>
        </el-form>
        <div class="toolbar">
          <el-button type="primary" @click="openAPForm()">新增应付单</el-button>
        </div>
        <el-table :data="apRows" v-loading="apLoading" border stripe>
          <el-table-column prop="apNo" label="单号" width="170" />
          <el-table-column label="供应商" min-width="180" show-overflow-tooltip>
            <template #default="{ row }">{{ supplierNameOf(row.supplierId) }}</template>
          </el-table-column>
          <el-table-column prop="sourceDocNo" label="来源单号" width="150">
            <template #default="{ row }">{{ row.sourceDocNo || '-' }}</template>
          </el-table-column>
          <el-table-column prop="dueDate" label="到期日" width="110" />
          <el-table-column label="应付金额" width="110" align="right">
            <template #default="{ row }">{{ Number(row.amount).toFixed(2) }}</template>
          </el-table-column>
          <el-table-column label="已付金额" width="110" align="right">
            <template #default="{ row }">{{ Number(row.paidAmount).toFixed(2) }}</template>
          </el-table-column>
          <el-table-column label="待付余额" width="110" align="right">
            <template #default="{ row }">
              <span :style="{ color: Number(row.balanceAmount) > 0 ? '#e6a23c' : '#67c23a' }">
                {{ Number(row.balanceAmount).toFixed(2) }}
              </span>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="90" align="center">
            <template #default="{ row }">
              <el-tag :type="PAYABLE_STATUS[row.status as keyof typeof PAYABLE_STATUS]?.type" disable-transitions>
                {{ PAYABLE_STATUS[row.status as keyof typeof PAYABLE_STATUS]?.label }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="230" fixed="right">
            <template #default="{ row }">
              <el-button v-if="row.status === 0" link type="primary" size="small" @click="openAPForm(row)">编辑</el-button>
              <el-button v-if="row.status !== 2 && row.status !== 3" link type="warning" size="small" @click="onVoidAP(row)">作废</el-button>
              <el-button v-if="row.status === 0" link type="danger" size="small" @click="onDeleteAP(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
        <el-pagination class="pager" background layout="total, sizes, prev, pager, next" :total="apTotal"
          v-model:current-page="pq.pageNo" v-model:page-size="pq.pageSize" :page-sizes="[10, 20, 50]"
          @current-change="loadAP()" @size-change="loadAP(1)" />
      </el-tab-pane>

      <!-- ============ Tab 4: 发票 ============ -->
      <el-tab-pane label="发票" name="invoice">
        <el-form :inline="true">
          <el-form-item label="单号">
            <el-input v-model="iq.keyword" placeholder="发票号" clearable style="width: 180px"
              @keyup.enter="loadINV(1)" />
          </el-form-item>
          <el-form-item label="类型">
            <el-select v-model="iq.invoiceType" placeholder="全部" clearable style="width: 130px">
              <el-option v-for="(v, k) in INVOICE_TYPE" :key="k" :label="v.label" :value="Number(k)" />
            </el-select>
          </el-form-item>
          <el-form-item label="状态">
            <el-select v-model="iq.status" placeholder="全部" clearable style="width: 130px">
              <el-option v-for="(v, k) in INVOICE_STATUS" :key="k" :label="v.label" :value="Number(k)" />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-button type="primary" @click="loadINV(1)">查询</el-button>
            <el-button @click="resetINV">重置</el-button>
          </el-form-item>
        </el-form>
        <div class="toolbar">
          <el-button type="primary" @click="openINVForm()">新增发票</el-button>
        </div>
        <el-table :data="invRows" v-loading="invLoading" border stripe>
          <el-table-column prop="invoiceNo" label="发票号" width="170" />
          <el-table-column label="类型" width="90" align="center">
            <template #default="{ row }">
              <el-tag :type="INVOICE_TYPE[row.invoiceType as keyof typeof INVOICE_TYPE]?.type" disable-transitions>
                {{ INVOICE_TYPE[row.invoiceType as keyof typeof INVOICE_TYPE]?.label }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="往来方" min-width="180" show-overflow-tooltip>
            <template #default="{ row }">{{ partnerNameOfInvoice(row.partnerId, row.invoiceType) }}</template>
          </el-table-column>
          <el-table-column prop="invoiceDate" label="开票日" width="110" />
          <el-table-column label="金额(不含税)" width="120" align="right">
            <template #default="{ row }">{{ Number(row.amount).toFixed(2) }}</template>
          </el-table-column>
          <el-table-column label="税额" width="100" align="right">
            <template #default="{ row }">{{ Number(row.taxAmount).toFixed(2) }}</template>
          </el-table-column>
          <el-table-column label="价税合计" width="120" align="right">
            <template #default="{ row }">{{ Number(row.totalAmount).toFixed(2) }}</template>
          </el-table-column>
          <el-table-column label="状态" width="100" align="center">
            <template #default="{ row }">
              <el-tag :type="INVOICE_STATUS[row.status as keyof typeof INVOICE_STATUS]?.type" disable-transitions>
                {{ INVOICE_STATUS[row.status as keyof typeof INVOICE_STATUS]?.label }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="220" fixed="right">
            <template #default="{ row }">
              <el-button v-if="row.status === 0 || row.status === 1" link type="primary" size="small" @click="openINVForm(row)">编辑</el-button>
              <el-button v-if="row.status === 0 || row.status === 1" link type="success" size="small" @click="onAuditINV(row)">审核</el-button>
              <el-button v-if="row.status !== 3 && row.status !== 4" link type="warning" size="small" @click="onVoidINV(row)">作废</el-button>
              <el-button v-if="row.status === 0" link type="danger" size="small" @click="onDeleteINV(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
        <el-pagination class="pager" background layout="total, sizes, prev, pager, next" :total="invTotal"
          v-model:current-page="iq.pageNo" v-model:page-size="iq.pageSize" :page-sizes="[10, 20, 50]"
          @current-change="loadINV()" @size-change="loadINV(1)" />
      </el-tab-pane>

      <!-- ============ Tab 5: 核销 ============ -->
      <el-tab-pane label="核销" name="writeoff">
        <el-form :inline="true">
          <el-form-item label="单号">
            <el-input v-model="wq.keyword" placeholder="核销单号" clearable style="width: 180px"
              @keyup.enter="loadWO(1)" />
          </el-form-item>
          <el-form-item label="对象">
            <el-select v-model="wq.targetType" placeholder="全部" clearable style="width: 120px">
              <el-option v-for="(v, k) in WRITEOFF_TARGET_TYPE" :key="k" :label="v.label" :value="Number(k)" />
            </el-select>
          </el-form-item>
          <el-form-item label="状态">
            <el-select v-model="wq.status" placeholder="全部" clearable style="width: 120px">
              <el-option v-for="(v, k) in WRITEOFF_STATUS" :key="k" :label="v.label" :value="Number(k)" />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-button type="primary" @click="loadWO(1)">查询</el-button>
            <el-button @click="resetWO">重置</el-button>
          </el-form-item>
        </el-form>
        <div class="toolbar">
          <el-button type="primary" @click="openWOForm()">执行核销</el-button>
        </div>
        <el-table :data="woRows" v-loading="woLoading" border stripe>
          <el-table-column prop="writeOffNo" label="核销单号" width="170" />
          <el-table-column prop="settleNo" label="结算单号" width="170" />
          <el-table-column label="往来方" min-width="180" show-overflow-tooltip>
            <template #default="{ row }">{{ partnerNameOf(row.partnerId, row.targetType) }}</template>
          </el-table-column>
          <el-table-column label="对象" width="80" align="center">
            <template #default="{ row }">
              <el-tag :type="WRITEOFF_TARGET_TYPE[row.targetType as keyof typeof WRITEOFF_TARGET_TYPE]?.type" disable-transitions>
                {{ WRITEOFF_TARGET_TYPE[row.targetType as keyof typeof WRITEOFF_TARGET_TYPE]?.label }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="writeOffDate" label="日期" width="110" />
          <el-table-column label="核销金额" width="120" align="right">
            <template #default="{ row }">{{ Number(row.amount).toFixed(2) }}</template>
          </el-table-column>
          <el-table-column label="状态" width="100" align="center">
            <template #default="{ row }">
              <el-tag :type="WRITEOFF_STATUS[row.status as keyof typeof WRITEOFF_STATUS]?.type" disable-transitions>
                {{ WRITEOFF_STATUS[row.status as keyof typeof WRITEOFF_STATUS]?.label }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="120" fixed="right">
            <template #default="{ row }">
              <el-button v-if="row.status === 1" link type="danger" size="small" @click="onReverseWO(row)">反核销</el-button>
            </template>
          </el-table-column>
        </el-table>
        <el-pagination class="pager" background layout="total, sizes, prev, pager, next" :total="woTotal"
          v-model:current-page="wq.pageNo" v-model:page-size="wq.pageSize" :page-sizes="[10, 20, 50]"
          @current-change="loadWO()" @size-change="loadWO(1)" />
      </el-tab-pane>
    </el-tabs>

    <!-- ============ 收付款单弹窗 ============ -->
    <el-dialog v-model="settleFormVisible" :title="settleForm.id ? '编辑收付款单' : '新增收付款单'" width="560px" destroy-on-close>
      <el-form :model="settleForm" label-width="100px">
        <el-form-item label="结算类型" required>
          <el-radio-group v-model="settleForm.settleType">
            <el-radio :value="1">收款</el-radio>
            <el-radio :value="2">付款</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="往来方" required>
          <el-select v-model="settleForm.partnerId" filterable placeholder="请选择往来方" style="width: 100%">
            <el-option-group label="客户">
              <el-option v-for="c in customerOpts" :key="'c-' + c.id" :label="`${c.customerCode} ${c.customerName}`"
                :value="c.id" />
            </el-option-group>
            <el-option-group label="供应商">
              <el-option v-for="s in supplierOpts" :key="'s-' + s.id" :label="`${s.supplierCode} ${s.supplierName}`"
                :value="s.id" />
            </el-option-group>
          </el-select>
        </el-form-item>
        <el-form-item label="结算日期" required>
          <el-date-picker v-model="settleForm.settleDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
        <el-form-item label="结算金额" required>
          <el-input-number v-model="settleForm.amount" :precision="2" :min="0.01" style="width: 100%" />
        </el-form-item>
        <el-form-item label="结算方式">
          <el-select v-model="settleForm.method" style="width: 100%">
            <el-option label="银行转账" value="BANK" />
            <el-option label="现金" value="CASH" />
            <el-option label="其他" value="OTHER" />
          </el-select>
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="settleForm.remark" type="textarea" :rows="2" maxlength="255" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="settleFormVisible = false">取消</el-button>
        <el-button type="primary" :loading="settleSaving" @click="onSaveSettle">保存</el-button>
      </template>
    </el-dialog>

    <!-- ============ 应收单弹窗 ============ -->
    <el-dialog v-model="arFormVisible" :title="arForm.id ? '编辑应收单' : '新增应收单'" width="520px" destroy-on-close>
      <el-form :model="arForm" label-width="100px">
        <el-form-item label="客户" required>
          <el-select v-model="arForm.customerId" filterable placeholder="请选择客户" style="width: 100%">
            <el-option v-for="c in customerOpts" :key="c.id" :label="`${c.customerCode} ${c.customerName}`"
              :value="c.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="应收金额" required>
          <el-input-number v-model="arForm.amount" :precision="2" :min="0.01" style="width: 100%" />
        </el-form-item>
        <el-form-item label="到期日">
          <el-date-picker v-model="arForm.dueDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
        <el-form-item label="来源单号">
          <el-input v-model="arForm.sourceDocNo" placeholder="销售单号 / 其他" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="arFormVisible = false">取消</el-button>
        <el-button type="primary" :loading="arSaving" @click="onSaveAR">保存</el-button>
      </template>
    </el-dialog>

    <!-- ============ 应付单弹窗 ============ -->
    <el-dialog v-model="apFormVisible" :title="apForm.id ? '编辑应付单' : '新增应付单'" width="520px" destroy-on-close>
      <el-form :model="apForm" label-width="100px">
        <el-form-item label="供应商" required>
          <el-select v-model="apForm.supplierId" filterable placeholder="请选择供应商" style="width: 100%">
            <el-option v-for="s in supplierOpts" :key="s.id" :label="`${s.supplierCode} ${s.supplierName}`"
              :value="s.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="应付金额" required>
          <el-input-number v-model="apForm.amount" :precision="2" :min="0.01" style="width: 100%" />
        </el-form-item>
        <el-form-item label="到期日">
          <el-date-picker v-model="apForm.dueDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
        <el-form-item label="来源单号">
          <el-input v-model="apForm.sourceDocNo" placeholder="采购单号 / 其他" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="apFormVisible = false">取消</el-button>
        <el-button type="primary" :loading="apSaving" @click="onSaveAP">保存</el-button>
      </template>
    </el-dialog>

    <!-- ============ 发票弹窗 ============ -->
    <el-dialog v-model="invFormVisible" :title="invForm.id ? '编辑发票' : '新增发票'" width="560px" destroy-on-close>
      <el-form :model="invForm" label-width="100px">
        <el-form-item label="发票类型" required>
          <el-radio-group v-model="invForm.invoiceType">
            <el-radio :value="2">销售发票</el-radio>
            <el-radio :value="1">采购发票</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="往来方" required>
          <el-select v-model="invForm.partnerId" filterable placeholder="请选择往来方" style="width: 100%" :key="`inv-partner-${invForm.invoiceType}`">
            <el-option-group v-if="invForm.invoiceType === 2" label="客户">
              <el-option v-for="c in customerOpts" :key="'ic-' + c.id" :label="`${c.customerCode} ${c.customerName}`"
                :value="c.id" />
            </el-option-group>
            <el-option-group v-else label="供应商">
              <el-option v-for="s in supplierOpts" :key="'is-' + s.id" :label="`${s.supplierCode} ${s.supplierName}`"
                :value="s.id" />
            </el-option-group>
          </el-select>
        </el-form-item>
        <el-form-item label="开票日期" required>
          <el-date-picker v-model="invForm.invoiceDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
        <el-form-item label="不含税金额" required>
          <el-input-number v-model="invForm.amount" :precision="2" :min="0.01" style="width: 100%" />
        </el-form-item>
        <el-form-item label="税额">
          <el-input-number v-model="invForm.taxAmount" :precision="2" :min="0" style="width: 100%" />
        </el-form-item>
        <el-form-item label="价税合计">
          <el-input-number v-model="invForm.totalAmount" :precision="2" :min="0" style="width: 100%" />
          <span class="text-muted" style="margin-left: 8px">不传则按金额+税额自动计算</span>
        </el-form-item>
        <el-form-item label="来源单号">
          <el-input v-model="invForm.sourceDocNo" placeholder="销售单号 / 采购单号 / 其他" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="invForm.remark" type="textarea" :rows="2" maxlength="255" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="invFormVisible = false">取消</el-button>
        <el-button type="primary" :loading="invSaving" @click="onSaveINV">保存</el-button>
      </template>
    </el-dialog>

    <!-- ============ 核销弹窗 ============ -->
    <el-dialog v-model="woFormVisible" title="执行核销" width="720px" destroy-on-close>
      <el-form :model="woForm" label-width="100px">
        <el-form-item label="结算单" required>
          <el-select v-model="woForm.settleId" filterable placeholder="请选择已确认的收付款单" style="width: 100%"
            @change="onSettleChange">
            <el-option v-for="s in confirmedSettlements" :key="s.id"
              :label="`${s.settleNo} (${SETTLE_TYPE[s.settleType as keyof typeof SETTLE_TYPE]?.label}) ${Number(s.amount).toFixed(2)}元`"
              :value="s.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="核销对象">
          <el-tag v-if="woForm.targetType" :type="WRITEOFF_TARGET_TYPE[woForm.targetType as keyof typeof WRITEOFF_TARGET_TYPE]?.type">
            {{ WRITEOFF_TARGET_TYPE[woForm.targetType as keyof typeof WRITEOFF_TARGET_TYPE]?.label }}
          </el-tag>
          <span v-else class="text-muted">选择结算单后自动确定</span>
        </el-form-item>
        <el-form-item label="核销日期" required>
          <el-date-picker v-model="woForm.writeOffDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
      </el-form>

      <!-- 核销明细 -->
      <div class="wo-lines-header">
        <span><b>核销明细</b>（从未收清/未付清列表选择，合计金额不能超过结算单金额）</span>
        <el-button link type="primary" size="small" :disabled="!woForm.targetType" @click="addWOLine">+ 添加明细</el-button>
      </div>
      <el-table :data="woForm.lines" border size="small" empty-text="请添加核销明细">
        <el-table-column label="单据" min-width="200">
          <template #default="{ row }">
            <el-select v-model="row.targetId" filterable placeholder="选择单据" style="width: 100%"
              @change="onWOLineTargetChange(row)">
              <el-option v-for="o in woTargetOptions" :key="o.id"
                :label="`${o.no} 余额:${Number(o.balance).toFixed(2)}`"
                :value="o.id" :disabled="woForm.lines.some(l => l !== row && l.targetId === o.id)" />
            </el-select>
          </template>
        </el-table-column>
        <el-table-column label="可核销余额" width="120" align="right">
          <template #default="{ row }">
            {{ getWOTargetBalance(row.targetId).toFixed(2) }}
          </template>
        </el-table-column>
        <el-table-column label="核销金额" width="160">
          <template #default="{ row }">
            <el-input-number v-model="row.amount" :precision="2" :min="0.01"
              :max="getWOTargetBalance(row.targetId)" style="width: 100%" />
          </template>
        </el-table-column>
        <el-table-column label="操作" width="60" align="center">
          <template #default="{ $index }">
            <el-button link type="danger" size="small" @click="woForm.lines.splice($index, 1)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="wo-total">
        明细合计: <b>{{ woForm.amount.toFixed(2) }}</b> 元
        <span v-if="currentSettle" class="text-muted">（结算单金额 {{ Number(currentSettle.amount).toFixed(2) }}）</span>
      </div>
      <template #footer>
        <el-button @click="woFormVisible = false">取消</el-button>
        <el-button type="primary" :loading="woSaving" @click="onSaveWO">执行核销</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<script setup lang="ts">
import { ref, reactive, computed, onMounted, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  // 收付款单
  SETTLEMENT_STATUS, SETTLE_TYPE, FinSettlementVO, FinSettlementSavePayload,
  pageSettlement, createSettlement, updateSettlement, confirmSettlement, cancelSettlement, deleteSettlement,
  // 应收单
  RECEIVABLE_STATUS, FinReceivableVO, FinReceivableSavePayload,
  pageReceivable, createReceivable, updateReceivable, voidReceivable, deleteReceivable,
  listUnreceived,
  // 应付单
  PAYABLE_STATUS, FinPayableVO, FinPayableSavePayload,
  pagePayable, createPayable, updatePayable, voidPayable, deletePayable,
  listUnpaid,
  // 发票
  INVOICE_STATUS, INVOICE_TYPE, FinInvoiceVO, FinInvoiceSavePayload,
  pageInvoice, createInvoice, updateInvoice, auditInvoice, voidInvoice, deleteInvoice,
  // 核销
  WRITEOFF_STATUS, WRITEOFF_TARGET_TYPE, FinWriteOffVO, FinWriteOffSavePayload, FinWriteOffLineSavePayload,
  pageWriteOff, createWriteOff, reverseWriteOff
} from '@/api/trade'
import { listCustomerOptions, listSupplierOptions, CustomerOptionVO, SupplierOptionVO } from '@/api/platform'

// ============ Tab 状态 ============
const activeTab = ref('settlement')

// ============ 下拉选项 ============
const customerOpts = ref<CustomerOptionVO[]>([])
const supplierOpts = ref<SupplierOptionVO[]>([])
const confirmedSettlements = ref<FinSettlementVO[]>([])  // 已确认的收付款单
const unreceivedOpts = ref<FinReceivableVO[]>([])  // 未收清应收
const unpaidOpts = ref<FinPayableVO[]>([])  // 未付清应付

/** 客户/供应商 ID → 名称 Map，用于列表回填 */
const customerMap = computed(() => {
  const m = new Map<string, string>()
  customerOpts.value.forEach(c => m.set(c.id, `${c.customerCode} ${c.customerName}`))
  return m
})
const supplierMap = computed(() => {
  const m = new Map<string, string>()
  supplierOpts.value.forEach(s => m.set(s.id, `${s.supplierCode} ${s.supplierName}`))
  return m
})
const customerNameOf = (id: string) => customerMap.value.get(id) ?? id
const supplierNameOf = (id: string) => supplierMap.value.get(id) ?? id
/** 收付款单/核销单 partnerId 混用客户供应商，type=1 收款→客户，type=2 付款→供应商 */
const partnerNameOf = (id: string, type: number) => {
  if (!id) return '-'
  return type === 1 ? customerNameOf(id) : supplierNameOf(id)
}
/** 发票 partnerId：invoiceType=1 采购→供应商，invoiceType=2 销售→客户（跟结算单逻辑反过来） */
const partnerNameOfInvoice = (id: string, invoiceType: number) => {
  if (!id) return '-'
  return invoiceType === 1 ? supplierNameOf(id) : customerNameOf(id)
}

const woTargetOptions = computed(() => {
  if (woForm.targetType === 1) {
    return unreceivedOpts.value.map(o => ({
      id: o.id, no: o.arNo, balance: Number(o.balanceAmount)
    }))
  } else if (woForm.targetType === 2) {
    return unpaidOpts.value.map(o => ({
      id: o.id, no: o.apNo, balance: Number(o.balanceAmount)
    }))
  }
  return []
})

function getWOTargetBalance(targetId: string): number {
  const opt = woTargetOptions.value.find(o => o.id === targetId)
  return opt ? opt.balance : 0
}

// ============ 收付款单 ============
const sq = reactive({ keyword: '' as string | undefined, settleType: null as number | null, status: null as number | null, pageNo: 1, pageSize: 10 })
const settleRows = ref<FinSettlementVO[]>([])
const settleTotal = ref(0)
const settleLoading = ref(false)

const settleFormVisible = ref(false)
const settleSaving = ref(false)
const settleForm = reactive<FinSettlementSavePayload>({ settleType: 1, partnerId: '', settleDate: '', amount: 0, method: 'BANK', remark: '' })

function loadSettle(page?: number) {
  if (page) sq.pageNo = page
  settleLoading.value = true
  pageSettlement({ ...sq, settleType: sq.settleType ?? undefined, status: sq.status ?? undefined })
    .then(r => { settleRows.value = r.records; settleTotal.value = r.total })
    .finally(() => settleLoading.value = false)
  // 同时刷新已确认列表（给核销弹窗用）
  pageSettlement({ pageNo: 1, pageSize: 500, status: 1 }).then(r => {
    confirmedSettlements.value = r.records
  })
}
function resetSettle() { sq.keyword = ''; sq.settleType = null; sq.status = null; loadSettle(1) }
function openSettleForm(row?: FinSettlementVO) {
  if (row) {
    Object.assign(settleForm, { id: row.id, settleType: row.settleType, partnerId: row.partnerId, settleDate: row.settleDate, amount: Number(row.amount), method: row.method, remark: row.remark })
  } else {
    Object.assign(settleForm, { id: undefined, settleType: 1, partnerId: '', settleDate: new Date().toISOString().slice(0, 10), amount: 0, method: 'BANK', remark: '' })
  }
  settleFormVisible.value = true
}
function onSaveSettle() {
  if (!settleForm.partnerId) return ElMessage.warning('请选择往来方')
  if (!settleForm.settleDate) return ElMessage.warning('请选择结算日期')
  if (!settleForm.amount || settleForm.amount <= 0) return ElMessage.warning('请输入有效金额')
  settleSaving.value = true
  const save = settleForm.id ? updateSettlement(settleForm) : createSettlement(settleForm)
  save.then(() => { ElMessage.success('保存成功'); settleFormVisible.value = false; loadSettle() })
    .finally(() => settleSaving.value = false)
}
function onConfirmSettle(row: FinSettlementVO) {
  ElMessageBox.confirm(`确认收付款单 ${row.settleNo} ？确认后才能用于核销。`, '确认', { type: 'warning' })
    .then(() => confirmSettlement(row.id).then(() => { ElMessage.success('已确认'); loadSettle() }))
}
function onCancelSettle(row: FinSettlementVO) {
  ElMessageBox.confirm(`作废收付款单 ${row.settleNo}？`, '确认', { type: 'warning' })
    .then(() => cancelSettlement(row.id).then(() => { ElMessage.success('已作废'); loadSettle() }))
}
function onDeleteSettle(row: FinSettlementVO) {
  ElMessageBox.confirm(`删除收付款单 ${row.settleNo}？`, '确认', { type: 'warning' })
    .then(() => deleteSettlement(row.id).then(() => { ElMessage.success('已删除'); loadSettle() }))
}

// ============ 应收单 ============
const rq = reactive({ keyword: '' as string | undefined, customerId: '' as string | undefined, status: null as number | null, pageNo: 1, pageSize: 10 })
const arRows = ref<FinReceivableVO[]>([])
const arTotal = ref(0)
const arLoading = ref(false)

const arFormVisible = ref(false)
const arSaving = ref(false)
const arForm = reactive<FinReceivableSavePayload>({ customerId: '', amount: 0 })

function loadAR(page?: number) {
  if (page) rq.pageNo = page
  arLoading.value = true
  pageReceivable({ ...rq, customerId: rq.customerId || undefined, status: rq.status ?? undefined })
    .then(r => { arRows.value = r.records; arTotal.value = r.total })
    .finally(() => arLoading.value = false)
  // 刷新未收清列表
  listUnreceived().then(r => { unreceivedOpts.value = r })
}
function resetAR() { rq.keyword = ''; rq.customerId = ''; rq.status = null; loadAR(1) }
function openARForm(row?: FinReceivableVO) {
  if (row) {
    Object.assign(arForm, { id: row.id, customerId: row.customerId, amount: Number(row.amount), dueDate: row.dueDate, sourceDocNo: row.sourceDocNo || undefined })
  } else {
    Object.assign(arForm, { id: undefined, customerId: '', amount: 0, dueDate: undefined, sourceDocNo: undefined })
  }
  arFormVisible.value = true
}
function onSaveAR() {
  if (!arForm.customerId) return ElMessage.warning('请选择客户')
  if (!arForm.amount || arForm.amount <= 0) return ElMessage.warning('请输入有效金额')
  arSaving.value = true
  const save = arForm.id ? updateReceivable(arForm) : createReceivable(arForm)
  save.then(() => { ElMessage.success('保存成功'); arFormVisible.value = false; loadAR() })
    .finally(() => arSaving.value = false)
}
function onVoidAR(row: FinReceivableVO) {
  ElMessageBox.confirm(`作废应收单 ${row.arNo}？`, '确认', { type: 'warning' })
    .then(() => voidReceivable(row.id).then(() => { ElMessage.success('已作废'); loadAR() }))
}
function onDeleteAR(row: FinReceivableVO) {
  ElMessageBox.confirm(`删除应收单 ${row.arNo}？`, '确认', { type: 'warning' })
    .then(() => deleteReceivable(row.id).then(() => { ElMessage.success('已删除'); loadAR() }))
}

// ============ 应付单 ============
const pq = reactive({ keyword: '' as string | undefined, supplierId: '' as string | undefined, status: null as number | null, pageNo: 1, pageSize: 10 })
const apRows = ref<FinPayableVO[]>([])
const apTotal = ref(0)
const apLoading = ref(false)

const apFormVisible = ref(false)
const apSaving = ref(false)
const apForm = reactive<FinPayableSavePayload>({ supplierId: '', amount: 0 })

function loadAP(page?: number) {
  if (page) pq.pageNo = page
  apLoading.value = true
  pagePayable({ ...pq, supplierId: pq.supplierId || undefined, status: pq.status ?? undefined })
    .then(r => { apRows.value = r.records; apTotal.value = r.total })
    .finally(() => apLoading.value = false)
  listUnpaid().then(r => { unpaidOpts.value = r })
}
function resetAP() { pq.keyword = ''; pq.supplierId = ''; pq.status = null; loadAP(1) }
function openAPForm(row?: FinPayableVO) {
  if (row) {
    Object.assign(apForm, { id: row.id, supplierId: row.supplierId, amount: Number(row.amount), dueDate: row.dueDate, sourceDocNo: row.sourceDocNo || undefined })
  } else {
    Object.assign(apForm, { id: undefined, supplierId: '', amount: 0, dueDate: undefined, sourceDocNo: undefined })
  }
  apFormVisible.value = true
}
function onSaveAP() {
  if (!apForm.supplierId) return ElMessage.warning('请选择供应商')
  if (!apForm.amount || apForm.amount <= 0) return ElMessage.warning('请输入有效金额')
  apSaving.value = true
  const save = apForm.id ? updatePayable(apForm) : createPayable(apForm)
  save.then(() => { ElMessage.success('保存成功'); apFormVisible.value = false; loadAP() })
    .finally(() => apSaving.value = false)
}
function onVoidAP(row: FinPayableVO) {
  ElMessageBox.confirm(`作废应付单 ${row.apNo}？`, '确认', { type: 'warning' })
    .then(() => voidPayable(row.id).then(() => { ElMessage.success('已作废'); loadAP() }))
}
function onDeleteAP(row: FinPayableVO) {
  ElMessageBox.confirm(`删除应付单 ${row.apNo}？`, '确认', { type: 'warning' })
    .then(() => deletePayable(row.id).then(() => { ElMessage.success('已删除'); loadAP() }))
}

// ============ 发票 ============
const iq = reactive({ keyword: '' as string | undefined, invoiceType: null as number | null, status: null as number | null, pageNo: 1, pageSize: 10 })
const invRows = ref<FinInvoiceVO[]>([])
const invTotal = ref(0)
const invLoading = ref(false)

const invFormVisible = ref(false)
const invSaving = ref(false)
const invForm = reactive<FinInvoiceSavePayload>({ invoiceType: 2, partnerId: '', invoiceDate: '', amount: 0 })

function loadINV(page?: number) {
  if (page) iq.pageNo = page
  invLoading.value = true
  pageInvoice({ ...iq, invoiceType: iq.invoiceType ?? undefined, status: iq.status ?? undefined })
    .then(r => { invRows.value = r.records; invTotal.value = r.total })
    .finally(() => invLoading.value = false)
}
function resetINV() { iq.keyword = ''; iq.invoiceType = null; iq.status = null; loadINV(1) }
function openINVForm(row?: FinInvoiceVO) {
  if (row) {
    Object.assign(invForm, {
      id: row.id, invoiceType: row.invoiceType, partnerId: row.partnerId,
      invoiceDate: row.invoiceDate, amount: Number(row.amount),
      taxAmount: Number(row.taxAmount) || 0, totalAmount: Number(row.totalAmount) || 0,
      sourceDocNo: row.sourceDocNo || undefined, remark: row.remark || undefined
    })
  } else {
    Object.assign(invForm, {
      id: undefined, invoiceType: 2, partnerId: '',
      invoiceDate: new Date().toISOString().slice(0, 10),
      amount: 0, taxAmount: 0, totalAmount: 0,
      sourceDocNo: undefined, remark: undefined
    })
  }
  invFormVisible.value = true
}
function onSaveINV() {
  if (!invForm.partnerId) return ElMessage.warning('请选择往来方')
  if (!invForm.invoiceDate) return ElMessage.warning('请选择开票日期')
  if (!invForm.amount || invForm.amount <= 0) return ElMessage.warning('请输入有效金额')
  invSaving.value = true
  const save = invForm.id ? updateInvoice(invForm) : createInvoice(invForm)
  save.then(() => { ElMessage.success('保存成功'); invFormVisible.value = false; loadINV() })
    .finally(() => invSaving.value = false)
}
function onAuditINV(row: FinInvoiceVO) {
  ElMessageBox.confirm(`审核发票 ${row.invoiceNo}？审核后可作废不可修改。`, '确认', { type: 'warning' })
    .then(() => auditInvoice(row.id).then(() => { ElMessage.success('已审核'); loadINV() }))
}
function onVoidINV(row: FinInvoiceVO) {
  ElMessageBox.confirm(`作废发票 ${row.invoiceNo}？`, '确认', { type: 'warning' })
    .then(() => voidInvoice(row.id).then(() => { ElMessage.success('已作废'); loadINV() }))
}
function onDeleteINV(row: FinInvoiceVO) {
  ElMessageBox.confirm(`删除发票 ${row.invoiceNo}？`, '确认', { type: 'warning' })
    .then(() => deleteInvoice(row.id).then(() => { ElMessage.success('已删除'); loadINV() }))
}

// ============ 核销 ============
const wq = reactive({ keyword: '' as string | undefined, targetType: null as number | null, status: null as number | null, pageNo: 1, pageSize: 10 })
const woRows = ref<FinWriteOffVO[]>([])
const woTotal = ref(0)
const woLoading = ref(false)

const woFormVisible = ref(false)
const woSaving = ref(false)
const woForm = reactive<FinWriteOffSavePayload>({
  settleId: '', targetType: 0, partnerId: '', writeOffDate: '', amount: 0, lines: []
})

const currentSettle = computed(() => confirmedSettlements.value.find(s => s.id === woForm.settleId))

const totalWOLineAmount = computed(() => woForm.lines.reduce((sum, l) => sum + (Number(l.amount) || 0), 0))
watch(totalWOLineAmount, (v) => { woForm.amount = Number(v.toFixed(2)) })

function loadWO(page?: number) {
  if (page) wq.pageNo = page
  woLoading.value = true
  pageWriteOff({ ...wq, targetType: wq.targetType ?? undefined, status: wq.status ?? undefined })
    .then(r => { woRows.value = r.records; woTotal.value = r.total })
    .finally(() => woLoading.value = false)
}
function resetWO() { wq.keyword = ''; wq.targetType = null; wq.status = null; loadWO(1) }

function openWOForm() {
  Object.assign(woForm, {
    settleId: '', targetType: 0, partnerId: '',
    writeOffDate: new Date().toISOString().slice(0, 10),
    amount: 0, lines: []
  })
  woFormVisible.value = true
  loadSettle()  // 刷新已确认列表
  listUnreceived().then(r => { unreceivedOpts.value = r })
  listUnpaid().then(r => { unpaidOpts.value = r })
}

function onSettleChange() {
  const s = currentSettle.value
  if (!s) return
  woForm.targetType = s.settleType  // 收款=1→应收；付款=2→应付
  woForm.partnerId = s.partnerId
  woForm.lines = []
}

function addWOLine() {
  if (!woForm.targetType) return ElMessage.warning('请先选择结算单')
  if (!woForm.settleId) return ElMessage.warning('请先选择结算单')
  woForm.lines.push({ targetId: '', amount: 0 })
}

function onWOLineTargetChange(line: FinWriteOffLineSavePayload) {
  const bal = getWOTargetBalance(line.targetId)
  line.amount = Number(bal.toFixed(2))
}

function onSaveWO() {
  if (!woForm.settleId) return ElMessage.warning('请选择结算单')
  if (!woForm.writeOffDate) return ElMessage.warning('请选择核销日期')
  if (woForm.lines.length === 0) return ElMessage.warning('请添加核销明细')
  if (woForm.amount <= 0) return ElMessage.warning('核销金额必须大于 0')
  if (woForm.lines.some(l => !l.targetId)) return ElMessage.warning('请为每条明细选择单据')
  // 校验不超过结算单金额
  const s = currentSettle.value
  if (s && woForm.amount > Number(s.amount)) {
    return ElMessage.warning(`核销金额 ${woForm.amount} 超过结算单金额 ${Number(s.amount).toFixed(2)}`)
  }
  woSaving.value = true
  createWriteOff(woForm).then(() => {
    ElMessage.success('核销成功')
    woFormVisible.value = false
    loadWO()
    loadSettle()
    loadAR()
    loadAP()
  }).finally(() => woSaving.value = false)
}

function onReverseWO(row: FinWriteOffVO) {
  ElMessageBox.confirm(`反核销 ${row.writeOffNo}？应收/应付余额将回退。`, '确认', { type: 'warning' })
    .then(() => reverseWriteOff(row.id).then(() => {
      ElMessage.success('已反核销')
      loadWO(); loadSettle(); loadAR(); loadAP()
    }))
}

// ============ 初始化 ============
onMounted(async () => {
  try {
    const [c, s] = await Promise.all([listCustomerOptions(), listSupplierOptions()])
    customerOpts.value = c
    supplierOpts.value = s
  } catch (e) {
    console.warn('加载客户供应商选项失败', e)
  }
  loadSettle(1)
})
</script>

<style scoped>
.page-card { min-height: 0; }
.toolbar { margin: 10px 0; }
.pager { margin-top: 12px; justify-content: flex-end; }
.wo-lines-header { display: flex; justify-content: space-between; align-items: center; margin-bottom: 8px; }
.wo-total { margin-top: 10px; text-align: right; }
.text-muted { color: #909399; font-size: 12px; }
</style>

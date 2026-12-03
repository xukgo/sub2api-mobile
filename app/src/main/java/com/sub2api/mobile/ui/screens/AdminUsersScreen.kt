package com.sub2api.mobile.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sub2api.mobile.AdminUserDetailState
import com.sub2api.mobile.AdminUsersViewState
import com.sub2api.mobile.MainViewModel
import com.sub2api.mobile.data.AdminBalanceOperation
import com.sub2api.mobile.data.AdminBalanceRecord
import com.sub2api.mobile.data.AdminUser
import com.sub2api.mobile.data.adminBalanceAmount
import com.sub2api.mobile.data.resultingBalance
import com.sub2api.mobile.data.resultingBalanceError
import com.sub2api.mobile.ui.components.AppCardShape
import com.sub2api.mobile.ui.components.EmptyState
import com.sub2api.mobile.ui.components.FullScreenLoading
import com.sub2api.mobile.ui.components.LabeledRow
import com.sub2api.mobile.ui.components.SectionHeader
import com.sub2api.mobile.ui.components.appCardBorder
import com.sub2api.mobile.ui.components.formatDate
import com.sub2api.mobile.ui.icons.Icon
import com.sub2api.mobile.ui.icons.Icons
import java.math.BigDecimal

@Composable
internal fun AdminUsersScreen(state: AdminUsersViewState, viewModel: MainViewModel) {
    var search by rememberSaveable { mutableStateOf(state.search) }
    val listState = rememberLazyListState()
    val focus = LocalFocusManager.current
    fun submitSearch() {
        focus.clearFocus()
        viewModel.loadAdminUsers(search)
    }

    LaunchedEffect(Unit) { viewModel.loadAdminUsers(state.search, state.page) }
    LaunchedEffect(state.search, state.page) { listState.scrollToItem(0) }

    val detail = state.detail
    if (detail == null) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        modifier = Modifier.weight(1f),
                        label = { Text("邮箱或用户名") },
                        leadingIcon = { Icon(Icons.Outlined.Search, null) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { submitSearch() }),
                    )
                    TextButton(onClick = ::submitSearch) { Text("搜索") }
                }
                TextButton(
                    onClick = { viewModel.loadAdminUsers(state.search, state.page) },
                    enabled = !state.loading,
                ) { Text("刷新列表") }
                BalanceChangeStatus(state, viewModel)
            }
            if (state.loading) item { FullScreenLoading("正在加载用户") }
            state.error?.let { error -> item { ErrorText(error) } }
            state.users?.let { users ->
                item { SectionHeader("用户", "共 ${users.total} 人") }
                if (users.items.isEmpty()) item { EmptyState("没有匹配的用户") }
                items(users.items, key = { it.id }) { user ->
                    AdminUserCard(user) { viewModel.openAdminUser(user.id) }
                }
                item {
                    AdminUsersPagination(users.page, users.pages, state.loading) {
                        viewModel.loadAdminUsers(state.search, it)
                    }
                }
            }
        }
    } else {
        key(detail.userId) { AdminUserDetails(state, detail, viewModel) }
    }
}

@Composable
private fun AdminUserCard(user: AdminUser, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = AppCardShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = appCardBorder(),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(38.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(user.username.ifBlank { user.email }.take(1).uppercase(),
                        color = MaterialTheme.colorScheme.onPrimaryContainer, fontWeight = FontWeight.SemiBold)
                }
                Column(Modifier.weight(1f)) {
                    Text(user.username.ifBlank { user.email.ifBlank { "用户 #${user.id}" } },
                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (user.username.isNotBlank() && user.email.isNotBlank()) {
                        Text(user.email, style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Icon(Icons.Outlined.ChevronRight, null, modifier = Modifier.size(18.dp))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("#${user.id} · ${user.roleLabel()} · ${user.statusLabel()}", modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(user.balanceLabel(), fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun AdminUserDetails(state: AdminUsersViewState, detail: AdminUserDetailState, viewModel: MainViewModel) {
    var operation by rememberSaveable { mutableStateOf<AdminBalanceOperation?>(null) }
    val canChangeBalance = detail.user?.balance != null && state.balanceReviewLoaded &&
        !detail.loading && detail.error == null && !state.balanceSaving && state.pendingBalanceChange == null

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            TextButton(
                onClick = { viewModel.openAdminUser(detail.userId) },
                enabled = !detail.loading,
            ) { Text("刷新详情和流水") }
            BalanceChangeStatus(state, viewModel)
        }
        if (detail.loading && detail.user == null) item { FullScreenLoading("正在加载用户详情") }
        detail.error?.let { error -> item { ErrorText(error) } }
        detail.user?.let { user ->
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = AppCardShape,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = appCardBorder(),
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(user.username.ifBlank { user.email.ifBlank { "用户 #${user.id}" } },
                            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                        if (user.username.isNotBlank() && user.email.isNotBlank()) Text(user.email)
                        Text("当前余额", style = MaterialTheme.typography.labelMedium)
                        Text(user.balanceLabel(), style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(onClick = { operation = AdminBalanceOperation.ADD }, enabled = canChangeBalance) {
                                Text(AdminBalanceOperation.ADD.label)
                            }
                            OutlinedButton(
                                onClick = { operation = AdminBalanceOperation.SUBTRACT },
                                enabled = canChangeBalance && (user.balance?.signum() ?: 0) > 0,
                            ) { Text(AdminBalanceOperation.SUBTRACT.label) }
                        }
                    }
                }
            }
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = AppCardShape,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = appCardBorder(),
                ) {
                    Column(Modifier.padding(horizontal = 14.dp)) {
                        LabeledRow("用户 ID", user.id.toString())
                        LabeledRow("角色", user.roleLabel())
                        LabeledRow("状态", user.statusLabel())
                        user.frozenBalance?.takeIf { it.signum() != 0 }?.let {
                            LabeledRow("冻结余额", dollarAmount(it))
                        }
                        user.concurrency?.let { LabeledRow("并发额度", it.toString()) }
                        user.rpmLimit?.let { LabeledRow("每分钟请求上限", if (it == 0) "不限" else it.toString()) }
                        LabeledRow("注册时间", adminUserDate(user.createdAt))
                        LabeledRow("最后活跃", adminUserDate(user.lastActiveAt))
                        LabeledRow("最后使用", adminUserDate(user.lastUsedAt))
                        user.notes?.takeIf { it.isNotBlank() }?.let {
                            Text("备注：$it", modifier = Modifier.padding(vertical = 12.dp))
                        }
                    }
                }
            }
        }
        item { SectionHeader("余额变动记录") }
        if (detail.historyLoading) item { FullScreenLoading("正在加载记录") }
        detail.historyError?.let { error ->
            item {
                ErrorText(error)
                TextButton(onClick = { viewModel.loadAdminBalanceHistory(detail.userId, detail.historyPage) }) {
                    Text("重试加载记录")
                }
            }
        }
        detail.history?.let { history ->
            if (history.items.isEmpty() && !detail.historyLoading) item { EmptyState("暂无余额变动记录") }
            items(history.items, key = { it.id }) { record -> AdminBalanceRecordCard(record) }
            item {
                AdminUsersPagination(history.page, history.pages, detail.historyLoading) {
                    viewModel.loadAdminBalanceHistory(detail.userId, it)
                }
            }
        }
    }

    val user = detail.user
    val selected = operation
    if (selected != null && user != null && user.balance != null) {
        AdminBalanceDialog(
            user = user,
            operation = selected,
            submitEnabled = canChangeBalance,
            onDismiss = { operation = null },
            onSubmit = { amount, notes ->
                viewModel.changeAdminUserBalance(user.id, selected, amount, notes)
                operation = null
            },
        )
    }
}

@Composable
private fun BalanceChangeStatus(state: AdminUsersViewState, viewModel: MainViewModel) {
    val pending = state.pendingBalanceChange
    if (state.balanceSaving) Text("正在提交余额变更…", style = MaterialTheme.typography.bodyMedium)
    state.balanceError?.let { error ->
        ErrorText(error)
        if (pending != null) {
            Text("用户 #${pending.userId} · ${pending.operation.label} ${dollarAmount(pending.amount)}",
                style = MaterialTheme.typography.bodySmall)
            Text(formatDate(pending.submittedAt), style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (state.detail?.userId != pending.userId) {
                    TextButton(onClick = { viewModel.openAdminUser(pending.userId) }) { Text("查看用户和流水") }
                } else {
                    TextButton(onClick = viewModel::dismissAdminBalanceError) { Text("已核对结果") }
                }
            }
        } else {
            TextButton(onClick = viewModel::dismissAdminBalanceError) { Text("关闭提示") }
        }
    }
}

@Composable
private fun AdminBalanceDialog(
    user: AdminUser,
    operation: AdminBalanceOperation,
    submitEnabled: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (BigDecimal, String) -> Unit,
) {
    val balance = requireNotNull(user.balance)
    var amountText by rememberSaveable { mutableStateOf("") }
    var notes by rememberSaveable { mutableStateOf("") }
    val amount = adminBalanceAmount(amountText)
    val preview = amount?.let { operation.resultingBalance(balance, it) }
    val balanceError = preview?.let { operation.resultingBalanceError(it) }
    val invalidAmount = amountText.isNotBlank() && amount == null
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(operation.label) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(user.email.ifBlank { user.username.ifBlank { "用户 #${user.id}" } })
                Text("当前余额 ${dollarAmount(balance)}")
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("金额（USD）") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = invalidAmount || balanceError != null,
                    supportingText = {
                        if (invalidAmount) Text("请输入正数金额，最多 8 位小数")
                        balanceError?.let { Text(it) }
                    },
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("备注（可选）") },
                    maxLines = 3,
                )
                if (preview != null && balanceError == null) {
                    Text("预计余额 ${dollarAmount(preview)}", fontWeight = FontWeight.SemiBold)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { amount?.let { onSubmit(it, notes) } },
                enabled = submitEnabled && amount != null && balanceError == null,
            ) { Text("确认${operation.label}") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

@Composable
private fun AdminBalanceRecordCard(record: AdminBalanceRecord) {
    val title = when (record.type) {
        "admin_balance" -> if (record.value.signum() < 0) "管理员扣减余额" else "管理员充值"
        "balance" -> "余额充值"
        "affiliate_balance" -> "推广返利"
        "concurrency", "admin_concurrency" -> "并发额度调整"
        "subscription" -> "订阅调整"
        else -> record.type.ifBlank { "账户变动" }
    }
    val prefix = if (record.value.signum() > 0) "+" else ""
    val value = when (record.type) {
        "admin_balance", "balance", "affiliate_balance" -> prefix + dollarAmount(record.value)
        "concurrency", "admin_concurrency" -> "$prefix${record.value.toInt()}"
        "subscription" -> record.validityDays?.let { "$it 天" }.orEmpty()
        else -> ""
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = AppCardShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = appCardBorder(),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(title, modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                if (value.isNotEmpty()) Text(value)
            }
            Text(adminUserDate(record.usedAt ?: record.createdAt), style = MaterialTheme.typography.bodySmall)
            record.notes?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
    }
}

@Composable
private fun AdminUsersPagination(page: Int, pages: Int, loading: Boolean, onPage: (Int) -> Unit) {
    if (pages <= 1 && page <= 1) return
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = { onPage(page - 1) }, enabled = !loading && page > 1) { Text("上一页") }
        Text("$page / $pages", style = MaterialTheme.typography.bodySmall)
        TextButton(onClick = { onPage(page + 1) }, enabled = !loading && page < pages) { Text("下一页") }
    }
}

@Composable
private fun ErrorText(message: String) {
    Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
}

private fun AdminUser.balanceLabel(): String = balance?.let(::dollarAmount) ?: "—"

private fun AdminUser.roleLabel(): String = when (role) {
    "admin" -> "管理员"
    "user" -> "用户"
    else -> role.ifBlank { "—" }
}

private fun AdminUser.statusLabel(): String = when (status) {
    "active" -> "启用"
    "disabled", "inactive" -> "禁用"
    else -> status.ifBlank { "—" }
}

private fun adminUserDate(value: String?): String = if (value.isNullOrBlank()) "—" else formatDate(value)

private fun dollarAmount(value: BigDecimal): String {
    val decimal = value.abs().stripTrailingZeros()
    val sign = if (value.signum() < 0) "-" else ""
    return sign + "$" + decimal.setScale(decimal.scale().coerceAtLeast(2)).toPlainString()
}

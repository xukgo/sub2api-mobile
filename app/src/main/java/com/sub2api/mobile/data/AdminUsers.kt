package com.sub2api.mobile.data

import java.math.BigDecimal

data class AdminUser(
    val id: Long = 0,
    val email: String = "",
    val username: String = "",
    val role: String = "",
    val status: String = "",
    val balance: BigDecimal? = null,
    val frozenBalance: BigDecimal? = null,
    val concurrency: Int? = null,
    val rpmLimit: Int? = null,
    val createdAt: String? = null,
    val lastActiveAt: String? = null,
    val lastUsedAt: String? = null,
    val notes: String? = null,
)

data class AdminBalanceRecord(
    val id: Long = 0,
    val type: String = "",
    val value: BigDecimal = BigDecimal.ZERO,
    val usedAt: String? = null,
    val createdAt: String? = null,
    val notes: String? = null,
    val validityDays: Int? = null,
)

enum class AdminBalanceOperation(val label: String, val apiValue: String) {
    ADD("充值", "add"),
    SUBTRACT("扣减余额", "subtract"),
}

data class AdminBalanceRequest(
    val balance: BigDecimal,
    val operation: String,
    val notes: String,
)

internal fun adminBalanceAmount(input: String): BigDecimal? {
    val text = input.trim().replace(',', '.')
    if (!text.matches(Regex("[0-9]*\\.?[0-9]+"))) return null
    return text.toBigDecimalOrNull()?.stripTrailingZeros()?.takeIf(::isAdminBalanceAmount)
}

private val adminBalanceLimit = BigDecimal("1000000000000")

internal fun isAdminBalanceAmount(amount: BigDecimal): Boolean =
    amount.signum() > 0 && amount.stripTrailingZeros().scale() <= 8 &&
        amount < adminBalanceLimit && BigDecimal.valueOf(amount.toDouble()).compareTo(amount) == 0

internal fun AdminBalanceOperation.resultingBalance(balance: BigDecimal, amount: BigDecimal): BigDecimal =
    if (this == AdminBalanceOperation.ADD) balance + amount else balance - amount

internal fun AdminBalanceOperation.resultingBalanceError(result: BigDecimal): String? = when {
    result >= adminBalanceLimit -> "调整后的余额超过服务端支持的范围"
    result.signum() >= 0 -> null
    this == AdminBalanceOperation.ADD -> "充值后余额必须大于或等于零"
    else -> "扣减金额不能超过当前余额"
}

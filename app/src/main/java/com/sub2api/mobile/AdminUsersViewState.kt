package com.sub2api.mobile

import com.sub2api.mobile.data.AdminBalanceRecord
import com.sub2api.mobile.data.PendingAdminBalanceChange
import com.sub2api.mobile.data.AdminUser
import com.sub2api.mobile.data.Paginated

data class AdminUsersViewState(
    val search: String = "",
    val page: Int = 1,
    val users: Paginated<AdminUser>? = null,
    val loading: Boolean = false,
    val error: String? = null,
    val detail: AdminUserDetailState? = null,
    val pendingBalanceChange: PendingAdminBalanceChange? = null,
    val balanceReviewLoaded: Boolean = false,
    val balanceSaving: Boolean = false,
    val balanceError: String? = null,
)

data class AdminUserDetailState(
    val userId: Long,
    val user: AdminUser? = null,
    val loading: Boolean = false,
    val error: String? = null,
    val history: Paginated<AdminBalanceRecord>? = null,
    val historyPage: Int = 1,
    val historyLoading: Boolean = false,
    val historyError: String? = null,
)

package com.sub2api.mobile.data

import android.util.AtomicFile
import com.google.gson.Gson
import java.io.File
import java.io.FileNotFoundException
import java.math.BigDecimal
import java.security.MessageDigest

data class PendingAdminBalanceChange(
    val userId: Long,
    val operation: AdminBalanceOperation,
    val amount: BigDecimal,
    val submittedAt: String,
)

internal class AdminBalanceReviewStore(directory: File, serverUrl: String, adminId: Long) {
    private val gson = Gson()
    private val file = AtomicFile(File(directory, "admin-balance-" + scopeHash(serverUrl, adminId)))

    fun read(): PendingAdminBalanceChange? = try {
        file.openRead().bufferedReader().use { reader ->
            checkNotNull(gson.fromJson(reader, PendingAdminBalanceChange::class.java)) { "余额操作记录无法读取" }
        }
    } catch (error: FileNotFoundException) {
        if (file.baseFile.exists()) throw error
        null
    }

    fun save(change: PendingAdminBalanceChange) {
        val stream = file.startWrite()
        try {
            stream.write(gson.toJson(change).toByteArray(Charsets.UTF_8))
            file.finishWrite(stream)
        } catch (error: Exception) {
            file.failWrite(stream)
            throw error
        }
        check(read() == change) { "余额操作记录无法保存" }
    }

    fun clear() {
        file.delete()
        check(read() == null) { "余额操作记录无法清除" }
    }

    private fun scopeHash(serverUrl: String, adminId: Long): String =
        MessageDigest.getInstance("SHA-256")
            .digest("$serverUrl\n$adminId".toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
}

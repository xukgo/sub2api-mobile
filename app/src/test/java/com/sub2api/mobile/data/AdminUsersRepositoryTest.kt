package com.sub2api.mobile.data

import com.google.gson.JsonParser
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal
import java.util.concurrent.TimeUnit

class AdminUsersRepositoryTest {
    @Test
    fun readsPaginatedUsersDetailsAndBalanceHistory() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            val repository = repository(server)
            server.enqueue(response("""{"page":2,"pages":3,"total":43,"items":[{"id":7,"email":"example@example.com","balance":15.5}]}"""))
            server.enqueue(response("""{"id":7,"balance":15.5,"last_used_at":"2026-12-03T10:00:00Z"}"""))
            server.enqueue(response("""{"page":2,"pages":3,"items":[{"id":9,"type":"admin_balance","value":-2.5,"notes":"Adjustment"}]}"""))

            val users = repository.adminUsers("example@example.com", 2)
            val listUrl = server.takeRequest(5, TimeUnit.SECONDS)!!.requestUrl!!
            assertEquals("/api/v1/admin/users", listUrl.encodedPath)
            assertEquals("2", listUrl.queryParameter("page"))
            assertEquals("example@example.com", listUrl.queryParameter("search"))
            assertEquals(BigDecimal("15.5"), users.items.single().balance)

            assertEquals("2026-12-03T10:00:00Z", repository.adminUser(7).lastUsedAt)
            assertEquals("/api/v1/admin/users/7", server.takeRequest(5, TimeUnit.SECONDS)!!.path)

            val history = repository.adminUserBalanceHistory(7, 2)
            val historyUrl = server.takeRequest(5, TimeUnit.SECONDS)!!.requestUrl!!
            assertEquals("/api/v1/admin/users/7/balance-history", historyUrl.encodedPath)
            assertEquals("2", historyUrl.queryParameter("page"))
            assertEquals(BigDecimal("-2.5"), history.items.single().value)
            assertEquals("Adjustment", history.items.single().notes)
        }
    }

    @Test
    fun doesNotResendBalanceChangeOnRetryableHttpFailure() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            val repository = repository(server)
            val change = AdminBalanceRequest(BigDecimal("2.5"), AdminBalanceOperation.SUBTRACT.apiValue, "Adjustment")
            server.enqueue(MockResponse().setResponseCode(503).setHeader("Retry-After", "0")
                .setBody("""{"message":"Unavailable"}"""))
            server.enqueue(response("""{"id":7,"balance":13}"""))

            val error = runCatching { repository.updateAdminUserBalance(7, "operation-id", change) }.exceptionOrNull()
            assertEquals(503, (error as ApiException).status)
            assertEquals(1, server.requestCount)
            val request = server.takeRequest(5, TimeUnit.SECONDS)!!
            assertEquals("POST", request.method)
            assertEquals("/api/v1/admin/users/7/balance", request.path)
            assertEquals("operation-id", request.getHeader("Idempotency-Key"))
            val body = JsonParser.parseString(request.body.readUtf8()).asJsonObject
            assertEquals(BigDecimal("2.5"), body["balance"].asBigDecimal)
            assertEquals("subtract", body["operation"].asString)
            assertEquals("Adjustment", body["notes"].asString)
        }
    }

    @Test
    fun parsesPositiveDecimalAmountsWithoutSilentlyRounding() {
        assertEquals(BigDecimal("2.5"), adminBalanceAmount(" 2,50 "))
        assertEquals(BigDecimal("0.00000001"), adminBalanceAmount("0.00000001"))
        for (input in listOf("0", "-1", "NaN", "1e5", "0.000000001", "1000000000000")) {
            assertNull(adminBalanceAmount(input))
        }
    }

    @Test
    fun validatesResultingBalanceAgainstServerRange() {
        val subtract = AdminBalanceOperation.SUBTRACT
        val add = AdminBalanceOperation.ADD
        assertNull(subtract.resultingBalanceError(subtract.resultingBalance(BigDecimal("2.5"), BigDecimal("2.5"))))
        assertNotNull(subtract.resultingBalanceError(subtract.resultingBalance(BigDecimal("2.5"), BigDecimal("3"))))
        assertNotNull(add.resultingBalanceError(add.resultingBalance(BigDecimal("-3"), BigDecimal("2.5"))))
        assertNotNull(add.resultingBalanceError(add.resultingBalance(BigDecimal("999999999999"), BigDecimal.ONE)))
    }

    private fun repository(server: MockWebServer): ApiRepository {
        val store = SessionStore(MemorySessionPersistence())
        store.saveServer(null, "Test", server.url("/").toString())
        store.setTokens(store.state.value, "access", "refresh", 3600)
        return ApiRepository(store, ApiClientFactory(store))
    }

    private fun response(data: String) = MockResponse()
        .setHeader("Content-Type", "application/json")
        .setBody("""{"code":0,"data":$data}""")
}

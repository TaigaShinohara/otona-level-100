package com.taigashinohara.otonalevel100

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 端末AI層の単体テスト（組み込みガイドのテストの型）：
 * フェイククライアントで状態機械・probe・再試行・フォールバックを検証する。
 */
class OnDeviceAiTest {

    private class FakeClient(
        var status: AiStatus = AiStatus.AVAILABLE,
        var statusThrows: Boolean = false,
        val generateQueue: ArrayDeque<() -> String?> = ArrayDeque(),
        var downloadResult: Boolean = true,
    ) : OnDeviceTextClient {
        var checkCalls = 0
        var generateCalls = 0
        var downloadCalls = 0

        override suspend fun checkStatus(): AiStatus {
            checkCalls++
            if (statusThrows) throw IllegalStateException("check failed on this device")
            return status
        }

        override suspend fun downloadModel(): Boolean {
            downloadCalls++
            return downloadResult
        }

        override suspend fun generate(prompt: String): String? {
            generateCalls++
            val next = generateQueue.removeFirstOrNull() ?: { "次は木馬で気をそらそうっと。" }
            return next()
        }
    }

    private class FakeCache(var value: String = "")

    private fun backend(client: FakeClient, cache: FakeCache = FakeCache()) =
        OnDeviceAi(client, { cache.value }, { cache.value = it })

    private val stats = SessionStats(
        correct = 4, attempted = 5, bestGenre = "敬語",
        level = 12, title = "背伸びする子", leveledUp = false,
    )

    @Test
    fun rejectsEncouragementAndWrongLevelVoice() = runBlocking {
        val client = FakeClient()
        client.generateQueue.add { "がんばったね。" }
        assertNull(backend(client).sessionComment(stats.copy(level = 100)))
    }

    @Test
    fun availableGeneratesComment() = runBlocking {
        val client = FakeClient()
        val comment = backend(client).sessionComment(stats)
        assertEquals("次は木馬で気をそらそうっと。", comment)
        assertEquals(1, client.generateCalls)
    }

    @Test
    fun needsDownloadFallsBackWithoutGeneratingOrDownloading() = runBlocking {
        val client = FakeClient(status = AiStatus.NEEDS_DOWNLOAD)
        assertNull(backend(client).sessionComment(stats))
        assertEquals(0, client.generateCalls)
        assertEquals(0, client.downloadCalls) // 通常フローで勝手にDLしない
    }

    @Test
    fun unavailableFallsBack() = runBlocking {
        val client = FakeClient(status = AiStatus.UNAVAILABLE)
        assertNull(backend(client).sessionComment(stats))
        assertEquals(0, client.generateCalls)
    }

    @Test
    fun checkFailedProbesGenerationAndPromotesCache() = runBlocking {
        val client = FakeClient(statusThrows = true)
        val cache = FakeCache()
        val comment = backend(client, cache).sessionComment(stats)
        assertEquals("次は木馬で気をそらそうっと。", comment)
        assertEquals(OnDeviceAi.CACHE_AVAILABLE, cache.value) // probe成功で利用可に昇格
    }

    @Test
    fun firstGenerationFailureRetriesOnce() = runBlocking {
        val client = FakeClient()
        client.generateQueue.add { throw RuntimeException("AICore warming up") }
        client.generateQueue.add { "採点機に飴をあげたら、味方になるかな？" }
        val comment = backend(client).sessionComment(stats)
        assertEquals("採点機に飴をあげたら、味方になるかな？", comment)
        assertEquals(2, client.generateCalls)
    }

    @Test
    fun persistentFailureReturnsNullAndKeepsErrorDetail() = runBlocking {
        val client = FakeClient()
        client.generateQueue.add { throw RuntimeException("boom1") }
        client.generateQueue.add { throw RuntimeException("boom2") }
        val ai = backend(client)
        assertNull(ai.sessionComment(stats))
        assertTrue(ai.lastErrorDetail.contains("boom2"))
    }

    @Test
    fun cachedAvailableSkipsStatusCheck() = runBlocking {
        val client = FakeClient(statusThrows = true) // 確認APIは壊れている設定
        val cache = FakeCache(OnDeviceAi.CACHE_AVAILABLE)
        val comment = backend(client, cache).sessionComment(stats)
        assertEquals(0, client.checkCalls) // キャッシュで確認を省いた
        assertEquals("次は木馬で気をそらそうっと。", comment)
    }

    @Test
    fun prepareModelClearsCacheOnSuccess() = runBlocking {
        val client = FakeClient(downloadResult = true)
        val cache = FakeCache(OnDeviceAi.CACHE_NEEDS_DOWNLOAD)
        assertTrue(backend(client, cache).prepareModel())
        assertEquals("", cache.value) // 次回は再確認する
        assertEquals(1, client.downloadCalls)
    }

    @Test
    fun sanitizeRules() {
        assertEquals("いい調子だね。", AiComment.sanitize("```\nいい調子だね。\n```"))
        assertEquals("その調子。", AiComment.sanitize("はい、その調子。"))
        assertNull(AiComment.sanitize("詳しくは https://example.com を見てね"))
        assertNull(AiComment.sanitize(""))
        assertNull(AiComment.sanitize(null))
        assertNull(AiComment.sanitize("短"))
        val long = "あ".repeat(200)
        val trimmed = AiComment.sanitize(long)
        assertTrue(trimmed != null && trimmed.length <= AiComment.MAX_CHARS + 31)
    }

    @Test
    fun promptCarriesOnlyStats() {
        val p = AiComment.promptFor(stats)
        assertTrue(p.contains("5問中4問正解"))
        assertTrue(p.contains("敬語"))
        assertTrue(p.contains("Lv.12"))
        assertTrue(p.contains("新しい事実や知識は書かないこと"))
    }
}

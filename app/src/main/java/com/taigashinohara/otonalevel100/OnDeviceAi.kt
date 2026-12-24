package com.taigashinohara.otonalevel100

import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.Generation
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.withTimeoutOrNull

/**
 * 端末AI（Gemini Nano / AICore）の組み込み層。
 *
 * 設計はアイデアホリホリで実機実証された「端末AI組み込みガイド」が正本：
 * - 生成は ML Kit GenAI Prompt API に任せ、その上に状態機械＋リトライ＋
 *   寛容な整形の層を被せる（生の呼び出しだけだと実機で静かに死ぬ）
 * - 状態は4値＋確認失敗。確認APIだけ失敗する端末が実在するため、
 *   CHECK_FAILED では諦めずに生成を直接試す（probe）
 * - AICore の初回生成失敗には全体で1回だけ再試行する
 * - モデルDLは通常フローでは絶対に始めない（診断画面からだけ）
 * - 失敗はすべて null に倒し、呼び出し側は従来のルールベース表示に
 *   フォールバックする。端末AIに機能を人質に取らせない
 * - 失敗理由は lastErrorDetail に保全し、診断画面で読めるようにする
 *   （ユーザー向け文面にネイティブ例外の生メッセージは出さない）
 */

enum class AiStatus { AVAILABLE, NEEDS_DOWNLOAD, DOWNLOADING, UNAVAILABLE, CHECK_FAILED }

/** 端末AIクライアントの抽象。テストではフェイクに差し替える。 */
interface OnDeviceTextClient {
    /** 使えるかを確認する。例外は「確認失敗」として呼び出し側が扱う。 */
    suspend fun checkStatus(): AiStatus

    /** モデルをダウンロードする。完了したら true。 */
    suspend fun downloadModel(): Boolean

    /** テキストを生成する。生成できなければ null、失敗は例外でもよい。 */
    suspend fun generate(prompt: String): String?
}

/** ML Kit GenAI Prompt API の実クライアント。 */
class MlKitOnDeviceClient : OnDeviceTextClient {
    override suspend fun checkStatus(): AiStatus =
        when (Generation.getClient().checkStatus()) {
            FeatureStatus.AVAILABLE -> AiStatus.AVAILABLE
            FeatureStatus.DOWNLOADABLE -> AiStatus.NEEDS_DOWNLOAD
            FeatureStatus.DOWNLOADING -> AiStatus.DOWNLOADING
            else -> AiStatus.UNAVAILABLE
        }

    override suspend fun downloadModel(): Boolean {
        var completed = false
        var failed = false
        Generation.getClient().download().collect { st ->
            when (st) {
                is DownloadStatus.DownloadCompleted -> completed = true
                is DownloadStatus.DownloadFailed -> failed = true
                else -> {}
            }
        }
        return completed && !failed
    }

    override suspend fun generate(prompt: String): String? =
        Generation.getClient().generateContent(prompt)
            .candidates.firstOrNull()?.text
}

/** 結果画面の「ひとこと」生成に渡す、そのセットの成績だけ（事実はここだけ）。 */
data class SessionStats(
    val correct: Int,
    val attempted: Int,
    val bestGenre: String?,
    val level: Int,
    val title: String,
    val leveledUp: Boolean,
)

/** プロンプト組み立てと出力の整形。端末AIに依存しない純粋ロジック。 */
object AiComment {
    const val MAX_CHARS = 90

    fun choices(level: Int) = when {
        level >= LevelSystem.MAX_LEVEL -> listOf("次回はどうぞご欠席くださいませ。", "採点機に抗議してまいります。")
        level >= Warden.FRACTURE.from -> listOf("空の幕を張り直せ。急げ。", "採点機の電源を抜け……抜けないのか！")
        level >= Warden.HOSTILE.from -> listOf("門の鍵を替えろ。今すぐだ。", "採点機め、余計なことを。")
        level >= Warden.ANNOYED.from -> listOf("係員、綿あめを山盛りにしておけ。", "門の油を拭き取っておくんだった。")
        else -> listOf("次は木馬で気をそらそうっと。", "採点機に飴をあげたら、味方になるかな？")
    }

    fun promptFor(s: SessionStats): String {
        val genre = s.bestGenre?.let { "得意なジャンルは「$it」。" } ?: ""
        val up = if (s.leveledUp) "レベルアップ。" else ""
        return "夢の園に客を引き止めたい管理人の独り言を選んでください。" +
            "${s.attempted}問中${s.correct}問正解。$genre$up Lv.${s.level}（${s.title}）。" +
            "新しい事実や知識は書かないこと。次から一つだけ原文のまま返してください。\n" +
            choices(s.level).joinToString("\n")
    }

    /**
     * 生成文の整形。コードフェンス・引用符・前置きを取り除き、長すぎる
     * ものやURL混じりのものは採用しない（null＝フォールバック行き）。
     * モデルの文を原文と厳密に突き合わせるような検証はしない（ガイドの教訓）。
     */
    fun sanitize(raw: String?): String? {
        var t = raw?.trim() ?: return null
        if (t.isEmpty()) return null
        t = t.replace("```", "").trim()
        // 先頭の引用符や「はい、」等の前置きを軽く落とす
        t = t.trim('「', '」', '『', '』', '"', '“', '”', ' ', '\n')
        if (t.startsWith("はい、")) t = t.removePrefix("はい、").trim()
        if (t.contains("http://") || t.contains("https://")) return null
        t = t.replace("\n", " ")
        if (t.length < 4) return null
        if (t.length > MAX_CHARS + 30) t = t.take(MAX_CHARS + 30).trimEnd() + "…"
        return t
    }
}

class OnDeviceAi(
    private val client: OnDeviceTextClient,
    private val cacheGet: () -> String,
    private val cacheSet: (String) -> Unit,
) {
    companion object {
        const val STATUS_TIMEOUT_MS = 6_000L
        const val DOWNLOAD_TIMEOUT_MS = 120_000L
        const val GENERATE_TIMEOUT_MS = 20_000L
        const val CACHE_AVAILABLE = "available"
        const val CACHE_NEEDS_DOWNLOAD = "needs_download"
        const val CACHE_UNAVAILABLE = "unavailable"
    }

    /** 直近の失敗理由（診断画面用：例外名＋メッセージ、先頭300字）。 */
    @Volatile
    var lastErrorDetail: String = ""
        private set

    private fun recordError(e: Throwable) {
        lastErrorDetail = (e.javaClass.simpleName + ": " + (e.message ?: "")).take(300)
    }

    /** キャッシュ済みの確定状態。未確定なら null。 */
    fun cachedStatus(): AiStatus? = when (cacheGet()) {
        CACHE_AVAILABLE -> AiStatus.AVAILABLE
        CACHE_NEEDS_DOWNLOAD -> AiStatus.NEEDS_DOWNLOAD
        CACHE_UNAVAILABLE -> AiStatus.UNAVAILABLE
        else -> null
    }

    private fun cache(status: AiStatus) {
        when (status) {
            AiStatus.AVAILABLE -> cacheSet(CACHE_AVAILABLE)
            AiStatus.NEEDS_DOWNLOAD -> cacheSet(CACHE_NEEDS_DOWNLOAD)
            AiStatus.UNAVAILABLE -> cacheSet(CACHE_UNAVAILABLE)
            else -> {}
        }
    }

    /** 状態確認（タイムアウト時は CHECK_FAILED）。確定状態はキャッシュする。 */
    suspend fun diagnose(): AiStatus {
        val status = try {
            withTimeoutOrNull(STATUS_TIMEOUT_MS) { client.checkStatus() }
                ?: AiStatus.CHECK_FAILED
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            // 端末AIの初期化失敗は Error 系で来ることもある。アプリを巻き込まない。
            recordError(e)
            AiStatus.CHECK_FAILED
        }
        if (status != AiStatus.CHECK_FAILED && status != AiStatus.DOWNLOADING) cache(status)
        return status
    }

    /** モデルの準備（診断画面からだけ呼ぶ）。成功したら状態を再確認する。 */
    suspend fun prepareModel(): Boolean {
        val ok = try {
            withTimeoutOrNull(DOWNLOAD_TIMEOUT_MS) { client.downloadModel() } ?: false
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            recordError(e)
            false
        }
        if (ok) cacheSet("")
        return ok
    }

    /** 生成を1回試す（初回失敗への1回再試行つき）。整形して返す。 */
    private suspend fun generateWithRetry(prompt: String, allowed: List<String>): String? {
        for (attempt in 0..1) {
            try {
                val raw = withTimeoutOrNull(GENERATE_TIMEOUT_MS) { client.generate(prompt) }
                val clean = AiComment.sanitize(raw)
                if (clean != null && clean in allowed) return clean
                if (raw != null) recordError(IllegalStateException("生成文が整形で不採用"))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                recordError(e)
            }
            if (attempt == 0) delay(1_000)
        }
        return null
    }

    /**
     * 結果画面の「ひとこと」。使えなければ null（呼び出し側がルールに倒す）。
     * 通常フローでモデルDLは始めない。
     */
    suspend fun sessionComment(stats: SessionStats): String? {
        val prompt = AiComment.promptFor(stats)
        return when (cachedStatus() ?: diagnose()) {
            AiStatus.AVAILABLE -> generateWithRetry(prompt, AiComment.choices(stats.level))?.also { cache(AiStatus.AVAILABLE) }
            // 確認だけ失敗する端末向け probe：生成を直接試し、通れば利用可に昇格
            AiStatus.CHECK_FAILED -> generateWithRetry(prompt, AiComment.choices(stats.level))?.also { cache(AiStatus.AVAILABLE) }
            else -> null
        }
    }

    /** 診断画面の「生成を試す」。 */
    suspend fun verifyGeneration(): String? =
        generateWithRetry("「管理人、応答せよ」とだけ返してください。", listOf("管理人、応答せよ"))
}

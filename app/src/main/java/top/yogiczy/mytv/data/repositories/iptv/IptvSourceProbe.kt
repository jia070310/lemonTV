package top.yogiczy.mytv.data.repositories.iptv

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import top.yogiczy.mytv.data.utils.Constants
import top.yogiczy.mytv.ui.utils.SP
import top.yogiczy.mytv.utils.Logger

/**
 * 静默探测直播源地址是否可用（能拉到合法 m3u / tvbox 列表）。
 *
 * 失败源会进入冷却：热路径融合时跳过或排到最后，空闲时再慢慢重测。
 */
object IptvSourceProbe {
    private val log = Logger.create(javaClass.simpleName)

    data class ProbeResult(
        val url: String,
        val available: Boolean,
        /** 探测耗时；跳过或失败时为 -1 */
        val latencyMs: Long = -1L,
        val kind: IptvSourceFailKind? = null,
        val message: String? = null,
        /** 因冷却未实际发起网络探测 */
        val skipped: Boolean = false,
    )

    /**
     * 并行探测多个源；结果会写回可用列表、延迟与失败冷却信息。
     *
     * @param includeCooldownFailures false 时跳过仍在冷却期的失败源（视为暂不可用）
     * @param replaceAvailable true 时用本次结果整体替换可用列表；false 时与旧列表合并（适合单条恢复）
     */
    suspend fun probeAll(
        urls: List<String>,
        repository: IptvRepository = IptvRepository(),
        includeCooldownFailures: Boolean = false,
        replaceAvailable: Boolean = true,
    ): List<ProbeResult> = withContext(Dispatchers.IO) {
        val distinct = urls.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (distinct.isEmpty()) {
            if (replaceAvailable) {
                SP.iptvSourceAvailableList = emptySet()
            }
            return@withContext emptyList()
        }

        val now = System.currentTimeMillis()
        val toProbe = mutableListOf<String>()
        val skipped = mutableListOf<ProbeResult>()

        distinct.forEach { url ->
            if (!includeCooldownFailures && isInFailCooldown(url, now)) {
                skipped += ProbeResult(
                    url = url,
                    available = false,
                    skipped = true,
                    kind = IptvSourceFailKind.FetchFailed,
                    message = "冷却期内跳过",
                )
            } else {
                toProbe += url
            }
        }

        if (skipped.isNotEmpty()) {
            log.i("探测跳过冷却期内失败源 ${skipped.size} 个，实际探测 ${toProbe.size} 个")
        }

        val probed = if (toProbe.isEmpty()) {
            emptyList()
        } else {
            coroutineScope {
                toProbe.map { url ->
                    async { probeOne(url, repository) }
                }.awaitAll()
            }
        }

        val results = probed + skipped
        persistResults(probed, replaceAvailable = replaceAvailable)
        SP.iptvSourceMergeLastProbeAt = now

        val ok = results.count { it.available }
        val bad = results.size - ok
        val skipCount = skipped.size
        log.i("直播源探测完成：可用 $ok，不可用 $bad（含跳过 $skipCount）")
        // 可用按延迟升序，失败/跳过排最后
        results.sortedWith(probeComparator())
    }

    /**
     * 仅探测一条源，并合并进可用列表（用于空闲静默恢复）。
     */
    suspend fun probeAndMergeOne(
        url: String,
        repository: IptvRepository = IptvRepository(),
    ): ProbeResult = withContext(Dispatchers.IO) {
        val result = probeOne(url, repository)
        persistResults(listOf(result), replaceAvailable = false)
        result
    }

    suspend fun probeOne(url: String, repository: IptvRepository = IptvRepository()): ProbeResult {
        val started = System.currentTimeMillis()
        return try {
            repository.probeSource(url)
            val ms = (System.currentTimeMillis() - started).coerceAtLeast(0L)
            log.i("源可用: $url ${ms}ms")
            ProbeResult(url = url, available = true, latencyMs = ms)
        } catch (ex: IptvSourceLoadException) {
            log.w("源不可用: $url -> ${ex.kind} ${ex.message}")
            ProbeResult(
                url = url,
                available = false,
                kind = ex.kind,
                message = ex.message,
            )
        } catch (ex: Exception) {
            log.w("源不可用: $url -> ${ex.message}")
            ProbeResult(
                url = url,
                available = false,
                kind = ex.iptvFailKind(),
                message = ex.message,
            )
        }
    }

    /** 是否到达下一次静默探测时间 */
    fun isProbeDue(now: Long = System.currentTimeMillis()): Boolean {
        val last = SP.iptvSourceMergeLastProbeAt
        if (last <= 0L) return true
        return now - last >= Constants.IPTV_SOURCE_MERGE_PROBE_INTERVAL
    }

    fun isInFailCooldown(url: String, now: Long = System.currentTimeMillis()): Boolean {
        val lastFail = SP.iptvSourceLastFailAt(url)
        if (lastFail <= 0L) return false
        if (url in SP.iptvSourceAvailableList) return false
        return now - lastFail < Constants.IPTV_SOURCE_FAIL_COOLDOWN
    }

    fun rememberSuccess(url: String, latencyMs: Long? = null) {
        val trimmed = url.trim()
        if (trimmed.isBlank()) return
        SP.setIptvSourceFailReason(trimmed, null)
        SP.setIptvSourceLastFailAt(trimmed, null)
        if (latencyMs != null && latencyMs >= 0) {
            SP.setIptvSourceLatencyMs(trimmed, latencyMs)
        }
        SP.iptvSourceAvailableList = SP.iptvSourceAvailableList + trimmed
    }

    fun rememberFailure(url: String, kind: IptvSourceFailKind? = null) {
        val trimmed = url.trim()
        if (trimmed.isBlank()) return
        SP.setIptvSourceFailReason(
            trimmed,
            (kind ?: IptvSourceFailKind.FetchFailed).name,
        )
        SP.setIptvSourceLastFailAt(trimmed, System.currentTimeMillis())
        SP.setIptvSourceLatencyMs(trimmed, null)
        SP.iptvSourceAvailableList = SP.iptvSourceAvailableList - trimmed
    }

    /** 当前仍标记为不可用（或不在可用列表）的源，冷却到期的排前面 */
    fun unavailableSources(
        allSources: List<String> = SP.getIptvSourceList(),
        now: Long = System.currentTimeMillis(),
    ): List<String> {
        val available = SP.iptvSourceAvailableList
        return allSources
            .map { it.trim() }
            .filter { it.isNotBlank() && it !in available }
            .distinct()
            .sortedWith(
                compareBy<String> { isInFailCooldown(it, now) }
                    .thenBy { SP.iptvSourceLastFailAt(it) },
            )
    }

    /** 按探测延迟升序；未知延迟靠后 */
    fun orderUrlsByLatency(urls: List<String>): List<String> {
        return urls.distinct().sortedWith(
            compareBy<String> {
                val ms = SP.iptvSourceLatencyMs(it)
                if (ms >= 0) 0 else 1
            }.thenBy {
                val ms = SP.iptvSourceLatencyMs(it)
                if (ms >= 0) ms else Long.MAX_VALUE
            },
        )
    }

    private fun persistResults(
        probed: List<ProbeResult>,
        replaceAvailable: Boolean,
    ) {
        val now = System.currentTimeMillis()
        probed.forEach { result ->
            if (result.available) {
                SP.setIptvSourceFailReason(result.url, null)
                SP.setIptvSourceLastFailAt(result.url, null)
                if (result.latencyMs >= 0) {
                    SP.setIptvSourceLatencyMs(result.url, result.latencyMs)
                }
            } else if (!result.skipped) {
                SP.setIptvSourceFailReason(
                    result.url,
                    (result.kind ?: IptvSourceFailKind.FetchFailed).name,
                )
                SP.setIptvSourceLastFailAt(result.url, now)
                SP.setIptvSourceLatencyMs(result.url, null)
            }
        }

        val probedOk = probed.filter { it.available }.map { it.url }.toSet()
        if (replaceAvailable) {
            // 冷却跳过的源保持不可用；本次探测成功的成为可用集
            SP.iptvSourceAvailableList = probedOk
        } else {
            val next = SP.iptvSourceAvailableList.toMutableSet()
            probed.forEach { result ->
                if (result.skipped) return@forEach
                if (result.available) next += result.url else next -= result.url
            }
            SP.iptvSourceAvailableList = next
        }
    }

    private fun probeComparator(): Comparator<ProbeResult> =
        compareBy<ProbeResult> { !it.available }
            .thenBy { if (it.latencyMs >= 0) it.latencyMs else Long.MAX_VALUE }
}

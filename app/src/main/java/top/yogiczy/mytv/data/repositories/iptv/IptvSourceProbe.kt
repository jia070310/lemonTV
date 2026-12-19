package top.yogiczy.mytv.data.repositories.iptv

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import top.yogiczy.mytv.ui.utils.SP
import top.yogiczy.mytv.utils.Logger

/**
 * 静默探测直播源地址是否可用（能拉到合法 m3u / tvbox 列表）。
 */
object IptvSourceProbe {
    private val log = Logger.create(javaClass.simpleName)

    data class ProbeResult(
        val url: String,
        val available: Boolean,
        val kind: IptvSourceFailKind? = null,
        val message: String? = null,
    )

    /**
     * 并行探测多个源；结果会写回 [SP.iptvSourceFailReasonMap] 与 [SP.iptvSourceAvailableList]。
     */
    suspend fun probeAll(
        urls: List<String>,
        repository: IptvRepository = IptvRepository(),
    ): List<ProbeResult> = withContext(Dispatchers.IO) {
        val distinct = urls.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (distinct.isEmpty()) {
            SP.iptvSourceAvailableList = emptySet()
            return@withContext emptyList()
        }

        val results = coroutineScope {
            distinct.map { url ->
                async { probeOne(url, repository) }
            }.awaitAll()
        }

        val available = results.filter { it.available }.map { it.url }.toSet()
        SP.iptvSourceAvailableList = available
        SP.iptvSourceMergeLastProbeAt = System.currentTimeMillis()

        results.forEach { result ->
            if (result.available) {
                SP.setIptvSourceFailReason(result.url, null)
            } else {
                SP.setIptvSourceFailReason(
                    result.url,
                    (result.kind ?: IptvSourceFailKind.FetchFailed).name,
                )
            }
        }

        val ok = available.size
        val bad = results.size - ok
        log.i("直播源探测完成：可用 $ok，不可用 $bad")
        results
    }

    suspend fun probeOne(url: String, repository: IptvRepository = IptvRepository()): ProbeResult {
        return try {
            repository.probeSource(url)
            ProbeResult(url = url, available = true)
        } catch (ex: IptvSourceLoadException) {
            log.w("源不可用: $url -> ${ex.kind} ${ex.message}")
            ProbeResult(url = url, available = false, kind = ex.kind, message = ex.message)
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
        return now - last >= top.yogiczy.mytv.data.utils.Constants.IPTV_SOURCE_MERGE_PROBE_INTERVAL
    }
}

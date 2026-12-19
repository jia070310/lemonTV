package top.yogiczy.mytv.data.repositories.iptv

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import top.yogiczy.mytv.data.entities.IptvGroupList
import top.yogiczy.mytv.data.utils.Constants
import top.yogiczy.mytv.ui.utils.SP
import top.yogiczy.mytv.utils.Logger

/**
 * 后台静默探测直播源并重新融合。
 * 默认约每 6 小时一次（一天约 4 次），应用在前台时由协程驱动。
 */
object IptvSourceMergeScheduler {
    private val log = Logger.create(javaClass.simpleName)
    private val mutex = Mutex()
    private var loopJob: Job? = null
    private var runningProbe: Job? = null

    /** 轮询是否到期的间隔（比探测周期短即可） */
    private const val TICK_MS = 30L * 60L * 1000L

    fun start(
        scope: CoroutineScope,
        onMerged: suspend (IptvGroupList) -> Unit,
    ) {
        loopJob?.cancel()
        loopJob = scope.launch(Dispatchers.IO) {
            // 启动后稍等，避免和首次加载抢带宽
            delay(15_000L)
            while (isActive) {
                if (SP.iptvSourceMergeEnable && IptvSourceProbe.isProbeDue()) {
                    runSilentProbe(scope, onMerged, force = true)
                }
                delay(TICK_MS)
            }
        }
        log.i(
            "多源融合调度已启动，探测间隔=" +
                "${Constants.IPTV_SOURCE_MERGE_PROBE_INTERVAL / 3_600_000L} 小时",
        )
    }

    fun stop() {
        loopJob?.cancel()
        loopJob = null
        runningProbe?.cancel()
        runningProbe = null
    }

    /**
     * 立即触发一次静默探测+融合（设置开关打开、手动刷新等场景）。
     */
    fun triggerNow(
        scope: CoroutineScope,
        onMerged: suspend (IptvGroupList) -> Unit,
        force: Boolean = true,
    ) {
        if (!SP.iptvSourceMergeEnable) return
        runSilentProbe(scope, onMerged, force = force)
    }

    private fun runSilentProbe(
        scope: CoroutineScope,
        onMerged: suspend (IptvGroupList) -> Unit,
        force: Boolean,
    ) {
        if (runningProbe?.isActive == true) {
            log.d("已有静默探测在进行，跳过")
            return
        }
        runningProbe = scope.launch(Dispatchers.IO) {
            mutex.withLock {
                try {
                    if (!SP.iptvSourceMergeEnable) return@withLock
                    if (!force && !IptvSourceProbe.isProbeDue()) return@withLock

                    log.i("开始后台静默探测并重新融合")
                    val repository = IptvRepository()
                    val merged = repository.getMergedIptvGroupList(
                        preferredUrl = SP.iptvSourceUrl,
                        cacheTime = SP.iptvSourceCacheTime,
                        simplify = SP.iptvSourceSimplify,
                        forceRefresh = true,
                        reprobe = true,
                    )
                    onMerged(merged)
                    log.i("后台静默融合完成")
                } catch (ex: Exception) {
                    log.w("后台静默融合失败: ${ex.message}")
                }
            }
        }
    }
}

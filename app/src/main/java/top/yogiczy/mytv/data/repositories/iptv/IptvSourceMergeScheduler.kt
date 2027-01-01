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
import java.util.concurrent.atomic.AtomicLong

/**
 * 后台静默探测直播源并重新融合。
 *
 * - 周期性刷新：约每 6 小时，跳过冷却期内的失败源
 * - 空闲恢复：用户一段时间不操作后，逐个慢测之前不可用的源，恢复后融合进可播放线路
 */
object IptvSourceMergeScheduler {
    private val log = Logger.create(javaClass.simpleName)
    private val mutex = Mutex()
    private var loopJob: Job? = null
    private var runningProbe: Job? = null
    private val lastUserActiveAt = AtomicLong(System.currentTimeMillis())
    private val lastIdleRecoverAt = AtomicLong(0L)

    /** 轮询是否到期 / 是否空闲的间隔 */
    private const val TICK_MS = 15L * 1000L

    /** 记录用户操作，空闲静默重测会避让 */
    fun markUserActive(now: Long = System.currentTimeMillis()) {
        lastUserActiveAt.set(now)
    }

    fun isUserIdle(now: Long = System.currentTimeMillis()): Boolean {
        return now - lastUserActiveAt.get() >= Constants.IPTV_SOURCE_IDLE_THRESHOLD
    }

    fun start(
        scope: CoroutineScope,
        onMerged: suspend (IptvGroupList) -> Unit,
    ) {
        loopJob?.cancel()
        markUserActive()
        loopJob = scope.launch(Dispatchers.IO) {
            // 启动后稍等，避免和首次加载抢带宽
            delay(15_000L)
            while (isActive) {
                if (SP.iptvSourceMergeEnable) {
                    if (IptvSourceProbe.isProbeDue()) {
                        runSilentProbe(scope, onMerged, force = true, includeCooldownFailures = false)
                    } else if (isUserIdle()) {
                        maybeRecoverOneUnavailable(scope, onMerged)
                    }
                }
                delay(TICK_MS)
            }
        }
        log.i(
            "多源融合调度已启动，周期探测=" +
                "${Constants.IPTV_SOURCE_MERGE_PROBE_INTERVAL / 3_600_000L} 小时，" +
                "失败冷却=${Constants.IPTV_SOURCE_FAIL_COOLDOWN / 60_000L} 分钟，" +
                "空闲重测间隔=${Constants.IPTV_SOURCE_IDLE_REPROBE_GAP / 1000L} 秒",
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
        includeCooldownFailures: Boolean = false,
    ) {
        if (!SP.iptvSourceMergeEnable) return
        runSilentProbe(
            scope,
            onMerged,
            force = force,
            includeCooldownFailures = includeCooldownFailures,
        )
    }

    private fun maybeRecoverOneUnavailable(
        scope: CoroutineScope,
        onMerged: suspend (IptvGroupList) -> Unit,
    ) {
        val now = System.currentTimeMillis()
        if (now - lastIdleRecoverAt.get() < Constants.IPTV_SOURCE_IDLE_REPROBE_GAP) return
        if (runningProbe?.isActive == true) return

        val candidates = IptvSourceProbe.unavailableSources()
        if (candidates.isEmpty()) return

        // 冷却未到期的先跳过，只挑到期或从未成功的
        val target = candidates.firstOrNull { !IptvSourceProbe.isInFailCooldown(it, now) }
            ?: return

        lastIdleRecoverAt.set(now)
        runningProbe = scope.launch(Dispatchers.IO) {
            mutex.withLock {
                try {
                    if (!SP.iptvSourceMergeEnable) return@withLock
                    if (!isUserIdle()) {
                        log.d("用户恢复操作，取消本轮空闲重测")
                        return@withLock
                    }

                    log.i("空闲静默重测不可用源: $target")
                    val repository = IptvRepository()
                    val result = IptvSourceProbe.probeAndMergeOne(target, repository)
                    if (!result.available) {
                        log.i("空闲重测仍不可用: $target")
                        return@withLock
                    }

                    log.i("空闲重测恢复可用: $target ${result.latencyMs}ms，重新融合")
                    val merged = repository.getMergedIptvGroupList(
                        preferredUrl = SP.iptvSourceUrl,
                        cacheTime = SP.iptvSourceCacheTime,
                        simplify = SP.iptvSourceSimplify,
                        forceRefresh = false,
                        reprobe = false,
                    )
                    onMerged(merged)
                    log.i("空闲融合完成，已并入恢复源")
                } catch (ex: Exception) {
                    log.w("空闲静默恢复失败: ${ex.message}")
                }
            }
        }
    }

    private fun runSilentProbe(
        scope: CoroutineScope,
        onMerged: suspend (IptvGroupList) -> Unit,
        force: Boolean,
        includeCooldownFailures: Boolean,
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

                    log.i(
                        "开始后台静默探测并重新融合" +
                            if (includeCooldownFailures) "（含冷却失败源）" else "（跳过冷却失败源）",
                    )
                    val repository = IptvRepository()
                    val merged = repository.getMergedIptvGroupList(
                        preferredUrl = SP.iptvSourceUrl,
                        cacheTime = SP.iptvSourceCacheTime,
                        simplify = SP.iptvSourceSimplify,
                        forceRefresh = true,
                        reprobe = true,
                        includeCooldownFailures = includeCooldownFailures,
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

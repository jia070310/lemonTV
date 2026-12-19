package top.yogiczy.mytv.ui.utils

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import top.yogiczy.mytv.data.utils.Constants
import top.yogiczy.mytv.utils.Logger

/**
 * 加速器自动测速：并行探测候选列表，选用最快可用的。
 */
object GithubProxyAutoSelector {
    private val log = Logger.create(javaClass.simpleName)
    private val mutex = Mutex()

    data class SelectResult(
        val best: GithubProxyTester.Result?,
        val switched: Boolean,
        val results: List<GithubProxyTester.Result>,
    )

    fun isDue(now: Long = System.currentTimeMillis()): Boolean {
        val last = SP.githubProxyLastAutoSelectAt
        if (last <= 0L) return true
        return now - last >= Constants.GITHUB_PROXY_AUTO_SELECT_INTERVAL
    }

    /**
     * @param force 忽略冷却时间，立即测速（更新失败等场景）
     * @param apply 是否自动写入并迁移当前加速器
     */
    suspend fun ensureBestProxy(
        force: Boolean = false,
        apply: Boolean = true,
    ): SelectResult = mutex.withLock {
        if (!SP.githubProxyEnabled) {
            log.d("加速器已关闭，跳过自动测速")
            return@withLock SelectResult(best = null, switched = false, results = emptyList())
        }
        if (!force && !SP.githubProxyAutoSelectEnable) {
            log.d("自动测速已关闭，跳过")
            return@withLock SelectResult(best = null, switched = false, results = emptyList())
        }
        if (!force && !isDue()) {
            log.d("加速器测速未到期，跳过")
            return@withLock SelectResult(best = null, switched = false, results = emptyList())
        }

        val candidates = SP.getGithubProxyList()
        log.i("开始自动测速加速器，候选 ${candidates.size} 个")
        val results = GithubProxyTester.testProxies(candidates)
        val best = results.firstOrNull { it.ok }
        SP.githubProxyLastAutoSelectAt = System.currentTimeMillis()

        if (best == null) {
            log.w("加速器自动测速：全部不可用")
            return@withLock SelectResult(best = null, switched = false, results = results)
        }

        var switched = false
        if (apply) {
            val current = Constants.normalizeGithubProxy(SP.githubProxy)
            val target = Constants.normalizeGithubProxy(best.proxy)
            if (current != target) {
                log.i("自动切换加速器: $current -> $target (${best.ms}ms)")
                SP.rewriteGithubProxyUrls(target)
                switched = true
            } else {
                SP.rememberGithubProxy(target)
                log.i("当前加速器已是最优: $target (${best.ms}ms)")
            }
        }
        SelectResult(best = best, switched = switched, results = results)
    }
}

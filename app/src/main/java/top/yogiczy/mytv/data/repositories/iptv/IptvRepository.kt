package top.yogiczy.mytv.data.repositories.iptv

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import top.yogiczy.mytv.AppGlobal
import top.yogiczy.mytv.data.entities.Iptv
import top.yogiczy.mytv.data.entities.IptvGroup
import top.yogiczy.mytv.data.entities.IptvGroupList
import top.yogiczy.mytv.data.entities.IptvList
import top.yogiczy.mytv.data.repositories.FileCacheRepository
import top.yogiczy.mytv.data.repositories.iptv.parser.DefaultIptvParser
import top.yogiczy.mytv.data.repositories.iptv.parser.IptvParser
import top.yogiczy.mytv.data.repositories.iptv.parser.M3uIptvParser
import top.yogiczy.mytv.data.repositories.iptv.parser.TvboxIptvParser
import top.yogiczy.mytv.data.utils.Constants
import top.yogiczy.mytv.ui.utils.SP
import top.yogiczy.mytv.utils.Logger

/**
 * 直播源获取
 */
class IptvRepository : FileCacheRepository("iptv.txt") {
    private val log = Logger.create(javaClass.simpleName)

    // 从直播源文件中提取的元数据
    // 支持多个 EPG 地址
    var extractedEpgUrls: List<String> = emptyList()
        private set
    var extractedUserAgent: String? = null
        private set
    // 从 #EXT-X-APP 提取的 APP 名称，用于读取 EPG 时作为 User-Agent
    var extractedAppName: String? = null
        private set

    /**
     * 仅探测源是否可拉取且为合法列表（不写入主缓存）。
     */
    suspend fun probeSource(sourceUrl: String) = withContext(Dispatchers.IO) {
        val content = fetchSource(sourceUrl, forceRefresh = true)
        validatePlaylistContent(content)
        // 顺便校验能否被解析器认领（每次新建，避免并行探测互相污染）
        val parser = newParsers().firstOrNull { it.isSupport(sourceUrl, content) }
        if (parser == null || parser is DefaultIptvParser) {
            throw IptvSourceLoadException(IptvSourceFailKind.Empty, "直播源文件没有频道")
        }
    }

    private fun newParsers(): List<IptvParser> = listOf(
        M3uIptvParser(),
        TvboxIptvParser(),
        DefaultIptvParser(),
    )

    /**
     * 获取远程直播源数据
     * @param forceRefresh 是否强制刷新（绕过 HTTP 缓存）
     */
    private suspend fun fetchSource(sourceUrl: String, forceRefresh: Boolean = false) =
        withContext(Dispatchers.IO) {
            val candidates = Constants.iptvSourceFallbackUrls(
                sourceUrl,
                SP.githubProxy,
                rewriteProxy = SP.githubProxyEnabled,
            )
            log.d("获取远程直播源: $sourceUrl, 候选=${candidates.size}, 强制刷新: $forceRefresh")

            // 超时要短：加速器挂起时尽快切到备用镜像，避免闪屏卡近一分钟
            val clientBuilder = OkHttpClient.Builder()
                .connectTimeout(5, java.util.concurrent.TimeUnit.SECONDS)
                .readTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
                .writeTimeout(5, java.util.concurrent.TimeUnit.SECONDS)
                .callTimeout(12, java.util.concurrent.TimeUnit.SECONDS)
                .retryOnConnectionFailure(true)
            val client = if (forceRefresh) {
                clientBuilder.cache(null).build()
            } else {
                clientBuilder.build()
            }

            var lastError: Exception? = null
            val failKinds = mutableListOf<IptvSourceFailKind>()
            for (candidate in candidates) {
                try {
                    val content = downloadSource(client, candidate, forceRefresh)
                    validatePlaylistContent(content)
                    log.i("下载完成($candidate)，内容长度: ${content.length} 字符，行数: ${content.lines().size}")
                    return@withContext content
                } catch (ex: Exception) {
                    lastError = ex
                    val kind = ex.iptvFailKind()
                    failKinds += kind
                    log.w("候选源失败: $candidate -> ${ex.message}")
                    // 已拉到正文但判定为源文件错误：不要再试其它镜像
                    if (kind == IptvSourceFailKind.Empty) {
                        throw if (ex is IptvSourceLoadException) {
                            ex
                        } else {
                            IptvSourceLoadException(kind, "源文件错误", ex)
                        }
                    }
                }
            }

            log.e("获取远程直播源失败", lastError)
            val kind = when {
                failKinds.any { it == IptvSourceFailKind.Empty } -> IptvSourceFailKind.Empty
                failKinds.isNotEmpty() && failKinds.all { it == IptvSourceFailKind.Timeout } ->
                    IptvSourceFailKind.Timeout
                else -> IptvSourceFailKind.FetchFailed
            }
            val hint = when (kind) {
                IptvSourceFailKind.Timeout -> "源链接连接超时"
                IptvSourceFailKind.Empty -> "源文件错误"
                else -> if (candidates.any { Constants.usesGithubProxy(it, SP.githubProxy) }) {
                    "获取远程直播源失败，加速器可能不可用，请在后台设置修改加速器"
                } else {
                    "获取远程直播源失败，请检查网络连接"
                }
            }
            throw IptvSourceLoadException(kind, hint, lastError)
        }

    private fun downloadSource(
        client: OkHttpClient,
        sourceUrl: String,
        forceRefresh: Boolean,
    ): String {
        // 强制刷新时加时间戳，尽量绕过加速器/CDN 对 raw 的旧缓存
        val requestUrl = if (forceRefresh) {
            val sep = if (sourceUrl.contains("?")) "&" else "?"
            "$sourceUrl${sep}_t=${System.currentTimeMillis()}"
        } else {
            sourceUrl
        }
        val requestBuilder = Request.Builder().url(requestUrl)

        val host = try {
            Uri.parse(sourceUrl).host ?: ""
        } catch (_: Exception) {
            ""
        }
        if (host.contains("aptv.app")) {
            requestBuilder
                .header("User-Agent", Constants.VIDEO_PLAYER_USER_AGENT_APTV)
                .header("X-App-Name", Constants.VIDEO_PLAYER_USER_AGENT_APTV)
        } else {
            // 部分 GitHub 加速器对 OkHttp 默认 UA 限速/失败
            requestBuilder.header(
                "User-Agent",
                "Mozilla/5.0 (Linux; Android 10; TV) AppleWebKit/537.36 " +
                    "(KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36",
            )
        }

        if (forceRefresh) {
            requestBuilder
                .cacheControl(
                    okhttp3.CacheControl.Builder()
                        .noCache()
                        .noStore()
                        .build()
                )
                .addHeader("Pragma", "no-cache")
                .addHeader("Cache-Control", "no-cache, no-store, must-revalidate")
        }

        client.newCall(requestBuilder.build()).execute().use { response ->
            if (!response.isSuccessful) {
                throw Exception("获取远程直播源失败: ${response.code}")
            }
            return response.body?.string().orEmpty()
        }
    }

    /**
     * 简化规则
     */
    private fun simplifyTest(group: IptvGroup, iptv: Iptv): Boolean {
        return iptv.name.lowercase().startsWith("cctv") || iptv.name.endsWith("卫视")
    }

    /**
     * 校验拉取到的正文。
     * - 空内容 / 纯数字等垃圾：Empty（不要再试 CDN 旧镜像）
     * - 加速器返回的 HTML 错误页：FetchFailed（允许继续试备用地址）
     */
    private fun validatePlaylistContent(content: String) {
        val trimmed = content.trim()
        if (trimmed.isBlank() || trimmed.length < 16) {
            throw IptvSourceLoadException(IptvSourceFailKind.Empty, "直播源文件没有频道")
        }
        if (trimmed.startsWith("<") ||
            trimmed.contains("<html", ignoreCase = true) ||
            trimmed.contains("<!doctype", ignoreCase = true)
        ) {
            throw IptvSourceLoadException(IptvSourceFailKind.FetchFailed, "直播源返回了错误页面")
        }
        val looksLikeM3u = trimmed.startsWith("#EXTM3U") || trimmed.contains("#EXTINF")
        val looksLikeTvbox = trimmed.contains("#genre#")
        if (!looksLikeM3u && !looksLikeTvbox) {
            throw IptvSourceLoadException(IptvSourceFailKind.Empty, "直播源文件没有频道")
        }
    }

    /**
     * 获取直播源分组列表。
     * 开启多源融合时，会拉取所有可用源并按频道名合并为多线路。
     *
     * @param includeCooldownFailures 手动刷新等场景为 true，会重测冷却期内的失败源；
     * 播放中自动融合默认为 false，失败源短时跳过、排到后面由空闲任务恢复。
     */
    suspend fun getIptvGroupList(
        sourceUrl: String,
        cacheTime: Long,
        simplify: Boolean = false,
        forceRefresh: Boolean = false,
        includeCooldownFailures: Boolean = false,
    ): IptvGroupList {
        return if (SP.iptvSourceMergeEnable) {
            getMergedIptvGroupList(
                preferredUrl = sourceUrl,
                cacheTime = cacheTime,
                simplify = simplify,
                forceRefresh = forceRefresh,
                includeCooldownFailures = includeCooldownFailures,
            )
        } else {
            getSingleIptvGroupList(
                sourceUrl = sourceUrl,
                cacheTime = cacheTime,
                simplify = simplify,
                forceRefresh = forceRefresh,
                useLegacyCache = true,
            )
        }
    }

    /**
     * 多直播源融合：先静默探测可用性，再按延迟合并同名频道线路。
     */
    suspend fun getMergedIptvGroupList(
        preferredUrl: String,
        cacheTime: Long,
        simplify: Boolean = false,
        forceRefresh: Boolean = false,
        reprobe: Boolean = forceRefresh || IptvSourceProbe.isProbeDue(),
        includeCooldownFailures: Boolean = false,
    ): IptvGroupList {
        val allSources = SP.getIptvSourceList()
        if (allSources.isEmpty()) {
            throw IptvSourceLoadException(IptvSourceFailKind.Empty, "没有可融合的直播源")
        }

        val availableUrls = if (reprobe) {
            log.i(
                "开始静默探测 ${allSources.size} 个直播源" +
                    if (includeCooldownFailures) "（含冷却失败源）" else "（跳过冷却失败源）",
            )
            var urls = IptvSourceProbe.probeAll(
                urls = allSources,
                repository = this,
                includeCooldownFailures = includeCooldownFailures,
                replaceAvailable = true,
            ).filter { it.available }.map { it.url }
            // 跳过冷却后若一个都没有，回退重测冷却源，避免完全播不了
            if (urls.isEmpty() && !includeCooldownFailures) {
                log.w("跳过冷却后无可用源，回退重测全部直播源")
                urls = IptvSourceProbe.probeAll(
                    urls = allSources,
                    repository = this,
                    includeCooldownFailures = true,
                    replaceAvailable = true,
                ).filter { it.available }.map { it.url }
            }
            urls
        } else {
            val cached = SP.iptvSourceAvailableList
            if (cached.isNotEmpty()) {
                cached.filter { it in allSources }
            } else {
                // 尚无探测结果时做一次探测
                IptvSourceProbe.probeAll(
                    urls = allSources,
                    repository = this,
                    includeCooldownFailures = includeCooldownFailures,
                    replaceAvailable = true,
                ).filter { it.available }.map { it.url }
            }
        }

        if (availableUrls.isEmpty()) {
            throw IptvSourceLoadException(
                IptvSourceFailKind.FetchFailed,
                "所有直播源均不可用，请检查网络或更换源",
            )
        }

        // 可播放线路按源延迟升序；未知延迟的源靠后
        val ordered = IptvSourceProbe.orderUrlsByLatency(availableUrls)

        log.i(
            "多源融合：可用 ${ordered.size}/${allSources.size}，按延迟排序" +
                ordered.take(3).joinToString(prefix = "，前序=") {
                    "$it(${SP.iptvSourceLatencyMs(it)}ms)"
                },
        )

        data class ParsedSource(
            val url: String,
            val groupList: IptvGroupList,
            val epgUrls: List<String>,
            val userAgent: String?,
            val appName: String?,
            val latencyMs: Long,
        )

        val parsed = coroutineScope {
            ordered.map { url ->
                async {
                    val started = System.currentTimeMillis()
                    try {
                        val result = loadAndParseSource(
                            sourceUrl = url,
                            cacheTime = cacheTime,
                            forceRefresh = forceRefresh,
                            useLegacyCache = false,
                        )
                        val ms = (System.currentTimeMillis() - started).coerceAtLeast(0L)
                        val known = SP.iptvSourceLatencyMs(url)
                        val latency = if (known >= 0) known else ms
                        IptvSourceProbe.rememberSuccess(url, latency)
                        ParsedSource(
                            url = url,
                            groupList = result.groupList,
                            epgUrls = result.epgUrls,
                            userAgent = result.userAgent,
                            appName = result.appName,
                            latencyMs = latency,
                        )
                    } catch (ex: Exception) {
                        log.w("融合时跳过不可用源: $url -> ${ex.message}")
                        IptvSourceProbe.rememberFailure(url, ex.iptvFailKind())
                        null
                    }
                }
            }.awaitAll().filterNotNull()
        }

        if (parsed.isEmpty()) {
            throw IptvSourceLoadException(
                IptvSourceFailKind.FetchFailed,
                "所有直播源均不可用，请检查网络或更换源",
            )
        }

        // 解析成功后再按实测延迟排一次，保证线路顺序稳定
        val orderedParsed = parsed.sortedWith(
            compareBy<ParsedSource> { if (it.latencyMs >= 0) it.latencyMs else Long.MAX_VALUE }
                .thenBy { it.url != preferredUrl.trim() },
        )
        SP.iptvSourceAvailableList = orderedParsed.map { it.url }.toSet()

        // 元数据取延迟最低的源
        val primary = orderedParsed.first()
        extractedEpgUrls = primary.epgUrls
        extractedUserAgent = primary.userAgent
        extractedAppName = primary.appName

        var merged = IptvSourceMerger.merge(orderedParsed.map { it.groupList })
        if (simplify) {
            merged = applySimplify(merged)
        }

        val playable = merged.flatMap { it.iptvList }.filter { it.urlList.isNotEmpty() }
        val multiLine = playable.count { it.urlList.size > 1 }
        log.i(
            "多源融合完成：${merged.size} 个分组，${playable.size} 个频道，" +
                "其中 $multiLine 个频道含多线路；线路已按源延迟排序",
        )
        if (playable.isEmpty()) {
            throw IptvSourceLoadException(IptvSourceFailKind.Empty, "融合后没有可播放频道")
        }
        return merged
    }

    private suspend fun getSingleIptvGroupList(
        sourceUrl: String,
        cacheTime: Long,
        simplify: Boolean,
        forceRefresh: Boolean,
        useLegacyCache: Boolean,
    ): IptvGroupList {
        try {
            val result = loadAndParseSource(
                sourceUrl = sourceUrl,
                cacheTime = cacheTime,
                forceRefresh = forceRefresh,
                useLegacyCache = useLegacyCache,
            )
            extractedEpgUrls = result.epgUrls
            extractedUserAgent = result.userAgent
            extractedAppName = result.appName

            var groupList = result.groupList
            if (simplify) {
                groupList = applySimplify(groupList)
            }

            val playableChannels = groupList.flatMap { it.iptvList }.filter { it.urlList.isNotEmpty() }
            log.i("解析直播源完成：${groupList.size}个分组，${playableChannels.size}个可播放频道")
            if (playableChannels.isEmpty()) {
                throw IptvSourceLoadException(IptvSourceFailKind.Empty, "直播源文件没有频道")
            }
            return groupList
        } catch (ex: IptvSourceLoadException) {
            log.e("获取直播源失败: ${ex.kind}", ex)
            throw ex
        } catch (ex: Exception) {
            log.e("获取直播源失败", ex)
            throw IptvSourceLoadException(ex.iptvFailKind(), ex.message ?: "获取直播源失败", ex)
        }
    }

    private data class ParsedResult(
        val groupList: IptvGroupList,
        val epgUrls: List<String>,
        val userAgent: String?,
        val appName: String?,
    )

    private suspend fun loadAndParseSource(
        sourceUrl: String,
        cacheTime: Long,
        forceRefresh: Boolean,
        useLegacyCache: Boolean,
    ): ParsedResult {
        val sourceData = if (useLegacyCache) {
            loadWithLegacyCache(sourceUrl, cacheTime, forceRefresh)
        } else {
            val cache = IptvSourceCache(sourceUrl)
            if (forceRefresh) {
                cache.refreshNow { fetchSource(sourceUrl, forceRefresh = true) }
            } else {
                cache.readOrRefresh(cacheTime) {
                    fetchSource(sourceUrl, forceRefresh = false)
                }.also { cached ->
                    try {
                        validatePlaylistContent(cached)
                    } catch (ex: IptvSourceLoadException) {
                        if (ex.kind == IptvSourceFailKind.Empty) {
                            log.w("分源缓存不是可用 m3u，清除后重新拉取: $sourceUrl")
                            cache.clearCache()
                            return@loadAndParseSource loadAndParseSource(
                                sourceUrl = sourceUrl,
                                cacheTime = cacheTime,
                                forceRefresh = true,
                                useLegacyCache = false,
                            )
                        }
                        throw ex
                    }
                }
            }
        }

        validatePlaylistContent(sourceData)

        // 每次新建解析器，支持多源并行加载时互不干扰
        val parser = newParsers().firstOrNull { it.isSupport(sourceUrl, sourceData) }
            ?: throw IptvSourceLoadException(IptvSourceFailKind.Empty, "直播源文件没有频道")
        if (parser is DefaultIptvParser) {
            throw IptvSourceLoadException(IptvSourceFailKind.Empty, "直播源文件没有频道")
        }
        val groupList = parser.parse(sourceData)

        var epgUrls: List<String> = emptyList()
        var userAgent: String? = null
        var appName: String? = null
        if (parser is M3uIptvParser) {
            epgUrls = parser.extractedEpgUrls
            userAgent = parser.extractedUserAgent
            appName = parser.extractedAppName
            if (epgUrls.isNotEmpty()) {
                log.i("从直播源中提取到 ${epgUrls.size} 个 EPG 地址: ${epgUrls.joinToString(", ")}")
            }
            if (userAgent != null) {
                log.i("从直播源中提取到 User-Agent: $userAgent")
            }
            if (appName != null) {
                log.i("从直播源中提取到 APP 名称 (#EXT-X-APP): $appName")
            }
        }

        val playableChannels = groupList.flatMap { it.iptvList }.filter { it.urlList.isNotEmpty() }
        if (playableChannels.isEmpty()) {
            throw IptvSourceLoadException(IptvSourceFailKind.Empty, "直播源文件没有频道")
        }

        return ParsedResult(groupList, epgUrls, userAgent, appName)
    }

    private suspend fun loadWithLegacyCache(
        sourceUrl: String,
        cacheTime: Long,
        forceRefresh: Boolean,
    ): String {
        return if (forceRefresh) {
            log.i("强制刷新直播源：$sourceUrl")
            forceRefresh { fetchSource(sourceUrl, forceRefresh = true) }
        } else {
            getOrRefresh(cacheTime) {
                fetchSource(sourceUrl, forceRefresh = false)
            }.also { cached ->
                try {
                    validatePlaylistContent(cached)
                } catch (ex: IptvSourceLoadException) {
                    if (ex.kind == IptvSourceFailKind.Empty) {
                        log.w("本地缓存不是可用 m3u，清除后重新拉取")
                        clearCache()
                        return forceRefresh { fetchSource(sourceUrl, forceRefresh = true) }
                    }
                    throw ex
                }
            }
        }
    }

    private fun applySimplify(groupList: IptvGroupList): IptvGroupList {
        return IptvGroupList(groupList.map { group ->
            IptvGroup(
                name = group.name,
                iptvList = IptvList(group.iptvList.filter { iptv ->
                    simplifyTest(group, iptv)
                }),
            )
        }.filter { it.iptvList.isNotEmpty() })
    }

    /**
     * 清除主缓存 + 各分源缓存
     */
    fun clearAllCaches() {
        clearCache()
        try {
            val dir = AppGlobal.cacheDir
            dir.listFiles()
                ?.filter { it.isFile && it.name.startsWith("iptv_") && it.name.endsWith(".txt") }
                ?.forEach { file ->
                    if (file.delete()) {
                        log.i("已删除分源缓存: ${file.name}")
                    }
                }
        } catch (ex: Exception) {
            log.e("清除分源缓存失败", ex)
        }
    }
}

package top.yogiczy.mytv.data.utils

/**
 * 常量
 */
object Constants {
    /**
     * 应用 标题
     */
    const val APP_TITLE = "柠檬直播"

    /**
     * 应用 代码仓库
     */
    const val APP_REPO = "https://github.com/jia070310/lemonTV"

    /**
     * IPTV源地址（默认直播源，走默认 GitHub 加速器）
     */
    val IPTV_SOURCE_URL: String
        get() = withGithubProxy(
            "https://raw.githubusercontent.com/jia070310/lemonTV/main/iptv-fe.m3u",
            GITHUB_PROXY,
        )

    /**
     * 默认IPTV源列表（用于快速切换；含加速器地址的项会随自定义加速器迁移）
     */
    val IPTV_SOURCE_DEFAULT_LIST: List<String>
        get() = listOf(
            IPTV_SOURCE_URL,
            withGithubProxy(
                "https://raw.githubusercontent.com/ioptu/migu-video/main/migu.m3u",
                GITHUB_PROXY,
            ),
        )

    /**
     * 推荐加速器列表（应用内 / 后台均可切换；启动时会并行测速并选用最快可用）
     * 列表会随公共服务可用性变化，失效项由测速自动跳过。
     */
    val GITHUB_PROXY_CANDIDATES = listOf(
        "https://gh-proxy.com/",
        "https://ghproxy.net/",
        "https://ghfast.top/",
        "https://gh-proxy.org/",
        "https://hk.gh-proxy.org/",
        "https://ghproxy.imciel.com/",
        "https://fastgit.cc/",
        "https://github.ednovas.xyz/",
        "https://tvv.tw/",
        "https://ghproxy.link/",
        "https://gh.llkk.cc/",
        "https://gh.ddlc.top/",
    )

    /** 已知的 GitHub 加速域前缀（含历史失效域），用于统一迁移到当前加速器 */
    val KNOWN_GITHUB_PROXY_PREFIXES = listOf(
        "https://gh-proxy.com/",
        "http://gh-proxy.com/",
        "https://ghproxy.net/",
        "http://ghproxy.net/",
        "https://ghfast.top/",
        "http://ghfast.top/",
        "https://gh-proxy.org/",
        "http://gh-proxy.org/",
        "https://hk.gh-proxy.org/",
        "http://hk.gh-proxy.org/",
        "https://ghproxy.imciel.com/",
        "http://ghproxy.imciel.com/",
        "https://fastgit.cc/",
        "http://fastgit.cc/",
        "https://github.ednovas.xyz/",
        "http://github.ednovas.xyz/",
        "https://tvv.tw/",
        "http://tvv.tw/",
        "https://ghproxy.link/",
        "http://ghproxy.link/",
        "https://gh.llkk.cc/",
        "http://gh.llkk.cc/",
        "https://mirror.ghproxy.com/",
        "http://mirror.ghproxy.com/",
        "https://ghproxy.com/",
        "http://ghproxy.com/",
        "https://gh.ddlc.top/",
        "http://gh.ddlc.top/",
        "https://gitclone.com/",
        "http://gitclone.com/",
        "https://github.moeyy.xyz/",
        "http://github.moeyy.xyz/",
        "https://hub.gitmirror.com/",
        "http://hub.gitmirror.com/",
    )

    /**
     * 加速器自动测速间隔（毫秒）。默认 6 小时，约一天 4 次。
     */
    const val GITHUB_PROXY_AUTO_SELECT_INTERVAL = 1000L * 60 * 60 * 6

    /** 测速用的小文件（raw） */
    const val GITHUB_PROXY_TEST_RAW_URL =
        "https://raw.githubusercontent.com/jia070310/lemonTV/main/versions.json"

    /**
     * 规范化加速器地址（保证以 http(s) 开头并以 / 结尾）
     */
    fun normalizeGithubProxy(proxy: String): String {
        var out = proxy.trim()
        if (out.isBlank()) return GITHUB_PROXY
        if (!out.startsWith("http://") && !out.startsWith("https://")) {
            out = "https://$out"
        }
        if (!out.endsWith("/")) out += "/"
        return out
    }

    /**
     * 将 URL 中的旧/其它 GitHub 加速域替换为指定加速器
     * @param previousProxy 额外替换的上一次自定义加速器前缀
     */
    fun migrateGithubProxyUrl(
        url: String,
        proxy: String = GITHUB_PROXY,
        previousProxy: String? = null,
    ): String {
        val target = normalizeGithubProxy(proxy)
        var out = url.trim()
        val replaceList = buildList {
            addAll(KNOWN_GITHUB_PROXY_PREFIXES)
            if (!previousProxy.isNullOrBlank()) add(normalizeGithubProxy(previousProxy))
        }.distinctBy { it.lowercase() }
        for (old in replaceList) {
            if (old.equals(target, ignoreCase = true)) continue
            out = out.replace(old, target, ignoreCase = true)
        }
        return out
    }

    /**
     * 给 GitHub 原始地址加上加速器前缀（已带加速器则迁移到指定加速器）
     */
    fun withGithubProxy(rawUrl: String, proxy: String = GITHUB_PROXY): String {
        val target = normalizeGithubProxy(proxy)
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return trimmed
        if (KNOWN_GITHUB_PROXY_PREFIXES.any { trimmed.startsWith(it, ignoreCase = true) }
            || trimmed.startsWith(target, ignoreCase = true)
        ) {
            return migrateGithubProxyUrl(trimmed, target)
        }
        return target + trimmed.removePrefix("/")
    }

    /**
     * 判断 URL 是否走了 GitHub 加速器
     */
    fun usesGithubProxy(url: String, proxy: String = GITHUB_PROXY): Boolean {
        val target = normalizeGithubProxy(proxy)
        if (url.startsWith(target, ignoreCase = true)) return true
        return KNOWN_GITHUB_PROXY_PREFIXES.any { url.startsWith(it, ignoreCase = true) }
    }

    /**
     * 同一直播源的拉取地址。
     * 不再使用 jsDelivr 等 CDN 镜像：镜像常缓存旧内容，源文件已改成无效数据时
     * 仍会拉到旧 m3u，表现为「删掉重装还能播」。
     * 只拉用户选中的这一条（可选加速器改写），失败就按换源逻辑处理。
     */
    fun iptvSourceFallbackUrls(
        sourceUrl: String,
        proxy: String = GITHUB_PROXY,
        rewriteProxy: Boolean = true,
    ): List<String> {
        val u = if (rewriteProxy) migrateGithubProxyUrl(sourceUrl, proxy) else sourceUrl.trim()
        return listOf(u).filter { it.isNotBlank() }.distinct()
    }

    /**
     * IPTV源缓存时间（毫秒）
     */
    const val IPTV_SOURCE_CACHE_TIME = 1000 * 60 * 60 * 24L // 24小时

    /**
     * 多源融合：静默探测直播源可用性的间隔（毫秒）。
     * 默认 6 小时，约一天 4 次。
     */
    const val IPTV_SOURCE_MERGE_PROBE_INTERVAL = 1000L * 60 * 60 * 6

    /**
     * 多源融合：探测失败的源在热路径上跳过/后置的冷却时间（毫秒）。
     * 冷却期内播放/融合不再反复测这条源，改由空闲静默重测。
     */
    const val IPTV_SOURCE_FAIL_COOLDOWN = 1000L * 60 * 20

    /**
     * 多源融合：判定用户空闲的无操作时长（毫秒）。
     */
    const val IPTV_SOURCE_IDLE_THRESHOLD = 1000L * 90

    /**
     * 多源融合：空闲时逐个重测不可用源的间隔（毫秒），避免抢占播放带宽。
     */
    const val IPTV_SOURCE_IDLE_REPROBE_GAP = 1000L * 45

    /**
     * 节目单 XML 默认地址（GitHub raw，拉取时经应用内加速器）
     */
    const val EPG_XML_URL =
        "https://raw.githubusercontent.com/develop202/migu_video/refs/heads/main/playback.xml"

    /** 已失效的旧默认节目单，读取时自动迁移到 [EPG_XML_URL] */
    val EPG_XML_URL_LEGACY = setOf(
        "http://epg.51zmt.top:8000/e1.xml.gz",
        "https://epg.zsdc.eu.org/t.xml.gz",
    )

    /** 是否需要走 GitHub 加速器的节目单地址 */
    fun needsGithubProxyForEpg(url: String): Boolean {
        val u = url.trim()
        if (u.isBlank()) return false
        if (usesGithubProxy(u)) return true
        return u.contains("raw.githubusercontent.com", ignoreCase = true)
            || u.contains("://github.com/", ignoreCase = true)
            || u.contains("://api.github.com/", ignoreCase = true)
    }

    /**
     * 节目单刷新时间阈值（小时）
     */
    const val EPG_REFRESH_TIME_THRESHOLD = 2 // 不到2点不刷新

    /**
     * Git最新版本信息
     */
    const val GIT_RELEASE_LATEST_URL =
        "https://api.github.com/repos/jia070310/lemonTV/releases/latest"

    /**
     * GitHub 加速代理地址（默认可用值；启动测速后可能自动切换）
     */
    const val GITHUB_PROXY = "https://gh-proxy.com/"

    /**
     * HTTP请求重试次数
     */
    const val HTTP_RETRY_COUNT = 10L

    /**
     * HTTP请求重试间隔时间（毫秒）
     */
    const val HTTP_RETRY_INTERVAL = 3000L

    /**
     * 播放器 userAgent
     */
    const val VIDEO_PLAYER_USER_AGENT = "ExoPlayer"

    /**
     * APTV 专用 User-Agent
     * 业务规则：当解析/请求的链接域名包含 `aptv.app` 时使用该 UA。
     */
    const val VIDEO_PLAYER_USER_AGENT_APTV =
        "AptvPlayer/1.4.25 (iPhone; CPU iPhone OS 26.3.1 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Mobile/15E148"

    /**
     * 日志历史最大保留条数
     */
    const val LOG_HISTORY_MAX_SIZE = 50

    /**
     * 播放器加载超时
     */
    const val VIDEO_PLAYER_LOAD_TIMEOUT = 1000L * 15 // 15秒

    /**
     * 界面 超时未操作自动关闭界面
     */
    const val UI_SCREEN_AUTO_CLOSE_DELAY = 1000L * 15 // 15秒

    /**
     * 界面 时间显示前后范围
     */
    const val UI_TIME_SHOW_RANGE = 1000L * 30 // 前后30秒

    /**
     * 界面 临时面板界面显示时间
     */
    const val UI_TEMP_PANEL_SCREEN_SHOW_DURATION = 1500L // 1.5秒
}
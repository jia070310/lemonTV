package top.yogiczy.mytv.ui.utils

import android.content.Context
import android.content.SharedPreferences
import top.yogiczy.mytv.data.utils.Constants
import top.yogiczy.mytv.utils.Logger

/**
 * 应用配置存储
 */
object SP {
    private const val SP_NAME = "mytv"
    private const val SP_MODE = Context.MODE_PRIVATE
    private lateinit var sp: SharedPreferences

    fun getInstance(context: Context): SharedPreferences =
        context.getSharedPreferences(SP_NAME, SP_MODE)

    fun init(context: Context) {
        sp = getInstance(context)
    }

    enum class KEY {
        /** ==================== 应用 ==================== */
        /** 开机自启 */
        APP_BOOT_LAUNCH,

        /** 上一次最新版本 */
        APP_LAST_LATEST_VERSION,

        /** 设备显示类型 */
        APP_DEVICE_DISPLAY_TYPE,

        /** ==================== 调式 ==================== */
        /** 显示fps */
        DEBUG_SHOW_FPS,

        /** 播放器详细信息 */
        DEBUG_SHOW_VIDEO_PLAYER_METADATA,

        /** ==================== 直播源 ==================== */
        /** 上一次直播源序号 */
        IPTV_LAST_IPTV_IDX,

        /** 换台反转 */
        IPTV_CHANNEL_CHANGE_FLIP,

        /** 直播源精简 */
        IPTV_SOURCE_SIMPLIFY,

        /** 多直播源融合成多线路 */
        IPTV_SOURCE_MERGE_ENABLE,

        /** 多源融合最近一次静默探测时间 */
        IPTV_SOURCE_MERGE_LAST_PROBE_AT,

        /** 最近一次探测判定可用的直播源列表 */
        IPTV_SOURCE_AVAILABLE_LIST,

        /** 直播源探测延迟（毫秒） */
        IPTV_SOURCE_LATENCY_MAP,

        /** 直播源最近一次探测失败时间戳 */
        IPTV_SOURCE_LAST_FAIL_AT_MAP,

        /** 直播源url */
        IPTV_SOURCE_URL,

        /** 直播源缓存时间（毫秒） */
        IPTV_SOURCE_CACHE_TIME,

        /** 直播源可播放host列表 */
        IPTV_PLAYABLE_HOST_LIST,

        /** 直播源历史列表 */
        IPTV_SOURCE_URL_HISTORY_LIST,

        /** 已删除的直播源列表 */
        IPTV_SOURCE_DELETED_LIST,

        /** 直播源名称映射 */
        IPTV_SOURCE_NAME_MAP,

        /** 直播源最近一次失败原因 */
        IPTV_SOURCE_FAIL_REASON_MAP,

        /** 直播源默认源 */
        IPTV_SOURCE_DEFAULT_URL,

        /** GitHub 加速器地址 */
        GITHUB_PROXY,

        /** 是否用应用内加速器改写直播源地址 */
        GITHUB_PROXY_ENABLED,

        /** GitHub 加速器历史（含后台自定义） */
        GITHUB_PROXY_HISTORY_LIST,

        /** 加速器最近一次自动测速时间 */
        GITHUB_PROXY_LAST_AUTO_SELECT_AT,

        /** 启动时自动测速并选用最快加速器 */
        GITHUB_PROXY_AUTO_SELECT_ENABLE,

        /** 是否启用数字选台 */
        IPTV_CHANNEL_NO_SELECT_ENABLE,

        /** 是否启用直播源频道收藏 */
        IPTV_CHANNEL_FAVORITE_ENABLE,

        /** 显示直播源频道收藏列表 */
        IPTV_CHANNEL_FAVORITE_LIST_VISIBLE,

        /** 直播源频道收藏列表 */
        IPTV_CHANNEL_FAVORITE_LIST,

        /** ==================== 节目单 ==================== */
        /** 启用节目单 */
        EPG_ENABLE,

        /** 节目单 xml url */
        EPG_XML_URL,

        /** 节目单刷新时间阈值（小时） */
        EPG_REFRESH_TIME_THRESHOLD,

        /** 节目单历史列表 */
        EPG_XML_URL_HISTORY_LIST,

        /** ==================== 界面 ==================== */
        /** 显示节目进度 */
        UI_SHOW_EPG_PROGRAMME_PROGRESS,

        /** 使用经典选台界面 */
        UI_USE_CLASSIC_PANEL_SCREEN,

        /** 界面密度缩放比例 */
        UI_DENSITY_SCALE_RATIO,

        /** 界面字体缩放比例 */
        UI_FONT_SCALE_RATIO,

        /** 时间显示模式 */
        UI_TIME_SHOW_MODE,

        /** 画中画模式 */
        UI_PIP_MODE,

        /** ==================== 更新 ==================== */
        /** 更新强提醒（弹窗形式） */
        UPDATE_FORCE_REMIND,

        /** ==================== 播放器 ==================== */
        /** 播放器 自定义ua */
        VIDEO_PLAYER_USER_AGENT,

        /** 播放器 UA 历史列表 */
        VIDEO_PLAYER_USER_AGENT_HISTORY_LIST,

        /** 播放器 加载超时 */
        VIDEO_PLAYER_LOAD_TIMEOUT,

        /** 播放器 画面比例 */
        VIDEO_PLAYER_ASPECT_RATIO,
    }

    /** ==================== 应用 ==================== */
    /** 开机自启 */
    var appBootLaunch: Boolean
        get() = sp.getBoolean(KEY.APP_BOOT_LAUNCH.name, false)
        set(value) = sp.edit().putBoolean(KEY.APP_BOOT_LAUNCH.name, value).apply()

    /** 上一次最新版本 */
    var appLastLatestVersion: String
        get() = sp.getString(KEY.APP_LAST_LATEST_VERSION.name, "")!!
        set(value) = sp.edit().putString(KEY.APP_LAST_LATEST_VERSION.name, value).apply()

    /** 设备显示类型 */
    var appDeviceDisplayType: AppDeviceDisplayType
        get() = AppDeviceDisplayType.fromValue(sp.getInt(KEY.APP_DEVICE_DISPLAY_TYPE.name, 0))
        set(value) = sp.edit().putInt(KEY.APP_DEVICE_DISPLAY_TYPE.name, value.value).apply()

    /** ==================== 调式 ==================== */
    /** 显示fps */
    var debugShowFps: Boolean
        get() = sp.getBoolean(KEY.DEBUG_SHOW_FPS.name, false)
        set(value) = sp.edit().putBoolean(KEY.DEBUG_SHOW_FPS.name, value).apply()

    /** 播放器详细信息 */
    var debugShowVideoPlayerMetadata: Boolean
        get() = sp.getBoolean(KEY.DEBUG_SHOW_VIDEO_PLAYER_METADATA.name, false)
        set(value) = sp.edit().putBoolean(KEY.DEBUG_SHOW_VIDEO_PLAYER_METADATA.name, value).apply()

    /** ==================== 直播源 ==================== */
    /** 上一次直播源序号 */
    var iptvLastIptvIdx: Int
        get() = sp.getInt(KEY.IPTV_LAST_IPTV_IDX.name, 0)
        set(value) = sp.edit().putInt(KEY.IPTV_LAST_IPTV_IDX.name, value).apply()

    /** 换台反转 */
    var iptvChannelChangeFlip: Boolean
        get() = sp.getBoolean(KEY.IPTV_CHANNEL_CHANGE_FLIP.name, false)
        set(value) = sp.edit().putBoolean(KEY.IPTV_CHANNEL_CHANGE_FLIP.name, value).apply()

    /** 直播源精简 */
    var iptvSourceSimplify: Boolean
        get() = sp.getBoolean(KEY.IPTV_SOURCE_SIMPLIFY.name, false)
        set(value) = sp.edit().putBoolean(KEY.IPTV_SOURCE_SIMPLIFY.name, value).apply()

    /**
     * 多直播源融合：把已添加的多个源按频道名合并为多线路。
     * 探测失败的源会短时跳过，空闲时再静默恢复；可播放线路按延迟排序。
     */
    var iptvSourceMergeEnable: Boolean
        get() = sp.getBoolean(KEY.IPTV_SOURCE_MERGE_ENABLE.name, true)
        set(value) = sp.edit().putBoolean(KEY.IPTV_SOURCE_MERGE_ENABLE.name, value).apply()

    /** 多源融合最近一次静默探测时间戳 */
    var iptvSourceMergeLastProbeAt: Long
        get() = sp.getLong(KEY.IPTV_SOURCE_MERGE_LAST_PROBE_AT.name, 0L)
        set(value) = sp.edit().putLong(KEY.IPTV_SOURCE_MERGE_LAST_PROBE_AT.name, value).apply()

    /** 最近一次探测判定可用的直播源地址 */
    var iptvSourceAvailableList: Set<String>
        get() = sp.getStringSet(KEY.IPTV_SOURCE_AVAILABLE_LIST.name, emptySet()) ?: emptySet()
        set(value) = sp.edit().putStringSet(KEY.IPTV_SOURCE_AVAILABLE_LIST.name, value).apply()

    /** 直播源最近一次成功探测的延迟（毫秒），key 为源地址 */
    var iptvSourceLatencyMap: Map<String, String>
        get() = readJsonStringMap(KEY.IPTV_SOURCE_LATENCY_MAP.name)
        set(value) = writeJsonStringMap(KEY.IPTV_SOURCE_LATENCY_MAP.name, value)

    /** 直播源最近一次探测失败时间戳，key 为源地址，value 为 epoch millis 字符串 */
    var iptvSourceLastFailAtMap: Map<String, String>
        get() = readJsonStringMap(KEY.IPTV_SOURCE_LAST_FAIL_AT_MAP.name)
        set(value) = writeJsonStringMap(KEY.IPTV_SOURCE_LAST_FAIL_AT_MAP.name, value)

    fun iptvSourceLatencyMs(url: String): Long =
        iptvSourceLatencyMap[url]?.toLongOrNull()?.takeIf { it >= 0 } ?: -1L

    fun setIptvSourceLatencyMs(url: String, latencyMs: Long?) {
        iptvSourceLatencyMap = if (latencyMs == null || latencyMs < 0) {
            iptvSourceLatencyMap - url
        } else {
            iptvSourceLatencyMap + (url to latencyMs.toString())
        }
    }

    fun iptvSourceLastFailAt(url: String): Long =
        iptvSourceLastFailAtMap[url]?.toLongOrNull()?.takeIf { it > 0 } ?: 0L

    fun setIptvSourceLastFailAt(url: String, at: Long?) {
        iptvSourceLastFailAtMap = if (at == null || at <= 0L) {
            iptvSourceLastFailAtMap - url
        } else {
            iptvSourceLastFailAtMap + (url to at.toString())
        }
    }

    /**
     * 是否启用应用内加速器。
     * 关闭后直播源地址按用户填写的原样使用，不再替换成当前加速器。
     */
    var githubProxyEnabled: Boolean
        get() = sp.getBoolean(KEY.GITHUB_PROXY_ENABLED.name, true)
        set(value) = sp.edit().putBoolean(KEY.GITHUB_PROXY_ENABLED.name, value).apply()

    /** 直播源地址：开启加速器时迁移到当前加速器，关闭时保持原链接 */
    fun mapIptvSourceUrl(url: String): String {
        val trimmed = url.trim()
        if (!githubProxyEnabled || trimmed.isBlank()) return trimmed
        return Constants.migrateGithubProxyUrl(trimmed, githubProxy)
    }

    /** GitHub 原始地址：开启加速器时加前缀，关闭时保持原链接 */
    fun wrapGithubUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (!githubProxyEnabled || trimmed.isBlank()) return trimmed
        return Constants.withGithubProxy(trimmed, githubProxy)
    }

    /** GitHub 加速器地址（默认 Constants.GITHUB_PROXY） */
    var githubProxy: String
        get() {
            val raw = sp.getString(KEY.GITHUB_PROXY.name, null)
            return Constants.normalizeGithubProxy(raw ?: Constants.GITHUB_PROXY)
        }
        set(value) {
            val normalized = Constants.normalizeGithubProxy(value)
            sp.edit().putString(KEY.GITHUB_PROXY.name, normalized).apply()
            rememberGithubProxy(normalized)
        }

    /** 后台/应用内使用过的加速器历史 */
    var githubProxyHistoryList: Set<String>
        get() = sp.getStringSet(KEY.GITHUB_PROXY_HISTORY_LIST.name, emptySet()) ?: emptySet()
        set(value) = sp.edit()
            .putStringSet(
                KEY.GITHUB_PROXY_HISTORY_LIST.name,
                value.map(Constants::normalizeGithubProxy).toSet(),
            )
            .apply()

    /** 记住加速器（推荐列表 + 自定义）供应用内切换 */
    fun rememberGithubProxy(proxy: String) {
        val normalized = Constants.normalizeGithubProxy(proxy)
        githubProxyHistoryList = githubProxyHistoryList + normalized
    }

    /** 启动时自动测速并选用最快加速器（默认开启） */
    var githubProxyAutoSelectEnable: Boolean
        get() = sp.getBoolean(KEY.GITHUB_PROXY_AUTO_SELECT_ENABLE.name, true)
        set(value) = sp.edit().putBoolean(KEY.GITHUB_PROXY_AUTO_SELECT_ENABLE.name, value).apply()

    /** 加速器最近一次自动测速时间戳 */
    var githubProxyLastAutoSelectAt: Long
        get() = sp.getLong(KEY.GITHUB_PROXY_LAST_AUTO_SELECT_AT.name, 0L)
        set(value) = sp.edit().putLong(KEY.GITHUB_PROXY_LAST_AUTO_SELECT_AT.name, value).apply()

    /**
     * 可切换的加速器列表：推荐候选 + 历史自定义 + 当前值
     */
    fun getGithubProxyList(): List<String> =
        (Constants.GITHUB_PROXY_CANDIDATES + githubProxyHistoryList + listOf(githubProxy))
            .map(Constants::normalizeGithubProxy)
            .distinct()

    /** 当前加速器下的默认直播源地址 */
    val defaultIptvSourceUrl: String
        get() = wrapGithubUrl(
            "https://raw.githubusercontent.com/jia070310/lemonTV/main/iptv-fe.m3u",
        )

    /** 直播源 url */
    var iptvSourceUrl: String
        get() {
            val raw = (sp.getString(KEY.IPTV_SOURCE_URL.name, "") ?: "").ifBlank {
                wrapGithubUrl(
                    "https://raw.githubusercontent.com/jia070310/lemonTV/main/iptv-fe.m3u",
                )
            }
            val migrated = mapIptvSourceUrl(raw)
            if (githubProxyEnabled && migrated != raw) {
                // 自动纠正旧安装里保存的失效加速域，避免反复重试 10 次
                sp.edit().putString(KEY.IPTV_SOURCE_URL.name, migrated).apply()
            }
            return migrated
        }
        set(value) = sp.edit()
            .putString(KEY.IPTV_SOURCE_URL.name, mapIptvSourceUrl(value))
            .apply()

    /** 直播源缓存时间（毫秒） */
    var iptvSourceCacheTime: Long
        get() = sp.getLong(KEY.IPTV_SOURCE_CACHE_TIME.name, Constants.IPTV_SOURCE_CACHE_TIME)
        set(value) = sp.edit().putLong(KEY.IPTV_SOURCE_CACHE_TIME.name, value).apply()

    /** 直播源可播放host列表 */
    var iptvPlayableHostList: Set<String>
        get() = sp.getStringSet(KEY.IPTV_PLAYABLE_HOST_LIST.name, emptySet()) ?: emptySet()
        set(value) = sp.edit().putStringSet(KEY.IPTV_PLAYABLE_HOST_LIST.name, value).apply()

    /** 直播源历史列表 */
    var iptvSourceUrlHistoryList: Set<String>
        get() = sp.getStringSet(KEY.IPTV_SOURCE_URL_HISTORY_LIST.name, emptySet()) ?: emptySet()
        set(value) = sp.edit().putStringSet(KEY.IPTV_SOURCE_URL_HISTORY_LIST.name, value).apply()

    /** 标记需要尽快重新探测可用源（添加/删除源后调用） */
    fun markIptvSourceMergeProbeDue() {
        iptvSourceMergeLastProbeAt = 0L
    }

    /** 已删除的直播源列表 */
    var iptvSourceDeletedList: Set<String>
        get() = sp.getStringSet(KEY.IPTV_SOURCE_DELETED_LIST.name, emptySet()) ?: emptySet()
        set(value) = sp.edit().putStringSet(KEY.IPTV_SOURCE_DELETED_LIST.name, value).apply()

    /** 获取所有可用的直播源列表（默认源 + 历史源，排除已删除；加速器地址按当前配置迁移） */
    fun getIptvSourceList(): List<String> =
        (Constants.IPTV_SOURCE_DEFAULT_LIST + iptvSourceUrlHistoryList)
            .map(::mapIptvSourceUrl)
            .distinct()
            .filter { it !in iptvSourceDeletedList }

    /**
     * 切换加速器后，把已保存的直播源地址一并迁移到新加速器
     */
    fun rewriteGithubProxyUrls(newProxy: String) {
        val previous = githubProxy
        val target = Constants.normalizeGithubProxy(newProxy)
        fun migrate(url: String) =
            Constants.migrateGithubProxyUrl(url, target, previousProxy = previous)

        githubProxy = target
        rememberGithubProxy(target)
        // 加速器关闭时只记住地址，不改写用户已经填好的源链接
        if (!githubProxyEnabled) return
        // 直接写 SP，避免 getter/setter 再套一层迁移逻辑
        sp.edit()
            .putString(KEY.IPTV_SOURCE_URL.name, migrate(iptvSourceUrl))
            .putString(KEY.IPTV_SOURCE_DEFAULT_URL.name, migrate(iptvSourceDefaultUrl))
            .putStringSet(
                KEY.IPTV_SOURCE_URL_HISTORY_LIST.name,
                iptvSourceUrlHistoryList.map(::migrate).toSet(),
            )
            .putStringSet(
                KEY.IPTV_SOURCE_DELETED_LIST.name,
                iptvSourceDeletedList.map(::migrate).toSet(),
            )
            .putStringSet(
                KEY.IPTV_SOURCE_AVAILABLE_LIST.name,
                iptvSourceAvailableList.map(::migrate).toSet(),
            )
            .apply()
        iptvSourceLatencyMap = iptvSourceLatencyMap
            .mapKeys { (url, _) -> migrate(url) }
        iptvSourceLastFailAtMap = iptvSourceLastFailAtMap
            .mapKeys { (url, _) -> migrate(url) }
    }

    /** 直播源最近一次失败原因，key 为源地址，value 为 IptvSourceFailKind.name */
    var iptvSourceFailReasonMap: Map<String, String>
        get() = readJsonStringMap(KEY.IPTV_SOURCE_FAIL_REASON_MAP.name)
        set(value) = writeJsonStringMap(KEY.IPTV_SOURCE_FAIL_REASON_MAP.name, value)

    fun iptvSourceFailReason(url: String): String? = iptvSourceFailReasonMap[url]

    fun setIptvSourceFailReason(url: String, reason: String?) {
        iptvSourceFailReasonMap = if (reason.isNullOrBlank()) {
            iptvSourceFailReasonMap - url
        } else {
            iptvSourceFailReasonMap + (url to reason)
        }
    }

    private fun readJsonStringMap(key: String): Map<String, String> {
        val jsonStr = sp.getString(key, "{}") ?: "{}"
        return try {
            val json = org.json.JSONObject(jsonStr)
            buildMap {
                json.keys().forEach { put(it, json.getString(it)) }
            }
        } catch (e: Exception) {
            emptyMap()
        }
    }

    private fun writeJsonStringMap(key: String, value: Map<String, String>) {
        val json = org.json.JSONObject()
        value.forEach { (k, v) -> json.put(k, v) }
        sp.edit().putString(key, json.toString()).apply()
    }

    /** 直播源名称映射 */
    var iptvSourceNameMap: Map<String, String>
        get() {
            val jsonStr = sp.getString(KEY.IPTV_SOURCE_NAME_MAP.name, "{}") ?: "{}"
            return try {
                // 直接手动解析 JSON
                val json = org.json.JSONObject(jsonStr)
                val map = mutableMapOf<String, String>()
                json.keys().forEach { key ->
                    map[key] = json.getString(key)
                }
                map
            } catch (e: Exception) {
                emptyMap()
            }
        }
        set(value) {
            val json = org.json.JSONObject()
            value.forEach { (key, v) ->
                json.put(key, v)
            }
            sp.edit().putString(KEY.IPTV_SOURCE_NAME_MAP.name, json.toString()).apply()
        }

    /** 直播源默认源 */
    var iptvSourceDefaultUrl: String
        get() = (sp.getString(KEY.IPTV_SOURCE_DEFAULT_URL.name, "") ?: "").ifBlank {
            defaultIptvSourceUrl
        }
        set(value) = sp.edit().putString(KEY.IPTV_SOURCE_DEFAULT_URL.name, value).apply()

    /** 是否启用数字选台 */
    var iptvChannelNoSelectEnable: Boolean
        get() = sp.getBoolean(KEY.IPTV_CHANNEL_NO_SELECT_ENABLE.name, true)
        set(value) = sp.edit().putBoolean(KEY.IPTV_CHANNEL_NO_SELECT_ENABLE.name, value).apply()

    /** 是否启用直播源频道收藏 */
    var iptvChannelFavoriteEnable: Boolean
        get() = sp.getBoolean(KEY.IPTV_CHANNEL_FAVORITE_ENABLE.name, true)
        set(value) = sp.edit().putBoolean(KEY.IPTV_CHANNEL_FAVORITE_ENABLE.name, value).apply()

    /** 显示直播源频道收藏列表 */
    var iptvChannelFavoriteListVisible: Boolean
        get() = sp.getBoolean(KEY.IPTV_CHANNEL_FAVORITE_LIST_VISIBLE.name, false)
        set(value) = sp.edit().putBoolean(KEY.IPTV_CHANNEL_FAVORITE_LIST_VISIBLE.name, value)
            .apply()

    /** 直播源频道收藏列表 */
    var iptvChannelFavoriteList: Set<String>
        get() = sp.getStringSet(KEY.IPTV_CHANNEL_FAVORITE_LIST.name, emptySet()) ?: emptySet()
        set(value) = sp.edit().putStringSet(KEY.IPTV_CHANNEL_FAVORITE_LIST.name, value).apply()

    /** ==================== 节目单 ==================== */
    /** 启用节目单 */
    var epgEnable: Boolean
        get() = sp.getBoolean(KEY.EPG_ENABLE.name, true)
        set(value) = sp.edit().putBoolean(KEY.EPG_ENABLE.name, value).apply()

    /** 节目单 xml url */
    var epgXmlUrl: String
        get() {
            val raw = (sp.getString(KEY.EPG_XML_URL.name, "") ?: "").ifBlank { Constants.EPG_XML_URL }
            return if (raw in Constants.EPG_XML_URL_LEGACY) Constants.EPG_XML_URL else raw
        }
        set(value) = sp.edit().putString(KEY.EPG_XML_URL.name, value).apply()

    /** 节目单刷新时间阈值（小时） */
    var epgRefreshTimeThreshold: Int
        get() = sp.getInt(KEY.EPG_REFRESH_TIME_THRESHOLD.name, Constants.EPG_REFRESH_TIME_THRESHOLD)
        set(value) = sp.edit().putInt(KEY.EPG_REFRESH_TIME_THRESHOLD.name, value).apply()

    /** 节目单历史列表 */
    var epgXmlUrlHistoryList: Set<String>
        get() = sp.getStringSet(KEY.EPG_XML_URL_HISTORY_LIST.name, emptySet()) ?: emptySet()
        set(value) = sp.edit().putStringSet(KEY.EPG_XML_URL_HISTORY_LIST.name, value).apply()

    /** ==================== 界面 ==================== */
    /** 显示节目进度 */
    var uiShowEpgProgrammeProgress: Boolean
        get() = sp.getBoolean(KEY.UI_SHOW_EPG_PROGRAMME_PROGRESS.name, true)
        set(value) = sp.edit().putBoolean(KEY.UI_SHOW_EPG_PROGRAMME_PROGRESS.name, value).apply()

    /** 使用经典选台界面 */
    var uiUseClassicPanelScreen: Boolean
        get() = sp.getBoolean(KEY.UI_USE_CLASSIC_PANEL_SCREEN.name, true)
        set(value) = sp.edit().putBoolean(KEY.UI_USE_CLASSIC_PANEL_SCREEN.name, value).apply()

    /** 界面密度缩放比例 */
    var uiDensityScaleRatio: Float
        get() = sp.getFloat(KEY.UI_DENSITY_SCALE_RATIO.name, 1f)
        set(value) = sp.edit().putFloat(KEY.UI_DENSITY_SCALE_RATIO.name, value).apply()

    /** 界面字体缩放比例 */
    var uiFontScaleRatio: Float
        get() = sp.getFloat(KEY.UI_FONT_SCALE_RATIO.name, 1f)
        set(value) = sp.edit().putFloat(KEY.UI_FONT_SCALE_RATIO.name, value).apply()

    /** 时间显示模式 */
    var uiTimeShowMode: UiTimeShowMode
        get() = UiTimeShowMode.fromValue(sp.getInt(KEY.UI_TIME_SHOW_MODE.name, 0))
        set(value) = sp.edit().putInt(KEY.UI_TIME_SHOW_MODE.name, value.value).apply()

    /** 画中画模式 */
    var uiPipMode: Boolean
        get() = sp.getBoolean(KEY.UI_PIP_MODE.name, false)
        set(value) = sp.edit().putBoolean(KEY.UI_PIP_MODE.name, value).apply()

    /** ==================== 更新 ==================== */
    /** 更新强提醒（弹窗形式） */
    var updateForceRemind: Boolean
        get() = sp.getBoolean(KEY.UPDATE_FORCE_REMIND.name, false)
        set(value) = sp.edit().putBoolean(KEY.UPDATE_FORCE_REMIND.name, value).apply()

    /** ==================== 播放器 ==================== */
    /** 播放器 自定义ua */
    var videoPlayerUserAgent: String
        get() = (sp.getString(KEY.VIDEO_PLAYER_USER_AGENT.name, "") ?: "").ifBlank {
            Constants.VIDEO_PLAYER_USER_AGENT
        }
        set(value) = sp.edit().putString(KEY.VIDEO_PLAYER_USER_AGENT.name, value).apply()
    
    /**
     * 获取智能降级的 User-Agent
     * 优先级：1. 直播源中的 UA  2. APP 设置的 UA  3. 默认 UA
     */
    fun getSmartUserAgent(extractedUA: String?): String {
        return when {
            !extractedUA.isNullOrBlank() -> {
                Logger.create("SP").i("使用直播源中的 User-Agent: $extractedUA")
                extractedUA
            }
            videoPlayerUserAgent.isNotBlank() && videoPlayerUserAgent != Constants.VIDEO_PLAYER_USER_AGENT -> {
                Logger.create("SP").i("使用 APP 设置的 User-Agent: $videoPlayerUserAgent")
                videoPlayerUserAgent
            }
            else -> {
                Logger.create("SP").i("使用默认 User-Agent: ${Constants.VIDEO_PLAYER_USER_AGENT}")
                Constants.VIDEO_PLAYER_USER_AGENT
            }
        }
    }

    /** 播放器 UA 历史列表 */
    var videoPlayerUserAgentHistoryList: Set<String>
        get() = sp.getStringSet(KEY.VIDEO_PLAYER_USER_AGENT_HISTORY_LIST.name, emptySet()) ?: emptySet()
        set(value) = sp.edit().putStringSet(KEY.VIDEO_PLAYER_USER_AGENT_HISTORY_LIST.name, value).apply()

    /** 播放器 加载超时 */
    var videoPlayerLoadTimeout: Long
        get() = sp.getLong(KEY.VIDEO_PLAYER_LOAD_TIMEOUT.name, Constants.VIDEO_PLAYER_LOAD_TIMEOUT)
        set(value) = sp.edit().putLong(KEY.VIDEO_PLAYER_LOAD_TIMEOUT.name, value).apply()

    /** 播放器 画面比例 */
    var videoPlayerAspectRatio: VideoPlayerAspectRatio
        get() = VideoPlayerAspectRatio.fromValue(
            sp.getInt(KEY.VIDEO_PLAYER_ASPECT_RATIO.name, VideoPlayerAspectRatio.ORIGINAL.value)
        )
        set(value) = sp.edit().putInt(KEY.VIDEO_PLAYER_ASPECT_RATIO.name, value.value).apply()

    enum class UiTimeShowMode(val value: Int) {
        /** 隐藏 */
        HIDDEN(0),

        /** 常显 */
        ALWAYS(1),

        /** 整点 */
        EVERY_HOUR(2),

        /** 半点 */
        HALF_HOUR(3);

        companion object {
            fun fromValue(value: Int): UiTimeShowMode {
                return entries.firstOrNull { it.value == value } ?: ALWAYS
            }
        }
    }

    enum class AppDeviceDisplayType(val value: Int) {
        /** tv端 */
        LEANBACK(0),

        /** 手机端 */
        MOBILE(1),

        /** 平板端 */
        PAD(2);

        companion object {
            fun fromValue(value: Int): AppDeviceDisplayType {
                return entries.firstOrNull { it.value == value } ?: LEANBACK
            }
        }
    }

    enum class VideoPlayerAspectRatio(val value: Int) {
        /** 原始 */
        ORIGINAL(0),

        /** 16:9 */
        SIXTEEN_NINE(1),

        /** 4:3 */
        FOUR_THREE(2),

        /** 自动拉伸 */
        AUTO(3);

        companion object {
            fun fromValue(value: Int): VideoPlayerAspectRatio {
                return entries.firstOrNull { it.value == value } ?: ORIGINAL
            }
        }
    }
}
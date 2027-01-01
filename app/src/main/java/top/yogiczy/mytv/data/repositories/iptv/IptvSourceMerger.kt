package top.yogiczy.mytv.data.repositories.iptv

import top.yogiczy.mytv.data.entities.Iptv
import top.yogiczy.mytv.data.entities.IptvGroup
import top.yogiczy.mytv.data.entities.IptvGroupList
import top.yogiczy.mytv.data.entities.IptvList

/**
 * 将多个直播源按频道名融合为多线路。
 * 同名频道的播放地址合并进 [Iptv.urlList]，观看时自动切换线路，无需频繁切源。
 * [groupLists] 建议已按源延迟升序，这样融合后的线路也会按延迟优先。
 */
object IptvSourceMerger {

    /**
     * @param groupLists 已确认可用的直播源解析结果，顺序越靠前优先级越高（通常按延迟升序）
     */
    fun merge(groupLists: List<IptvGroupList>): IptvGroupList {
        if (groupLists.isEmpty()) return IptvGroupList()
        if (groupLists.size == 1) return groupLists.first()

        // groupName -> (channelKey -> builder)
        val groups = linkedMapOf<String, LinkedHashMap<String, ChannelBuilder>>()
        // channelKey -> 首次出现的分组，保证后续同源频道并入同一组
        val channelHomeGroup = linkedMapOf<String, String>()

        for (groupList in groupLists) {
            for (group in groupList) {
                val groupMap = groups.getOrPut(group.name) { linkedMapOf() }
                for (iptv in group.iptvList) {
                    val key = normalizeChannelKey(iptv.name).ifBlank {
                        normalizeChannelKey(iptv.channelName)
                    }
                    if (key.isBlank() || iptv.urlList.isEmpty()) continue

                    val home = channelHomeGroup.getOrPut(key) { group.name }
                    val targetMap = if (home == group.name) {
                        groupMap
                    } else {
                        groups.getOrPut(home) { linkedMapOf() }
                    }

                    val existing = targetMap[key]
                    if (existing == null) {
                        targetMap[key] = ChannelBuilder(
                            name = iptv.name,
                            channelName = iptv.channelName,
                            logoUrl = iptv.logoUrl,
                            userAgent = iptv.userAgent,
                            referer = iptv.referer,
                            urls = LinkedHashSet(iptv.urlList.map { it.trim() }.filter { it.isNotBlank() }),
                        )
                    } else {
                        existing.urls += iptv.urlList.map { it.trim() }.filter { it.isNotBlank() }
                        if (existing.logoUrl.isNullOrBlank() && !iptv.logoUrl.isNullOrBlank()) {
                            existing.logoUrl = iptv.logoUrl
                        }
                        if (existing.userAgent.isNullOrBlank() && !iptv.userAgent.isNullOrBlank()) {
                            existing.userAgent = iptv.userAgent
                        }
                        if (existing.referer.isNullOrBlank() && !iptv.referer.isNullOrBlank()) {
                            existing.referer = iptv.referer
                        }
                    }
                }
            }
        }

        return IptvGroupList(
            groups.mapNotNull { (groupName, channelMap) ->
                if (channelMap.isEmpty()) return@mapNotNull null
                IptvGroup(
                    name = groupName,
                    iptvList = IptvList(
                        channelMap.values.map { builder ->
                            Iptv(
                                name = builder.name,
                                channelName = builder.channelName,
                                logoUrl = builder.logoUrl,
                                urlList = builder.urls.toList(),
                                userAgent = builder.userAgent,
                                referer = builder.referer,
                            )
                        },
                    ),
                )
            },
        )
    }

    /**
     * 规范化频道名，便于 CCTV-1 / CCTV1 / cctv 1 等视为同一频道。
     */
    fun normalizeChannelKey(name: String): String {
        return name.trim()
            .lowercase()
            .replace(Regex("[\\s_\\-·.•]+"), "")
            .replace("频道", "")
    }

    private data class ChannelBuilder(
        val name: String,
        val channelName: String,
        var logoUrl: String?,
        var userAgent: String?,
        var referer: String?,
        val urls: LinkedHashSet<String>,
    )
}

package top.yogiczy.mytv.data.repositories.iptv

import top.yogiczy.mytv.data.repositories.FileCacheRepository
import java.security.MessageDigest

/**
 * 单个直播源地址的本地缓存文件（iptv_<hash>.txt）
 */
class IptvSourceCache(sourceUrl: String) : FileCacheRepository(cacheFileName(sourceUrl)) {

    suspend fun readOrRefresh(cacheTime: Long, refreshOp: suspend () -> String): String =
        getOrRefresh(cacheTime, refreshOp)

    suspend fun refreshNow(refreshOp: suspend () -> String): String =
        forceRefresh(refreshOp)

    companion object {
        fun cacheFileName(sourceUrl: String): String {
            val digest = MessageDigest.getInstance("MD5")
                .digest(sourceUrl.trim().toByteArray(Charsets.UTF_8))
            val hash = digest.joinToString("") { "%02x".format(it) }.take(12)
            return "iptv_$hash.txt"
        }
    }
}

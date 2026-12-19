package top.yogiczy.mytv.ui.screens.leanback.update

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import top.yogiczy.mytv.data.entities.GitRelease
import top.yogiczy.mytv.data.repositories.git.GitRepository
import top.yogiczy.mytv.data.utils.Constants
import top.yogiczy.mytv.ui.screens.leanback.toast.LeanbackToastProperty
import top.yogiczy.mytv.ui.screens.leanback.toast.LeanbackToastState
import top.yogiczy.mytv.ui.utils.GithubProxyAutoSelector
import top.yogiczy.mytv.ui.utils.HttpServer
import top.yogiczy.mytv.ui.utils.SP
import top.yogiczy.mytv.utils.Downloader
import top.yogiczy.mytv.utils.Logger
import top.yogiczy.mytv.utils.compareVersion
import java.io.File

class LeanBackUpdateViewModel : ViewModel() {
    private val log = Logger.create(javaClass.simpleName)

    private var _isChecking = false
    private var _isUpdating = false

    private var _isUpdateAvailable by mutableStateOf(false)
    val isUpdateAvailable get() = _isUpdateAvailable

    private var _updateDownloaded by mutableStateOf(false)
    val updateDownloaded get() = _updateDownloaded

    private var _latestRelease by mutableStateOf(GitRelease())
    val latestRelease get() = _latestRelease

    var showDialog by mutableStateOf(false)

    suspend fun checkUpdate(currentVersion: String) {
        if (_isChecking) return
        if (_isUpdateAvailable) return

        try {
            _isChecking = true
            _latestRelease = fetchLatestRelease()
            _isUpdateAvailable = _latestRelease.version.compareVersion(currentVersion) > 0
        } catch (e: Exception) {
            log.e("检查更新失败", e)
        } finally {
            _isChecking = false
        }
    }

    private suspend fun fetchLatestRelease(): GitRelease {
        val primaryUrl = SP.wrapGithubUrl(Constants.GIT_RELEASE_LATEST_URL)
        return try {
            GitRepository().latestRelease(primaryUrl)
        } catch (first: Exception) {
            log.w("检查更新失败，强制重选加速器后重试: ${first.message}")
            val select = GithubProxyAutoSelector.ensureBestProxy(force = true, apply = true)
            if (select.best == null) throw first
            val retryUrl = SP.wrapGithubUrl(Constants.GIT_RELEASE_LATEST_URL)
            GitRepository().latestRelease(retryUrl)
        }
    }

    suspend fun downloadAndUpdate(latestFile: File) {
        if (!_isUpdateAvailable) return
        if (_isUpdating) return

        _isUpdating = true
        LeanbackToastState.I.showToast(
            "开始下载更新",
            LeanbackToastProperty.Duration.Custom(10_000),
        )

        try {
            downloadApkWithProxyFallback(latestFile)

            log.i("APK 下载完成，文件路径: ${latestFile.absolutePath}")
            LeanbackToastState.I.showToast("下载完成，准备安装...")

            // 确保在主线程更新状态，触发安装流程
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                _updateDownloaded = true
            }
        } catch (ex: Exception) {
            log.e("下载更新失败", ex)
            val msg = if (Constants.usesGithubProxy(_latestRelease.downloadUrl, SP.githubProxy)) {
                "下载更新失败，加速器可能不可用，请在设置里测速切换加速器：${HttpServer.serverUrl}"
            } else {
                "下载更新失败: ${ex.message}"
            }
            LeanbackToastState.I.showToast(msg)
        } finally {
            _isUpdating = false
        }
    }

    private suspend fun downloadApkWithProxyFallback(latestFile: File) {
        val firstUrl = SP.wrapGithubUrl(_latestRelease.downloadUrl).also {
            _latestRelease = _latestRelease.copy(downloadUrl = it)
        }
        try {
            Downloader.downloadTo(firstUrl, latestFile.path) {
                LeanbackToastState.I.showToast(
                    "正在下载更新: $it%",
                    LeanbackToastProperty.Duration.Custom(10_000),
                    "downloadProcess",
                )
            }
            return
        } catch (first: Exception) {
            log.w("更新下载失败，强制重选加速器后重试: ${first.message}")
            val select = GithubProxyAutoSelector.ensureBestProxy(force = true, apply = true)
            if (select.best == null) throw first
            val retryUrl = SP.wrapGithubUrl(_latestRelease.downloadUrl)
            _latestRelease = _latestRelease.copy(downloadUrl = retryUrl)
            LeanbackToastState.I.showToast("已切换加速器，继续下载…")
            Downloader.downloadTo(retryUrl, latestFile.path) {
                LeanbackToastState.I.showToast(
                    "正在下载更新: $it%",
                    LeanbackToastProperty.Duration.Custom(10_000),
                    "downloadProcess",
                )
            }
        }
    }
}

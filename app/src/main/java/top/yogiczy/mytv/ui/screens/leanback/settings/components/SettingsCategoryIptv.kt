package top.yogiczy.mytv.ui.screens.leanback.settings.components

import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.tv.foundation.lazy.list.TvLazyColumn
import androidx.tv.foundation.lazy.list.TvLazyListState
import androidx.tv.foundation.lazy.list.items
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yogiczy.mytv.data.repositories.iptv.IptvRepository
import top.yogiczy.mytv.data.repositories.iptv.IptvSourceFailKind
import top.yogiczy.mytv.data.repositories.iptv.label
import top.yogiczy.mytv.data.utils.Constants
import top.yogiczy.mytv.ui.screens.leanback.components.hintColor
import top.yogiczy.mytv.ui.screens.leanback.components.LeanbackQrcodeDialog
import top.yogiczy.mytv.ui.screens.leanback.settings.LeanbackSettingsViewModel
import top.yogiczy.mytv.ui.screens.leanback.toast.LeanbackToastState
import top.yogiczy.mytv.ui.theme.LeanbackTheme
import top.yogiczy.mytv.ui.utils.HttpServer
import top.yogiczy.mytv.ui.utils.SP
import top.yogiczy.mytv.ui.utils.handleLeanbackKeyEvents
import top.yogiczy.mytv.utils.humanizeMs
import kotlin.math.max

@Composable
fun LeanbackSettingsCategoryIptv(
    modifier: Modifier = Modifier,
    settingsViewModel: LeanbackSettingsViewModel = viewModel(),
    onIptvSourceChanged: () -> Unit = {},
) {
    val coroutineScope = rememberCoroutineScope()

    TvLazyColumn(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(vertical = 10.dp),
    ) {
        item {
            LeanbackSettingsCategoryListItem(
                headlineContent = "数字选台",
                supportingContent = "通过数字选择频道",
                trailingContent = {
                    Switch(
                        checked = settingsViewModel.iptvChannelNoSelectEnable,
                        onCheckedChange = null
                    )
                },
                onSelected = {
                    settingsViewModel.iptvChannelNoSelectEnable =
                        !settingsViewModel.iptvChannelNoSelectEnable
                },
            )
        }

        item {
            LeanbackSettingsCategoryListItem(
                headlineContent = "换台反转",
                supportingContent = if (settingsViewModel.iptvChannelChangeFlip) "方向键上：下一个频道；方向键下：上一个频道"
                else "方向键上：上一个频道；方向键下：下一个频道",
                trailingContent = {
                    Switch(
                        checked = settingsViewModel.iptvChannelChangeFlip,
                        onCheckedChange = null
                    )
                },
                onSelected = {
                    settingsViewModel.iptvChannelChangeFlip =
                        !settingsViewModel.iptvChannelChangeFlip
                },
            )
        }

        item {
            LeanbackSettingsCategoryListItem(
                headlineContent = "直播源精简",
                supportingContent = if (settingsViewModel.iptvSourceSimplify) "显示精简直播源(仅央视、地方卫视)" else "显示完整直播源",
                trailingContent = {
                    Switch(checked = settingsViewModel.iptvSourceSimplify, onCheckedChange = null)
                },
                onSelected = {
                    settingsViewModel.iptvSourceSimplify = !settingsViewModel.iptvSourceSimplify
                },
            )
        }

        item {
            LeanbackSettingsCategoryListItem(
                headlineContent = "多源融合",
                supportingContent = if (settingsViewModel.iptvSourceMergeEnable) {
                    "多源按频道名合并为多线路；失败源短时跳过，空闲时静默恢复，线路按延迟排序"
                } else {
                    "关闭后仅使用当前选中的单个直播源"
                },
                trailingContent = {
                    Switch(checked = settingsViewModel.iptvSourceMergeEnable, onCheckedChange = null)
                },
                onSelected = {
                    settingsViewModel.iptvSourceMergeEnable = !settingsViewModel.iptvSourceMergeEnable
                    onIptvSourceChanged()
                },
            )
        }

        item {
            LeanbackSettingsCategoryListItem(
                headlineContent = "直播源缓存时间",
                supportingContent = "短按增加1小时，长按设为0小时",
                trailingContent = settingsViewModel.iptvSourceCacheTime.humanizeMs(),
                onSelected = {
                    settingsViewModel.iptvSourceCacheTime =
                        (settingsViewModel.iptvSourceCacheTime + 1 * 1000 * 60 * 60) % (1000 * 60 * 60 * 24)
                },
                onLongSelected = {
                    settingsViewModel.iptvSourceCacheTime = 0
                },
            )
        }

        item {
            var showDialog by remember { mutableStateOf(false) }

            LeanbackSettingsCategoryListItem(
                headlineContent = "自定义直播源",
                supportingContent = if (settingsViewModel.iptvSourceUrl != SP.defaultIptvSourceUrl) settingsViewModel.iptvSourceUrl else null,
                trailingContent = if (settingsViewModel.iptvSourceUrl != SP.defaultIptvSourceUrl) "已启用" else "未启用",
                onSelected = { 
                    // 打开对话框前，刷新历史记录列表（从 SP 重新读取）
                    settingsViewModel.iptvSourceUrlHistoryList = SP.iptvSourceUrlHistoryList
                    showDialog = true 
                },
                remoteConfig = true,
            )

            LeanbackSettingsIptvSourceHistoryDialog(showDialogProvider = { showDialog },
                onDismissRequest = { showDialog = false },
                iptvSourceHistoryProvider = {
                    SP.getIptvSourceList().toImmutableList()
                },
                currentIptvSourceProvider = { settingsViewModel.iptvSourceUrl },
                onSelected = {
                    showDialog = false
                    if (settingsViewModel.iptvSourceUrl != it) {
                        settingsViewModel.iptvSourceUrl = it
                        Log.i("SettingsCategoryIptv", "已选择新直播源: $it")
                        // 通知主界面刷新直播源（refresh 中会自动清除缓存）
                        onIptvSourceChanged()
                        Log.i("SettingsCategoryIptv", "已调用 onIptvSourceChanged()")
                    }
                },
                onDeleted = { source ->
                    settingsViewModel.iptvSourceUrlHistoryList -= source
                    settingsViewModel.iptvSourceDeletedList += source
                    SP.markIptvSourceMergeProbeDue()
                    if (settingsViewModel.iptvSourceUrl == source) {
                        val remaining = SP.getIptvSourceList()
                        if (remaining.isNotEmpty()) {
                            settingsViewModel.iptvSourceUrl = remaining.first()
                            onIptvSourceChanged()
                        }
                    } else if (settingsViewModel.iptvSourceMergeEnable) {
                        onIptvSourceChanged()
                    }
                })
        }

        item {
            LeanbackSettingsCategoryListItem(
                headlineContent = "清除缓存",
                supportingContent = "短按清除直播源缓存文件、可播放域名列表",
                onSelected = {
                    settingsViewModel.iptvPlayableHostList = emptySet()
                    coroutineScope.launch { IptvRepository().clearAllCaches() }
                    LeanbackToastState.I.showToast("清除缓存成功")
                },
            )
        }
    }
}

@Composable
private fun LeanbackSettingsIptvSourceHistoryDialog(
    modifier: Modifier = Modifier,
    showDialogProvider: () -> Boolean = { false },
    onDismissRequest: () -> Unit = {},
    iptvSourceHistoryProvider: () -> ImmutableList<String> = { persistentListOf() },
    currentIptvSourceProvider: () -> String = { SP.defaultIptvSourceUrl },
    onSelected: (String) -> Unit = {},
    onDeleted: (String) -> Unit = {},
) {
    // 使用 State 来存储历史记录，以便可以动态更新
    var iptvSourceHistory by remember { mutableStateOf(iptvSourceHistoryProvider().toList()) }
    var nameMap by remember { mutableStateOf(SP.iptvSourceNameMap) }
    var failMap by remember { mutableStateOf(SP.iptvSourceFailReasonMap) }
    val currentIptvSource = currentIptvSourceProvider()

    // 定期刷新历史记录，以便网页端推送后能自动显示
    LaunchedEffect(showDialogProvider()) {
        if (showDialogProvider()) {
            while (true) {
                delay(1000) // 每秒检查一次
                // 直接从 SP 读取最新数据，合并默认源列表和历史记录
                val newHistory = SP.getIptvSourceList()
                val newNameMap = SP.iptvSourceNameMap
                val newFailMap = SP.iptvSourceFailReasonMap
                if (newHistory != iptvSourceHistory || newNameMap != nameMap || newFailMap != failMap) {
                    iptvSourceHistory = newHistory
                    nameMap = newNameMap
                    failMap = newFailMap
                    Log.i("SettingsCategoryIptv", "检测到历史记录更新，已刷新列表，当前数量: ${newHistory.size}")
                }
            }
        }
    }

    if (showDialogProvider()) {
        AlertDialog(
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = modifier,
            onDismissRequest = onDismissRequest,
            containerColor = androidx.compose.ui.graphics.Color(0xFF2a2a2a),
            confirmButton = { 
                Text(
                    text = "短按切换；长按删除历史记录",
                    color = androidx.compose.ui.graphics.Color(0xFFfddd0e)
                ) 
            },
            title = { Text("历史直播源") },
            text = {
                var hasFocused by remember { mutableStateOf(false) }

                TvLazyColumn(
                    state = TvLazyListState(
                        max(0, iptvSourceHistory.indexOf(currentIptvSource) - 2),
                    ),
                    contentPadding = PaddingValues(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(iptvSourceHistory) { source ->
                        val focusRequester = remember { FocusRequester() }
                        var isFocused by remember { mutableStateOf(false) }
                        val isSelected = currentIptvSource == source

                        LaunchedEffect(Unit) {
                            if (source == currentIptvSource && !hasFocused) {
                                hasFocused = true
                                focusRequester.requestFocus()
                            }
                        }

                        androidx.tv.material3.ListItem(
                            modifier = Modifier
                                .focusRequester(focusRequester)
                                .onFocusChanged { isFocused = it.isFocused || it.hasFocus }
                                .handleLeanbackKeyEvents(
                                    onSelect = {
                                        if (isFocused) onSelected(source)
                                        else focusRequester.requestFocus()
                                    },
                                    onLongSelect = {
                                        if (isFocused) {
                                            onDeleted(source)
                                            iptvSourceHistory = iptvSourceHistory.filter { it != source }
                                        } else focusRequester.requestFocus()
                                    },
                                ),
                            selected = isSelected,
                            onClick = { },
                            colors = androidx.tv.material3.ListItemDefaults.colors(
                                containerColor = androidx.compose.ui.graphics.Color(0xFF1f1f1f),
                                focusedContainerColor = androidx.compose.ui.graphics.Color(0xFFfddd0e),
                                selectedContainerColor = androidx.compose.ui.graphics.Color(0xFF1f1f1f),
                                contentColor = androidx.compose.ui.graphics.Color.White,
                                focusedContentColor = androidx.compose.ui.graphics.Color.Black,
                                selectedContentColor = androidx.compose.ui.graphics.Color.White,
                            ),
                            shape = androidx.tv.material3.ListItemDefaults.shape(
                                shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                                focusedShape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                                selectedShape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                            ),
                            border = androidx.tv.material3.ListItemDefaults.border(
                                border = androidx.tv.material3.Border(
                                    border = androidx.compose.foundation.BorderStroke(1.dp, androidx.compose.ui.graphics.Color(0x0DFFFFFF)),
                                    shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                                ),
                                focusedBorder = androidx.tv.material3.Border(
                                    border = androidx.compose.foundation.BorderStroke(2.dp, androidx.compose.ui.graphics.Color(0xFFfddd0e)),
                                    shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                                ),
                                selectedBorder = androidx.tv.material3.Border(
                                    border = androidx.compose.foundation.BorderStroke(1.dp, androidx.compose.ui.graphics.Color(0x0DFFFFFF)),
                                    shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                                ),
                            ),
                            headlineContent = {
                                val sourceName = nameMap[source] ?: when {
                                    source == SP.defaultIptvSourceUrl -> "默认源"
                                    source.contains("migu.m3u") -> "咪咕源"
                                    source.contains("aptv.app") -> "APTV"
                                    source.contains("httop.m3u") && !source.contains("merged") -> "HTTOP源"
                                    source.contains("httop_merged") -> "HTTOP合并源"
                                    source.contains("iptv.m3u") && !source.contains("merged") -> "IPTV源"
                                    source.contains("iptv_merged") -> "IPTV合并源"
                                    else -> "自定义源"
                                }
                                val failKind = failMap[source]?.let { name ->
                                    runCatching { IptvSourceFailKind.valueOf(name) }.getOrNull()
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    androidx.tv.material3.Text(
                                        text = sourceName,
                                        maxLines = if (isFocused) Int.MAX_VALUE else 1,
                                    )
                                    if (failKind != null) {
                                        androidx.tv.material3.Text(
                                            text = failKind.label(),
                                            maxLines = 1,
                                            fontWeight = FontWeight.Bold,
                                            color = failKind.hintColor(onLightBackground = isFocused),
                                        )
                                    }
                                }
                            },
                            supportingContent = if (isFocused || nameMap.containsKey(source) || source in SP.getIptvSourceList()) {
                                {
                                    androidx.tv.material3.Text(
                                        text = source,
                                        maxLines = if (isFocused) Int.MAX_VALUE else 1,
                                    )
                                }
                            } else null,
                            trailingContent = {
                                if (currentIptvSource == source) {
                                    androidx.tv.material3.Icon(
                                        Icons.Default.CheckCircle,
                                        contentDescription = "checked",
                                        tint = if (isFocused) 
                                            androidx.compose.ui.graphics.Color.Black
                                        else
                                            androidx.compose.ui.graphics.Color(0xFFfddd0e)
                                    )
                                }
                            },
                        )
                    }

                    item {
                        val focusRequester = remember { FocusRequester() }
                        var isFocused by remember { mutableStateOf(false) }
                        var showDialog by remember { mutableStateOf(false) }

                        androidx.tv.material3.ListItem(
                            modifier = Modifier
                                .focusRequester(focusRequester)
                                .onFocusChanged { isFocused = it.isFocused || it.hasFocus }
                                .handleLeanbackKeyEvents(
                                    onSelect = {
                                        if (isFocused) showDialog = true
                                        else focusRequester.requestFocus()
                                    },
                                ),
                            selected = false,
                            onClick = {},
                            colors = androidx.tv.material3.ListItemDefaults.colors(
                                containerColor = androidx.compose.ui.graphics.Color(0xFF1f1f1f),
                                focusedContainerColor = androidx.compose.ui.graphics.Color(0xFFfddd0e),
                                selectedContainerColor = androidx.compose.ui.graphics.Color(0xFF1f1f1f),
                                contentColor = androidx.compose.ui.graphics.Color.White,
                                focusedContentColor = androidx.compose.ui.graphics.Color.Black,
                                selectedContentColor = androidx.compose.ui.graphics.Color.White,
                            ),
                            shape = androidx.tv.material3.ListItemDefaults.shape(
                                shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                                focusedShape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                                selectedShape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                            ),
                            border = androidx.tv.material3.ListItemDefaults.border(
                                border = androidx.tv.material3.Border(
                                    border = androidx.compose.foundation.BorderStroke(1.dp, androidx.compose.ui.graphics.Color(0x0DFFFFFF)),
                                    shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                                ),
                                focusedBorder = androidx.tv.material3.Border(
                                    border = androidx.compose.foundation.BorderStroke(2.dp, androidx.compose.ui.graphics.Color(0xFFfddd0e)),
                                    shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                                ),
                                selectedBorder = androidx.tv.material3.Border(
                                    border = androidx.compose.foundation.BorderStroke(1.dp, androidx.compose.ui.graphics.Color(0x0DFFFFFF)),
                                    shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                                ),
                            ),
                            headlineContent = {
                                androidx.tv.material3.Text("添加其他直播源")
                            },
                        )

                        LeanbackQrcodeDialog(
                            text = HttpServer.serverUrl,
                            description = "扫码前往设置页面",
                            showDialogProvider = { showDialog },
                            onDismissRequest = { showDialog = false },
                        )
                    }
                }
            },
        )
    }
}

@Preview
@Composable
private fun LeanbackSettingsCategoryIptvPreview() {
    SP.init(LocalContext.current)
    LeanbackTheme {
        LeanbackSettingsCategoryIptv(
            modifier = Modifier.padding(20.dp),
            settingsViewModel = LeanbackSettingsViewModel().apply {
                iptvSourceCacheTime = 3_600_000
                iptvSourceUrl = "https://iptv-org.github.io/iptv/iptv.m3u"
                iptvSourceUrlHistoryList = setOf(
                    "https://iptv-org.github.io/iptv/iptv.m3u",
                    "https://iptv-org.github.io/iptv/iptv2.m3u",
                    "https://iptv-org.github.io/iptv/iptv3.m3u",
                )
            },
        )
    }
}
package com.liyue.mctoolbox

import androidx.activity.compose.BackHandler
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.liyue.mctoolbox.auth.AuthViewModel
import com.liyue.mctoolbox.feature.seeddebug.SeedGenScreen
import com.liyue.mctoolbox.home.BedrockLibraryScreen
import com.liyue.mctoolbox.home.HomeScreen
import com.liyue.mctoolbox.home.Hx
import com.liyue.mctoolbox.home.HxNavBar
import com.liyue.mctoolbox.home.HxNavItem
import com.liyue.mctoolbox.home.LaunchScreen
import com.liyue.mctoolbox.home.PixelIcons
import com.liyue.mctoolbox.home.ToolCatalog
import com.liyue.mctoolbox.home.ToolEntry
import com.liyue.mctoolbox.map.MapTarget
import com.liyue.mctoolbox.map.ScriptScreen
import com.liyue.mctoolbox.map.SeedMapScreen
import com.liyue.mctoolbox.map.GameVersions
import com.liyue.mctoolbox.map.MapOverlay
import com.liyue.mctoolbox.map.finder.AppKind
import com.liyue.mctoolbox.map.finder.ChunkbaseApp
import com.liyue.mctoolbox.map.finder.ChunkbaseAppsScreen
import com.liyue.mctoolbox.map.finder.FinderScreen
import com.liyue.mctoolbox.ui.AboutScreen
import com.liyue.mctoolbox.ui.AuthScreen
import com.liyue.mctoolbox.ui.ArtTextScreen
import com.liyue.mctoolbox.ui.BedrockCommandScreen
import com.liyue.mctoolbox.ui.ExecuteConvertScreen
import com.liyue.mctoolbox.ui.RawTextScreen
import com.liyue.mctoolbox.ui.SelectorScreen
import com.liyue.mctoolbox.ui.TypingAnimationScreen
import com.liyue.mctoolbox.ui.ConvertScreen
import com.liyue.mctoolbox.ui.IdTableScreen
import com.liyue.mctoolbox.ui.JavaIdTableScreen
import com.liyue.mctoolbox.ui.LicensesScreen
import com.liyue.mctoolbox.ui.ToolsScreen
import com.liyue.mctoolbox.ui.theme.LiYueTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay

private enum class Screen { TABS, MAP, APPS, FINDER, BEDROCK, SCRIPT, FLOWER, CONVERT, ID_TABLE, JAVA_ID_TABLE, COMMANDS, ART_TEXT, RAW_TEXT, SELECTOR, EXECUTE_FIX, TYPING, LICENSES, DEBUG, AUTH }
private enum class Tab { LAUNCH, TOOLS, ABOUT }

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 界面固定深色，状态栏/导航栏图标跟着走浅色
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
        )
        setContent {
            LiYueTheme {
                val authViewModel: AuthViewModel = viewModel()
                val user by authViewModel.user.collectAsStateWithLifecycle()
                val prefs = remember {
                    getSharedPreferences("liyue_ui", Context.MODE_PRIVATE)
                }
                var screen by rememberSaveable { mutableStateOf(Screen.TABS) }
                var tab by rememberSaveable { mutableStateOf(Tab.LAUNCH) }
                var recentToolIds by rememberSaveable {
                    mutableStateOf(prefs.getString("recent_tools", null))
                }
                var frequentToolIds by rememberSaveable {
                    mutableStateOf(prefs.getString("frequent_tools", null))
                }
                var pinnedToolIds by rememberSaveable {
                    mutableStateOf(prefs.getString("pinned_tools", null))
                }
                var mapTarget by remember { mutableStateOf<MapTarget?>(null) }
                var finderPreset by remember { mutableStateOf<ChunkbaseApp?>(null) }
                var finderFromMap by remember { mutableStateOf(false) }

                fun openTool(tool: ToolEntry) {
                    if (!tool.available) return
                    recentToolIds = (listOf(tool.id) + (recentToolIds?.split(",") ?: emptyList()))
                        .distinct().take(8).joinToString(",")
                    // 常用功能按真实使用次数排，用够 3 次才算「常用」
                    val counts = mutableMapOf<String, Int>()
                    prefs.getString("tool_usage", null)?.split(",")?.forEach { part ->
                        val bits = part.split(":")
                        if (bits.size == 2) {
                            bits[0].takeIf { it.isNotBlank() }?.let { id ->
                                counts[id] = (counts[id] ?: 0) + (bits[1].toIntOrNull() ?: 0)
                            }
                        }
                    }
                    counts[tool.id] = (counts[tool.id] ?: 0) + 1
                    prefs.edit()
                        .putString("recent_tools", recentToolIds)
                        .putString("tool_usage", counts.entries.joinToString(",") { "${it.key}:${it.value}" })
                        .apply()
                    frequentToolIds = counts.entries
                        .filter { it.value >= 3 }
                        .sortedByDescending { it.value }
                        .take(8)
                        .joinToString(",") { it.key }
                        .ifBlank { null }
                    prefs.edit().putString("frequent_tools", frequentToolIds).apply()
                    when (tool.id) {
                        ToolCatalog.SEED_MAP -> screen = Screen.MAP
                        ToolCatalog.STRUCTURE_FINDER -> screen = Screen.APPS
                        ToolCatalog.BEDROCK_LIBRARY -> screen = Screen.BEDROCK
                        ToolCatalog.SCRIPT_STUDIO -> screen = Screen.SCRIPT
                        ToolCatalog.FLOWER_FARM -> screen = Screen.FLOWER
                        ToolCatalog.CONVERT -> screen = Screen.CONVERT
                        ToolCatalog.ID_TABLE -> screen = Screen.ID_TABLE
                        ToolCatalog.JAVA_ID_TABLE -> screen = Screen.JAVA_ID_TABLE
                        ToolCatalog.COMMANDS -> screen = Screen.COMMANDS
                        ToolCatalog.ART_TEXT -> screen = Screen.ART_TEXT
                        ToolCatalog.RAW_TEXT -> screen = Screen.RAW_TEXT
                        ToolCatalog.SELECTOR -> screen = Screen.SELECTOR
                        ToolCatalog.EXECUTE_FIX -> screen = Screen.EXECUTE_FIX
                        ToolCatalog.TYPING -> screen = Screen.TYPING
                    }
                }

                fun togglePin(id: String) {
                    val current = pinnedToolIds?.split(",")?.filter { it.isNotBlank() } ?: emptyList()
                    val next = if (current.contains(id)) current - id else current + id
                    pinnedToolIds = next.joinToString(",").ifBlank { null }
                    prefs.edit().putString("pinned_tools", pinnedToolIds).apply()
                }

                // 系统返回键：工具子页面回到上一级，而不是直接退出 App
                BackHandler(enabled = screen != Screen.TABS) {
                    screen = when (screen) {
                        Screen.FINDER -> if (finderFromMap) {
                            finderFromMap = false
                            Screen.MAP
                        } else {
                            Screen.APPS
                        }
                        else -> Screen.TABS
                    }
                }

                when (screen) {
                    Screen.MAP -> SeedMapScreen(
                        onBack = { screen = Screen.TABS },
                        onOpenDebug = { screen = Screen.DEBUG },
                        onOpenFinder = { seedText, versionLabel ->
                            com.liyue.mctoolbox.map.FinderLaunch.seedText = seedText
                            com.liyue.mctoolbox.map.FinderLaunch.versionLabel = versionLabel
                            finderFromMap = true
                            finderPreset = null
                            screen = Screen.FINDER
                        },
                        initialTarget = mapTarget,
                        onTargetConsumed = { mapTarget = null },
                    )
                    Screen.APPS -> ChunkbaseAppsScreen(
                        onBack = { screen = Screen.TABS },
                        onOpenApp = { app ->
                            when (app.kind) {
                                AppKind.SEED_MAP -> screen = Screen.MAP
                                AppKind.CAVE, AppKind.RAVINE -> {
                                    mapTarget = MapTarget(
                                        seed = 0L,
                                        seedText = "0",
                                        versionLabel = GameVersions.default.label,
                                        dimension = com.liyue.mctoolbox.seedgen.Dimension.OVERWORLD,
                                        centerX = 0.0,
                                        centerZ = 0.0,
                                        overlay = if (app.kind == AppKind.CAVE) {
                                            MapOverlay.CAVE
                                        } else {
                                            MapOverlay.RAVINE
                                        },
                                    )
                                    screen = Screen.MAP
                                }
                                else -> {
                                    finderPreset = app
                                    screen = Screen.FINDER
                                }
                            }
                        },
                    )
                    Screen.BEDROCK -> BedrockLibraryScreen(
                        onBack = { screen = Screen.TABS },
                        onOpenSeedMap = { label ->
                            val target = GameVersions.find(label) ?: GameVersions.default
                            mapTarget = MapTarget(
                                seed = 0L,
                                seedText = "0",
                                versionLabel = target.label,
                                dimension = com.liyue.mctoolbox.seedgen.Dimension.OVERWORLD,
                                centerX = 0.0,
                                centerZ = 0.0,
                            )
                            screen = Screen.MAP
                        },
                    )
                    Screen.FINDER -> FinderScreen(
                        onBack = {
                            screen = if (finderFromMap) {
                                finderFromMap = false
                                Screen.MAP
                            } else {
                                Screen.APPS
                            }
                        },
                        onOpenMap = { target ->
                            mapTarget = target
                            screen = Screen.MAP
                        },
                        preset = finderPreset,
                    )
                    Screen.SCRIPT -> ScriptScreen(
                        onBack = { screen = Screen.TABS },
                        onOpenMap = { target ->
                            mapTarget = target
                            screen = Screen.MAP
                        },
                    )
                    Screen.FLOWER -> com.liyue.mctoolbox.map.FlowerFarmScreen(
                        onBack = { screen = Screen.TABS },
                        onOpenMap = { target ->
                            mapTarget = target
                            screen = Screen.MAP
                        },
                    )
                    Screen.CONVERT -> ConvertScreen(onBack = { screen = Screen.TABS })
                    Screen.ID_TABLE -> IdTableScreen(onBack = { screen = Screen.TABS })
                    Screen.JAVA_ID_TABLE -> JavaIdTableScreen(onBack = { screen = Screen.TABS })
                    Screen.COMMANDS -> BedrockCommandScreen(onBack = { screen = Screen.TABS })
                    Screen.ART_TEXT -> ArtTextScreen(onBack = { screen = Screen.TABS })
                    Screen.RAW_TEXT -> RawTextScreen(onBack = { screen = Screen.TABS })
                    Screen.SELECTOR -> SelectorScreen(onBack = { screen = Screen.TABS })
                    Screen.EXECUTE_FIX -> ExecuteConvertScreen(onBack = { screen = Screen.TABS })
                    Screen.TYPING -> TypingAnimationScreen(onBack = { screen = Screen.TABS })
                    Screen.LICENSES -> LicensesScreen(onBack = { screen = Screen.TABS })
                    Screen.DEBUG -> SeedGenScreen(onBack = { screen = Screen.TABS })
                    Screen.AUTH -> AuthScreen(onBack = { screen = Screen.TABS })
                    Screen.TABS -> MainTabs(
                        tab = tab,
                        onTabChange = { tab = it },
                        recentToolIds = recentToolIds,
                        frequentToolIds = frequentToolIds,
                        pinnedToolIds = pinnedToolIds,
                        onTogglePin = ::togglePin,
                        user = user,
                        onOpenTool = ::openTool,
                        onLogin = { screen = Screen.AUTH },
                        onLogout = { authViewModel.logout() },
                        onOpenLicenses = { screen = Screen.LICENSES },
                    )
                }
            }
        }
    }
}

@Composable
private fun MainTabs(
    tab: Tab,
    onTabChange: (Tab) -> Unit,
    recentToolIds: String?,
    frequentToolIds: String?,
    pinnedToolIds: String?,
    onTogglePin: (String) -> Unit,
    user: com.liyue.mctoolbox.auth.AuthUser?,
    onOpenTool: (ToolEntry) -> Unit,
    onLogin: () -> Unit,
    onLogout: () -> Unit,
    onOpenLicenses: () -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val navItems = remember {
        listOf(
            HxNavItem("启动游戏", PixelIcons.navLaunch),
            HxNavItem("工具", PixelIcons.navTools),
            HxNavItem("关于", PixelIcons.navAbout),
        )
    }
    Scaffold(
        containerColor = Hx.Bg,
        bottomBar = {
            Column(Modifier.navigationBarsPadding()) {
                HxTipBar(
                    lines = when (tab) {
                        Tab.LAUNCH -> launchTips
                        Tab.TOOLS -> toolTips
                        Tab.ABOUT -> aboutTips
                    },
                )
                HxNavBar(
                    items = navItems,
                    selectedIndex = tab.ordinal,
                    onSelect = { onTabChange(Tab.entries[it]) },
                )
            }
        },
    ) { padding ->
        // Scaffold 默认的 contentWindowInsets 已经含状态栏内边距，这里不能再叠加 statusBarsPadding。
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            when (tab) {
                Tab.LAUNCH -> LaunchScreen(
                    recentToolIds = recentToolIds,
                    frequentToolIds = frequentToolIds,
                    pinnedIds = pinnedToolIds,
                    onOpenTool = onOpenTool,
                    onOpenToolsTab = { onTabChange(Tab.TOOLS) },
                )
                Tab.TOOLS -> HomeScreen(
                    onOpenTool = onOpenTool,
                    recentToolIds = recentToolIds,
                    frequentToolIds = frequentToolIds,
                    pinnedIds = pinnedToolIds,
                    onTogglePin = onTogglePin,
                )
                Tab.ABOUT -> AboutScreen(
                    user = user,
                    onLogin = onLogin,
                    onLogout = onLogout,
                    onOpenLicenses = onOpenLicenses,
                    onOpenSettings = {
                        runCatching {
                            context.startActivity(
                                android.content.Intent()
                                    .setClassName(
                                        context.packageName,
                                        "org.levimc.launcher.ui.activities.SettingsActivity",
                                    )
                                    .putExtra("from_shell", true),
                            )
                        }
                    },
                )
            }
        }
    }
}

private val launchTips = listOf(
    "启动器的启动页已经并进这一页：实例、模组、内容管理都在下面。",
    "长按工具格可以置顶，置顶项会出现在启动页。",
    "提示「还没有实例」？先点「导入安装包」选一个基岩版安装包。",
    "导入地图和导入模组会存进对应的公共目录里。",
)

private val toolTips = listOf(
    "长按工具格可以置顶，置顶项会出现在启动页。",
    "种子地图按真实群系与结构计算，Java 版和基岩版都能查。",
    "搜索框可以按工具名筛选，分类标签再点一次取消。",
    "工具仅用于游戏创作与学习，像素让想象更自由。",
)

private val aboutTips = listOf(
    "关于页可以检查 GitHub 上有没有新版本。",
    "开源致谢里列出了用到的第三方库和许可证。",
    "捐赠支持里有作者的收款码。",
)

/** 底栏上面的像素提示条：每 6 秒换一句，文案按当前页切换。 */
@Composable
private fun HxTipBar(lines: List<String>) {
    var index by remember(lines) { mutableIntStateOf(0) }
    LaunchedEffect(lines) {
        while (true) {
            delay(6000)
            index = (index + 1) % lines.size
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Hx.PanelLo)
            .border(2.dp, Hx.Line)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            painter = painterResource(com.liyue.mctoolbox.home.R.drawable.pxg_torch),
            contentDescription = null,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(8.dp))
        AnimatedContent(
            targetState = lines[index % lines.size],
            transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(160)) },
            label = "tip",
            modifier = Modifier.weight(1f),
        ) { current ->
            Text(
                text = current,
                style = MaterialTheme.typography.labelSmall,
                color = Hx.Ink2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

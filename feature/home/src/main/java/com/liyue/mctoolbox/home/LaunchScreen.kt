package com.liyue.mctoolbox.home

import androidx.compose.ui.res.imageResource
import androidx.compose.ui.graphics.ImageBitmap
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 浩航启动器（Minecraft 基岩版）的入口。
 *
 * 启动器已经并进同一个 App，但仍然用显式组件名 + 私有 action 拉起它的启动页，
 * 因为启动器的流程（SplashActivity → 实例列表 → MinecraftActivity）保持原样。
 */
object LauncherBridge {
    const val PACKAGE = "org.levimc.launcher"
    const val ACTIVITY = "org.levimc.launcher.ui.activities.SplashActivity"
    const val ACTION_START = "com.liyue.launcher.action.START"

    /** 合并后启动器就在同一个包里，这两个常量只作版本标记。 */
    const val VERSION_NAME = "1.0"
    const val VERSION_CODE = 59596207L

    data class InstalledVersion(val name: String, val code: Long)

    fun installedVersion(context: Context): InstalledVersion? = runCatching {
        val info = if (Build.VERSION.SDK_INT >= 33) {
            context.packageManager.getPackageInfo(PACKAGE, PackageManager.PackageInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(PACKAGE, 0)
        }
        val code = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()
        InstalledVersion(info.versionName ?: "?", code)
    }.getOrNull()

    fun versionName(context: Context): String? = installedVersion(context)?.name

    fun isInstalled(context: Context): Boolean = installedVersion(context) != null

    /** 返回 null 表示成功，否则返回给用户看的失败原因。 */
    fun launch(context: Context): String? {
        val explicit = Intent(ACTION_START).apply {
            setClassName(PACKAGE, ACTIVITY)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val explicitError = runCatching { context.startActivity(explicit) }.exceptionOrNull()
        if (explicitError == null) return null

        // Older/modified launcher builds may not retain the custom action filter.
        val componentOnly = Intent().apply {
            setClassName(PACKAGE, ACTIVITY)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val componentError = runCatching { context.startActivity(componentOnly) }.exceptionOrNull()
        if (componentError == null) return null

        val fallback = context.packageManager.getLaunchIntentForPackage(PACKAGE)
        if (fallback != null) {
            fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val fallbackError = runCatching { context.startActivity(fallback) }.exceptionOrNull()
            if (fallbackError == null) return null
            return describe(fallbackError)
        }
        return describe(componentError)
    }

    private fun describe(error: Throwable): String = when (error) {
        is android.content.ActivityNotFoundException -> "系统里没有这个入口，启动器可能没装好，重新安装一次"
        is SecurityException -> "系统拦住了这次跳转（${error.message ?: "SecurityException"}）"
        else -> error.message ?: error::class.java.simpleName
    }
}

private sealed interface LaunchState {
    data object Launching : LaunchState
    data class Idle(val installed: Boolean, val version: String?, val versionCode: Long?) : LaunchState
    data class Failed(val message: String) : LaunchState
}

private val launchTips = listOf(
    "启动器的启动页已经并进这一页：当前实例、开始游戏、模组和内容管理都在这里。",
    "App 本身不含游戏：第一次用要先点「导入安装包」，选你手上的基岩版安装包。",
    "工具页长按任意工具可以置顶，置顶的工具会出现在这一页的常用工具里。",
    "种子地图、查找器、ID 表都能离线用，只有版本库下载需要联网。",
)

private fun splitIds(raw: String?): List<String> =
    raw?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() } ?: emptyList()

/**
 * 启动游戏页：品牌头 → 英雄面板（当前实例 + 开始游戏）→ 实例 → 模组 → 内容管理 → 其它
 * → 常用工具 → 提示。启动器原来的「启动」页整页搬到这里，样式跟工具箱一致。
 */
@Composable
fun LaunchScreen(
    modifier: Modifier = Modifier,
    recentToolIds: String? = null,
    frequentToolIds: String? = null,
    pinnedIds: String? = null,
    onOpenTool: (ToolEntry) -> Unit = {},
    onOpenToolsTab: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    var installed by remember { mutableStateOf(LauncherBridge.installedVersion(context)) }
    var state by remember {
        mutableStateOf<LaunchState>(
            LaunchState.Idle(installed != null, installed?.name, installed?.code),
        )
    }
    var tipIndex by remember { mutableStateOf(0) }

    val launchProvider = LaunchBridge.provider()
    val launchRevision = LaunchBridge.revision.intValue
    val status = remember(launchRevision) { launchProvider?.status() }
    val instanceProvider = InstanceBridge.provider()
    val instanceRevision = InstanceBridge.revision.intValue
    val instances = remember(instanceRevision) { instanceProvider?.list() ?: emptyList() }

    fun refresh() {
        installed = LauncherBridge.installedVersion(context)
        state = LaunchState.Idle(installed != null, installed?.name, installed?.code)
    }

    fun toast(message: String) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }

    fun launch() {
        if (state is LaunchState.Launching) return
        val provider = launchProvider
        if (provider == null) {
            state = LaunchState.Failed("启动器组件没读到")
            return
        }
        val current = status
        if (current != null && current.selectedKey.isBlank()) {
            toast("还没有游戏实例，先导入一个基岩版安装包")
            return
        }
        state = LaunchState.Launching
        scope.launch {
            delay(320)
            val problem = provider.launch()
            state = if (problem == null) {
                LaunchState.Idle(installed != null, installed?.name, installed?.code)
            } else {
                LaunchState.Failed(problem)
            }
        }
    }

    fun openContentList(type: Int) {
        val provider = launchProvider ?: return
        if (status?.selectedKey.isNullOrBlank()) {
            toast("还没有游戏实例")
            return
        }
        provider.openContentList(type)
    }

    fun openContent() {
        val provider = launchProvider ?: return
        if (status?.selectedKey.isNullOrBlank()) {
            toast("还没有游戏实例")
            return
        }
        provider.openContent()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refresh()
                // 从实例页 / 导入页 / 设置页回来时，实例和启动状态都可能变了。
                InstanceBridge.notifyChanged()
                LaunchBridge.notifyChanged()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(6000)
            tipIndex = (tipIndex + 1) % launchTips.size
        }
    }

    val quickTools = remember(recentToolIds, frequentToolIds, pinnedIds) {
        ToolCatalog.byIds(
            (splitIds(pinnedIds) + splitIds(frequentToolIds) + splitIds(recentToolIds) +
                ToolCatalog.featuredIds).distinct(),
        ).take(6)
    }

    val pickWorld = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            val path = withContext(Dispatchers.IO) { stageImport(context, uri, "浩航导入/存档") }
            Toast.makeText(
                context,
                if (path != null) {
                    "已放入 ${path.substringAfter("/Download/")}\n实例页 → 导入备份，选这个目录"
                } else {
                    "复制失败"
                },
                Toast.LENGTH_LONG,
            ).show()
        }
    }
    val pickMod = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            val path = withContext(Dispatchers.IO) { stageImport(context, uri, "浩航导入/模组") }
            Toast.makeText(
                context,
                if (path != null) {
                    "已放入 ${path.substringAfter("/Download/")}\n模组 → 管理模组，选这个目录"
                } else {
                    "复制失败"
                },
                Toast.LENGTH_LONG,
            ).show()
        }
    }

    val installedVersion = installed?.name
    val isInstalled = installedVersion != null
    val launching = state is LaunchState.Launching
    val failed = state as? LaunchState.Failed
    val selectedName = status?.selectedName?.takeIf { it.isNotBlank() }
    val enabledMods = status?.enabledMods ?: emptyList()
    val accountLine = status?.accountName?.takeIf { it.isNotBlank() }
        ?: if (status?.accountSignedIn == true) "已登录" else "未登录"

    Column(
        modifier
            .fillMaxSize()
            .hxPage()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp),
    ) {
        Spacer(Modifier.height(14.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = "启动游戏",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Hx.Ink,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "启动器和工具箱已经合成一个 App",
                    style = MaterialTheme.typography.bodySmall,
                    color = Hx.Ink2,
                )
            }
            HxTag("v${installedVersion ?: LauncherBridge.VERSION_NAME}", color = Hx.Accent)
        }

        Spacer(Modifier.height(12.dp))

        HxPanel(contentPadding = PaddingValues(0.dp)) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(128.dp),
            ) {
                Image(
                    bitmap = ImageBitmap.imageResource(R.drawable.hero_seed_map),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    filterQuality = FilterQuality.None,
                )
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Hx.Panel.copy(alpha = 0.5f)),
                            ),
                        ),
                )
            }

            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(52.dp)
                            .background(Hx.PanelLo)
                            .border(2.dp, Hx.LineHi),
                    ) {
                        Image(
                            bitmap = ImageBitmap.imageResource(R.drawable.home_logo),
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                            filterQuality = FilterQuality.None,
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "浩航启动器",
                            style = MaterialTheme.typography.titleMedium,
                            color = Hx.Ink,
                        )
                        Text(
                            text = if (isInstalled) "已内置 · v$installedVersion" else "未就绪",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isInstalled) Hx.AccentText else Hx.Red,
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                HxButton(
                    text = if (launching) "正在启动…" else "开始游戏",
                    onClick = { launch() },
                    tone = HxTone.Accent,
                    iconRes = PixelIcons.navLaunch,
                    enabled = !launching && isInstalled,
                    height = 58.dp,
                    subtitle = when {
                        !isInstalled -> "启动器组件没读到"
                        selectedName != null -> "当前实例：$selectedName"
                        else -> "还没有实例，先导入一个基岩版安装包"
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (launching) {
                    Spacer(Modifier.height(12.dp))
                    HxProgress(progress = null)
                }
                if (failed != null) {
                    Spacer(Modifier.height(12.dp))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .background(Hx.RedLo.copy(alpha = 0.35f))
                            .border(2.dp, Hx.Red)
                            .padding(12.dp),
                    ) {
                        Text(
                            text = failed.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = Hx.Ink,
                            lineHeight = 20.sp,
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    HxButton(
                        text = "导入地图",
                        onClick = { pickWorld.launch(arrayOf("*/*")) },
                        tone = HxTone.Stone,
                        iconRes = PixelIcons.tool(ToolCatalog.CONVERT),
                        height = 44.dp,
                        modifier = Modifier.weight(1f),
                    )
                    HxButton(
                        text = "导入模组",
                        onClick = { pickMod.launch(arrayOf("*/*")) },
                        tone = HxTone.Stone,
                        iconRes = PixelIcons.tool(ToolCatalog.BEDROCK_LIBRARY),
                        height = 44.dp,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // ── 实例：启动器的实例列表搬到这里，样式跟工具箱一致 ──
        HxSectionHeader(
            title = "实例",
            trailing = if (instances.isEmpty()) null else "全部实例 ›",
            onTrailingClick = { instanceProvider?.openAdvanced() },
        )
        HxPanel(contentPadding = PaddingValues(vertical = 4.dp)) {
            if (instances.isEmpty()) {
                HxRow(
                    title = "还没有游戏实例",
                    subtitle = "导入一个基岩版安装包就能开始",
                    iconRes = PixelIcons.tool(ToolCatalog.BEDROCK_LIBRARY),
                    trailing = "导入",
                    onClick = { instanceProvider?.startImportApk() },
                )
            } else {
                instances.forEachIndexed { index, instance ->
                    if (index > 0) HxDivider(startIndent = 58.dp)
                    HxRow(
                        title = instance.displayName.ifBlank { "未命名实例" },
                        subtitle = buildString {
                            append(if (instance.installed) "已安装" else "自定义")
                            if (instance.versionCode.isNotBlank()) append(" · ${instance.versionCode}")
                            if (instance.needsRepair) append(" · 需要修复")
                        },
                        iconRes = PixelIcons.tool(ToolCatalog.BEDROCK_LIBRARY),
                        trailing = if (instance.selected) "使用中" else "选中",
                        onClick = { instanceProvider?.select(instance.key) },
                    )
                }
                HxDivider(startIndent = 58.dp)
                HxRow(
                    title = "实例设置",
                    subtitle = "改名、版本隔离、模组目录与快捷方式",
                    iconRes = PixelIcons.person,
                    onClick = {
                        val target = instances.firstOrNull { it.selected } ?: instances.first()
                        instanceProvider?.openSettings(target.key)
                    },
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            HxButton(
                text = "导入安装包",
                onClick = { instanceProvider?.startImportApk() },
                tone = HxTone.Stone,
                iconRes = PixelIcons.tool(ToolCatalog.CONVERT),
                height = 44.dp,
                modifier = Modifier.weight(1f),
            )
            HxButton(
                text = "全部实例",
                onClick = { instanceProvider?.openAdvanced() },
                tone = HxTone.Stone,
                iconRes = PixelIcons.list,
                height = 44.dp,
                modifier = Modifier.weight(1f),
            )
        }

        // ── 模组：启动器「启动」页的模组区搬到这里 ──
        HxSectionHeader(
            title = "模组",
            trailing = "管理模组 ›",
            onTrailingClick = { launchProvider?.openMods() },
        )
        HxPanel(contentPadding = PaddingValues(vertical = 4.dp)) {
            if (enabledMods.isEmpty()) {
                HxRow(
                    title = "还没有启用模组",
                    subtitle = "点「管理模组」导入或开启",
                    iconRes = PixelIcons.tool(ToolCatalog.BEDROCK_LIBRARY),
                    onClick = { launchProvider?.openMods() },
                )
            } else {
                enabledMods.take(6).forEachIndexed { index, name ->
                    if (index > 0) HxDivider(startIndent = 58.dp)
                    HxRow(
                        title = name,
                        subtitle = "已启用",
                        iconRes = PixelIcons.tool(ToolCatalog.SCRIPT_STUDIO),
                        onClick = { launchProvider?.openMods() },
                    )
                }
                if (enabledMods.size > 6) {
                    HxDivider(startIndent = 58.dp)
                    HxRow(
                        title = "还有 ${enabledMods.size - 6} 个模组",
                        subtitle = "全部在「管理模组」里",
                        iconRes = PixelIcons.list,
                        onClick = { launchProvider?.openMods() },
                    )
                }
            }
        }

        // ── 内容管理：世界 / 资源包 / 行为包计数 ──
        HxSectionHeader(
            title = "内容管理",
            trailing = "查看全部 ›",
            onTrailingClick = { openContent() },
        )
        HxPanel(contentPadding = PaddingValues(vertical = 4.dp)) {
            HxRow(
                title = "世界",
                subtitle = "${status?.worlds ?: 0} 个存档",
                iconRes = PixelIcons.tool(ToolCatalog.SEED_MAP),
                onClick = { openContentList(0) },
            )
            HxDivider(startIndent = 58.dp)
            HxRow(
                title = "资源包",
                subtitle = "${status?.resourcePacks ?: 0} 个",
                iconRes = PixelIcons.tool(ToolCatalog.BEDROCK_LIBRARY),
                onClick = { openContentList(2) },
            )
            HxDivider(startIndent = 58.dp)
            HxRow(
                title = "行为包",
                subtitle = "${status?.behaviorPacks ?: 0} 个",
                iconRes = PixelIcons.tool(ToolCatalog.COMMANDS),
                onClick = { openContentList(3) },
            )
        }

        // ── 其它：启动器「启动」页的杂项入口 ──
        HxSectionHeader(title = "其它")
        HxPanel(contentPadding = PaddingValues(vertical = 4.dp)) {
            HxRow(
                title = "CurseForge",
                subtitle = "浏览与下载模组、地图、资源包",
                iconRes = PixelIcons.star,
                onClick = { launchProvider?.openCurseForge() },
            )
            HxDivider(startIndent = 58.dp)
            HxRow(
                title = "账号",
                subtitle = accountLine,
                iconRes = PixelIcons.person,
                onClick = { launchProvider?.openAccounts() },
            )
            HxDivider(startIndent = 58.dp)
            HxRow(
                title = "快速启动",
                subtitle = "一键进入指定实例",
                iconRes = PixelIcons.navLaunch,
                onClick = { launchProvider?.openQuickLaunch() },
            )
        }

        HxSectionHeader(
            title = "常用工具",
            trailing = "全部工具 ›",
            onTrailingClick = onOpenToolsTab,
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(quickTools, key = { it.id }) { tool ->
                QuickToolChip(tool) { onOpenTool(tool) }
            }
        }

        HxSectionHeader(title = "提示")
        HxPanel(
            onClick = { tipIndex = (tipIndex + 1) % launchTips.size },
            contentPadding = PaddingValues(14.dp),
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Image(
                    painter = painterResource(R.drawable.pxg_torch),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "提示 ${tipIndex + 1}/${launchTips.size} · 点一下换一条",
                        style = MaterialTheme.typography.labelSmall,
                        color = Hx.Gold,
                    )
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = launchTips[tipIndex],
                        style = MaterialTheme.typography.bodySmall,
                        color = Hx.Ink2,
                        lineHeight = 20.sp,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                launchTips.indices.forEach { index ->
                    Box(
                        Modifier
                            .weight(1f)
                            .height(4.dp)
                            .background(if (index == tipIndex) Hx.Accent else Hx.Line),
                    )
                }
            }
        }

        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun QuickToolChip(tool: ToolEntry, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val haptics = rememberHaptic()
    Box(
        Modifier
            .width(96.dp)
            .hxShadow(3.dp)
            .hxSink(if (pressed) 2f else 0f)
            .background(if (pressed) Hx.PanelHi else Hx.Panel)
            .border(2.dp, if (pressed) Hx.Accent else Hx.Line)
            .clickable(interactionSource = interaction, indication = null) {
                haptics()
                onClick()
            }
            .padding(horizontal = 8.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Image(
                painter = painterResource(PixelIcons.tool(tool.id)),
                contentDescription = null,
                modifier = Modifier.size(28.dp),
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = tool.title,
                style = MaterialTheme.typography.labelMedium,
                color = Hx.Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** 浩航内部的「启动器是否可用」查询，给其他页面复用。 */
fun launcherInstalled(context: Context): Boolean = LauncherBridge.isInstalled(context)

/** 把存档 / 模组复制到公共目录，供启动器的文件选择器直接挑。 */
private fun stageImport(context: Context, uri: android.net.Uri, folder: String): String? {
    return runCatching {
        val name = context.contentResolver.query(uri, null, null, null, null)?.use { c ->
            val idx = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && c.moveToFirst()) c.getString(idx) else null
        } ?: "import-${System.currentTimeMillis()}"
        val dir = java.io.File(
            android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS),
            folder,
        ).apply { mkdirs() }
        val target = java.io.File(dir, name)
        context.contentResolver.openInputStream(uri)?.use { input ->
            target.outputStream().use { output -> input.copyTo(output) }
        } ?: return null
        target.absolutePath
    }.getOrNull()
}

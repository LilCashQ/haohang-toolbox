package com.liyue.mctoolbox.ui

import androidx.compose.ui.res.imageResource
import androidx.compose.ui.graphics.ImageBitmap
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.unit.dp
import com.liyue.mctoolbox.auth.AuthUser
import com.liyue.mctoolbox.home.Hx
import com.liyue.mctoolbox.home.HxButton
import com.liyue.mctoolbox.home.HxDialog
import com.liyue.mctoolbox.home.HxDivider
import com.liyue.mctoolbox.home.HxPanel
import com.liyue.mctoolbox.home.HxRow
import com.liyue.mctoolbox.home.HxSectionHeader
import com.liyue.mctoolbox.home.HxTag
import com.liyue.mctoolbox.home.HxTone
import com.liyue.mctoolbox.home.PixelIcons
import com.liyue.mctoolbox.home.hxPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private data class AboutDialog(
    val title: String,
    val body: String,
    val imageRes: Int? = null,
    val actionLabel: String? = null,
    val actionUrl: String? = null,
)

private data class AboutRow(
    val title: String,
    val subtitle: String,
    val iconRes: Int,
)

private val accountRows = listOf(
    AboutRow("GitHub", "github.com/LilCashQ/haohang-toolbox", com.liyue.mctoolbox.home.R.drawable.pxg_github),
    AboutRow("哔哩哔哩", "UID 3493124412279096", com.liyue.mctoolbox.home.R.drawable.pxg_bilibili),
    AboutRow("抖音", "69316776401", com.liyue.mctoolbox.home.R.drawable.pxg_douyin),
    AboutRow("快手", "4419762191", com.liyue.mctoolbox.home.R.drawable.pxg_kuaishou),
)

private val supportRows = listOf(
    AboutRow("捐赠支持", "攒一台服务器，让地图算在云上", PixelIcons.heart),
    AboutRow("开源致谢", "16 个开源项目的用途、许可证与仓库地址", PixelIcons.star),
)

private val policyRows = listOf(
    AboutRow("隐私政策", "了解我们如何处理数据", PixelIcons.lock),
    AboutRow("用户协议", "使用本应用前请阅读", PixelIcons.list),
    AboutRow("权限说明", "应用申请的权限与用途", PixelIcons.info),
)

private val otherRows = listOf(
    AboutRow("检查 GitHub 最新版本", "对比仓库发布，看看有没有新版", PixelIcons.info),
    AboutRow("反馈", "功能建议或问题反馈", PixelIcons.mail),
    AboutRow("帮助", "常见问题与使用说明", PixelIcons.info),
    AboutRow("分享应用", "把浩航分享给朋友", PixelIcons.share),
    AboutRow("设置", "主题、下载与地图偏好", PixelIcons.person),
    AboutRow("关于", "浩航 · Minecraft 工具箱", PixelIcons.person),
)

private const val REPO_HTML = "https://github.com/LilCashQ/haohang-toolbox"

@Composable
fun AboutScreen(
    user: AuthUser?,
    onLogin: () -> Unit,
    onLogout: () -> Unit,
    onOpenLicenses: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
) {
    val context = LocalContext.current
    var dialog by remember { mutableStateOf<AboutDialog?>(null) }
    var checking by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val currentVersion = remember(context) {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: "?"
    }

    fun openUrl(url: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }
    }

    fun onRowClick(row: AboutRow) {
        when (row.title) {
            "GitHub" -> openUrl(REPO_HTML)
            "哔哩哔哩" -> openUrl("https://space.bilibili.com/3493124412279096")
            "抖音" -> openUrl("https://www.douyin.com/user/69316776401")
            "快手" -> openUrl("https://www.kuaishou.com/profile/4419762191")
            "开源致谢" -> onOpenLicenses()
            "设置" -> onOpenSettings()
            "捐赠支持" -> dialog = AboutDialog(
                title = "捐赠支持",
                body = "谢谢每一份打赏。这些钱会一点点攒起来买服务器——" +
                    "等服务器上线，种子地图和查找器的群系、结构就能在云端预先算好，" +
                    "打开即用、换手机也不用重新渲染。",
                imageRes = com.liyue.mctoolbox.R.drawable.reward_qr,
            )
            "隐私政策", "用户协议", "权限说明" ->
                dialog = AboutDialog(row.title, policyText(row.title))
            "分享应用" -> {
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(
                        Intent.EXTRA_TEXT,
                        "浩航 · Minecraft 工具箱：种子地图、模组中心与实用工具。",
                    )
                }
                runCatching {
                    context.startActivity(Intent.createChooser(intent, "分享浩航"))
                }
            }
            "检查 GitHub 最新版本" -> {
                if (checking) return
                checking = true
                dialog = AboutDialog("检查更新", "正在查询 GitHub…")
                scope.launch {
                    val bridge = com.liyue.mctoolbox.home.LauncherBridge
                    val result = githubLatest(
                        currentVersion = currentVersion,
                        launcherInstalled = bridge.isInstalled(context),
                        launcherVersion = bridge.versionName(context),
                    )
                    checking = false
                    dialog = result
                }
            }
            "关于" -> dialog = AboutDialog(
                title = "关于浩航",
                body = "浩航是一个 Minecraft 工具箱：种子地图使用 cubiomes 计算真实群系与结构，" +
                    "内置 36 个查找器与基岩版版本库。当前版本 v$currentVersion。",
                actionLabel = "打开仓库",
                actionUrl = REPO_HTML,
            )
            else -> dialog = AboutDialog(row.title, "该功能正在开发中。")
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .hxPage(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        item {
            HxPanel(contentPadding = PaddingValues(0.dp)) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(132.dp),
                ) {
                    Image(
                        painter = painterResource(com.liyue.mctoolbox.R.drawable.about_banner),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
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
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .size(44.dp)
                            .background(Hx.PanelLo)
                            .border(2.dp, Hx.LineHi),
                    ) {
                        Image(
                            bitmap = ImageBitmap.imageResource(com.liyue.mctoolbox.home.R.drawable.home_logo),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            filterQuality = FilterQuality.None,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "浩航",
                            style = MaterialTheme.typography.titleLarge,
                            color = Hx.Ink,
                        )
                        Text(
                            text = "站在山顶看整张地图",
                            style = MaterialTheme.typography.labelSmall,
                            color = Hx.Ink2,
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    HxTag("v$currentVersion", color = Hx.AccentText)
                }
            }
        }

        item {
            Spacer(Modifier.height(14.dp))
            AccountPanel(user, onLogin = onLogin, onLogout = onLogout)
        }

        item { HxSectionHeader("我的账号") }
        item { RowsPanel(accountRows, ::onRowClick) }

        item { HxSectionHeader("支持") }
        item { RowsPanel(supportRows, ::onRowClick) }

        item { HxSectionHeader("政策") }
        item { RowsPanel(policyRows, ::onRowClick) }

        item { HxSectionHeader("其他") }
        item { RowsPanel(otherRows, ::onRowClick) }

        item {
            Spacer(Modifier.height(22.dp))
            Text(
                text = "浩航 · Minecraft 工具箱 · v$currentVersion",
                style = MaterialTheme.typography.labelSmall,
                color = Hx.Ink3,
                modifier = Modifier.fillMaxWidth(),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }

    dialog?.let { current ->
        HxDialog(
            title = current.title,
            body = current.body,
            imageRes = current.imageRes,
            primaryLabel = current.actionUrl?.let { current.actionLabel ?: "打开" },
            onPrimary = current.actionUrl?.let { url ->
                {
                    openUrl(url)
                    dialog = null
                }
            },
            onDismiss = { dialog = null },
        )
    }
}

@Composable
private fun RowsPanel(rows: List<AboutRow>, onClick: (AboutRow) -> Unit) {
    HxPanel(contentPadding = PaddingValues(vertical = 4.dp)) {
        rows.forEachIndexed { index, row ->
            if (index > 0) HxDivider(startIndent = 58.dp)
            HxRow(
                title = row.title,
                subtitle = row.subtitle,
                iconRes = row.iconRes,
                onClick = { onClick(row) },
            )
        }
    }
}

@Composable
private fun AccountPanel(user: AuthUser?, onLogin: () -> Unit, onLogout: () -> Unit) {
    HxPanel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(48.dp)
                    .background(Hx.PanelLo)
                    .border(2.dp, Hx.LineHi),
            ) {
                Image(
                    bitmap = ImageBitmap.imageResource(com.liyue.mctoolbox.home.R.drawable.home_logo),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    filterQuality = FilterQuality.None,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = user?.nickname ?: "未登录",
                    style = MaterialTheme.typography.titleMedium,
                    color = Hx.Ink,
                )
                Text(
                    text = if (user != null) user.email else "登录后同步收藏与下载记录",
                    style = MaterialTheme.typography.labelSmall,
                    color = Hx.Ink2,
                )
            }
            if (user != null) {
                HxTag("已登录", color = Hx.Accent)
            }
        }
        Spacer(Modifier.height(14.dp))
        if (user == null) {
            HxButton(
                text = "登录 / 注册",
                onClick = onLogin,
                tone = HxTone.Accent,
                height = 44.dp,
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            HxButton(
                text = "退出登录",
                onClick = onLogout,
                tone = HxTone.Stone,
                height = 44.dp,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

private fun policyText(title: String): String = when (title) {
    "隐私政策" -> "浩航默认不收集个人信息。账号数据仅保存在本机；使用种子地图时，种子、版本与坐标不会上传。若后续接入账号服务，会在本页说明数据范围并征得同意。"
    "用户协议" -> "浩航是第三方 Minecraft 工具，与 Mojang、Microsoft 无隶属关系。请勿使用本应用从事侵权或违反游戏服务条款的行为。"
    "权限说明" -> "网络：后续模组中心需要访问公开 API；存储：导出地图截图与下载文件时必须由你选择目录。应用不申请全盘存储权限。"
    else -> "该功能正在开发中。"
}

private const val REPO_URL = "https://api.github.com/repos/LilCashQ/haohang-toolbox"

/** Asks GitHub for the newest published release and compares it with what is installed. */
private suspend fun githubLatest(
    currentVersion: String,
    launcherInstalled: Boolean = false,
    launcherVersion: String? = null,
): AboutDialog = withContext(Dispatchers.IO) {
    val tag = runCatching {
        val json = JSONObject(httpGet("$REPO_URL/releases/latest"))
        json.optString("tag_name").trim().takeIf { it.isNotEmpty() }
    }.getOrNull()

    val launcherLine = when {
        launcherVersion == null -> "\n\n浩航启动器：已内置，无需单独安装。"
        else -> "\n\n浩航启动器：已内置 $launcherVersion。"
    }
    when {
        tag == null -> AboutDialog(
            title = "检查更新",
            body = "没连上发布仓库，当前版本 v$currentVersion（本地构建）。$launcherLine",
        )
        compareVersions(tag.trimStart('v'), currentVersion) > 0 -> AboutDialog(
            title = "发现新版本",
            body = "GitHub 最新发布 $tag，你当前是 v$currentVersion。$launcherLine",
            actionLabel = "去下载",
            actionUrl = "$REPO_HTML/releases/latest",
        )
        else -> AboutDialog(
            title = "已是最新",
            body = "GitHub 最新发布 $tag，当前 v$currentVersion 已是最新。$launcherLine",
            actionLabel = "打开仓库",
            actionUrl = REPO_HTML,
        )
    }
}

private fun httpGet(url: String): String {
    val connection = (URL(url).openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 8000
        readTimeout = 8000
        setRequestProperty("Accept", "application/vnd.github+json")
        setRequestProperty("User-Agent", "LiYue-Android")
    }
    try {
        if (connection.responseCode !in 200..299) {
            error("HTTP ${connection.responseCode}")
        }
        return connection.inputStream.bufferedReader().use { it.readText() }
    } finally {
        connection.disconnect()
    }
}

/** 0.26.0 is newer than 0.25.0; missing segments count as zero. */
private fun compareVersions(left: String, right: String): Int {
    val a = left.split('.').map { it.toIntOrNull() ?: 0 }
    val b = right.split('.').map { it.toIntOrNull() ?: 0 }
    for (index in 0 until maxOf(a.size, b.size)) {
        val diff = (a.getOrElse(index) { 0 }) - (b.getOrElse(index) { 0 })
        if (diff != 0) return diff
    }
    return 0
}

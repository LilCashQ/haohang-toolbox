package com.liyue.mctoolbox.home

import androidx.compose.runtime.mutableIntStateOf

/** 启动页顶部的只读状态快照，工具箱侧展示用。 */
data class LaunchStatus(
    val ready: Boolean,
    val selectedKey: String,
    val selectedName: String,
    val versionCode: String,
    val installed: Boolean,
    val needsRepair: Boolean,
    val enabledMods: List<String>,
    val worlds: Int,
    val resourcePacks: Int,
    val behaviorPacks: Int,
    val accountName: String,
    val accountSignedIn: Boolean,
)

/**
 * 启动器启动页能力的桥。
 *
 * 启动器本体（`org.levimc.launcher.*`）的界面已经删掉，它只留下启动游戏用的后台能力：
 * MinecraftLauncher、ModManager、ContentManager、账号。工具箱通过这个接口驱动它们。
 */
interface LaunchProvider {
    /** 启动器后台是否已经初始化完成（版本、模组、内容管理器都就绪）。 */
    fun isReady(): Boolean

    /** 当前状态快照；未就绪时返回 null。 */
    fun status(): LaunchStatus?

    /** 启动游戏。返回 null 表示已经交给启动器处理，否则返回给用户看的失败原因。 */
    fun launch(): String?

    /** 打开启动器的模组管理页。 */
    fun openMods()

    /** 打开启动器的内容管理页。 */
    fun openContent()

    /** 打开某一类内容的列表。type：0 世界、2 资源包、3 行为包。 */
    fun openContentList(type: Int)

    /** 打开账号页。 */
    fun openAccounts()

    /** 打开 CurseForge 页。 */
    fun openCurseForge()

    /** 打开快速启动页。 */
    fun openQuickLaunch()
}

object LaunchBridge {
    @Volatile
    private var impl: LaunchProvider? = null

    /** 每次数据变化 +1，Compose 侧读 `revision.intValue` 触发重组。 */
    val revision = mutableIntStateOf(0)

    @JvmStatic
    fun install(provider: LaunchProvider) {
        impl = provider
    }

    @JvmStatic
    fun notifyChanged() {
        revision.intValue++
    }

    fun provider(): LaunchProvider? = impl
}

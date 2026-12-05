package com.liyue.mctoolbox.home

import androidx.compose.runtime.mutableIntStateOf

/** 一个游戏实例（基岩版安装）的只读快照，工具箱侧展示用。 */
data class InstanceInfo(
    val key: String,
    val versionCode: String,
    val displayName: String,
    val installed: Boolean,
    val selected: Boolean,
    val needsRepair: Boolean,
)

/**
 * 启动器实例数据的桥。
 *
 * toolbox / feature 模块编译期不能引用 `org.levimc.launcher.*`，所以由 `:app` 在 Application 里装一个
 * 实现（`LauncherInstanceProvider`），工具箱只认这个接口。
 */
interface InstanceProvider {
    /** 当前所有实例；数据未就绪时返回空列表。 */
    fun list(): List<InstanceInfo>

    /** 选中一个实例（点击即选中，下次启动游戏用它）。 */
    fun select(key: String)

    /** 打开启动器的实例设置页。 */
    fun openSettings(key: String)

    /** 打开启动器的完整实例页（搜索、排序、批量备份、导入备份）。 */
    fun openAdvanced()

    /** 拉起安装包导入流程。 */
    fun startImportApk()
}

object InstanceBridge {
    @Volatile
    private var impl: InstanceProvider? = null

    /** 每次数据变化 +1，Compose 侧读 `revision.intValue` 触发重组。 */
    val revision = mutableIntStateOf(0)

    @JvmStatic
    fun install(provider: InstanceProvider) {
        impl = provider
    }

    @JvmStatic
    fun notifyChanged() {
        revision.intValue++
    }

    fun provider(): InstanceProvider? = impl
}

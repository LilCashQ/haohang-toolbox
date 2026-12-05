package org.levimc.launcher

import dagger.hilt.android.HiltAndroidApp
import org.levimc.launcher.core.minecraft.LauncherApplication

/**
 * 合并后的应用入口：保留启动器的 Application 初始化（FeatureSettings / CrashReporter /
 * NewsNotificationHelper / LogcatOverlayManager），再叠加 Hilt 依赖注入。
 */
@HiltAndroidApp
class HaoHangApp : LauncherApplication() {
    override fun onCreate() {
        super.onCreate()
        // 只保留简体中文：应用语言固定为中文，不跟随系统语言。
        androidx.appcompat.app.AppCompatDelegate.setApplicationLocales(
            androidx.core.os.LocaleListCompat.forLanguageTags("zh-CN"),
        )
        // 把启动器的实例数据接到工具箱「启动游戏」页。
        com.liyue.mctoolbox.home.InstanceBridge.install(
            org.levimc.launcher.core.versions.LauncherInstanceProvider(this),
        )
        // 把启动器「启动」页的能力（当前实例、启动游戏、模组、内容统计、账号）接到工具箱。
        com.liyue.mctoolbox.home.LaunchBridge.install(
            org.levimc.launcher.core.launch.LauncherLaunchProvider(this),
        )
    }
}

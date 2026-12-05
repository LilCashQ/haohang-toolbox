package org.levimc.launcher.core.crash

import android.app.Application
import android.content.Context

/**
 * 浩航启动器：上游这里接的是 Firebase Crashlytics + xCrash。
 * 品牌分支去掉了 Firebase（构建不带 google-services.json），这里保留同名接口，
 * 行为降级为空操作，调用点不需要改动。
 */
object CrashReporter {
    @JvmStatic
    fun init(app: Application) = Unit

    @JvmStatic
    fun isHandlingCrash(): Boolean = false

    @JvmStatic
    fun sendUnsentReports() = Unit

    @JvmStatic
    fun refreshCrashlyticsCollection(context: Context) = Unit

    @JvmStatic
    fun setCollectionEnabled(enabled: Boolean) = Unit

    @JvmStatic
    fun log(message: String) = Unit

    @JvmStatic
    fun setCustomKey(key: String, value: String) = Unit

    @JvmStatic
    fun recordException(throwable: Throwable) = Unit
}

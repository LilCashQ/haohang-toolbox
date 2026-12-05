package org.levimc.launcher.core.news;

/**
 * 浩航启动器：上游用 Firebase Cloud Messaging 推送公告。
 * 品牌分支去掉了 Firebase，这里保留类名与静态入口，行为为空。
 */
public class LauncherNewsMessagingService {
    public static void onNewToken(String token) {
    }

    public static void handleMessage(String title, String body) {
    }
}

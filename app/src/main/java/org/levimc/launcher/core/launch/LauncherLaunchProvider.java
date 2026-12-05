package org.levimc.launcher.core.launch;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.text.TextUtils;

import com.liyue.mctoolbox.home.InstanceBridge;
import com.liyue.mctoolbox.home.LaunchBridge;
import com.liyue.mctoolbox.home.LaunchProvider;
import com.liyue.mctoolbox.home.LaunchStatus;

import org.levimc.launcher.core.auth.MsftAccountStore;
import org.levimc.launcher.core.content.ContentManager;
import org.levimc.launcher.core.mods.Mod;
import org.levimc.launcher.core.mods.ModManager;
import org.levimc.launcher.core.versions.GameVersion;
import org.levimc.launcher.core.versions.VersionManager;
import org.levimc.launcher.settings.FeatureSettings;
import org.levimc.launcher.ui.activities.AccountsActivity;
import org.levimc.launcher.ui.activities.ContentListActivity;
import org.levimc.launcher.ui.activities.ContentManagementActivity;
import org.levimc.launcher.ui.activities.CurseForgeActivity;
import org.levimc.launcher.ui.activities.MainActivity;
import org.levimc.launcher.ui.activities.ModsFullscreenActivity;
import org.levimc.launcher.ui.activities.QuickLaunchActivity;
import org.levimc.launcher.util.LauncherStorage;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * 把启动器原来「启动」页的能力（当前实例、启动游戏、已启用模组、内容统计、账号）
 * 通过 LaunchBridge 暴露给工具箱的「启动游戏」页。
 */
public class LauncherLaunchProvider implements LaunchProvider {

    /** 工具箱点「开始游戏」时交给 MainActivity 的标记。 */
    public static final String EXTRA_AUTO_LAUNCH = "com.liyue.launcher.extra.AUTO_LAUNCH";

    private final Context appContext;

    private boolean contentObserversAttached;
    private String contentVersionKey = "";
    private String contentBaseDir = "";
    private int worlds;
    private int resourcePacks;
    private int behaviorPacks;

    public LauncherLaunchProvider(Context context) {
        this.appContext = context.getApplicationContext();
        FeatureSettings.init(appContext);
    }

    // ---------------------------------------------------------------- 版本

    private VersionManager manager() {
        VersionManager m = VersionManager.getIfInitialized();
        if (m == null) {
            VersionManager.initializeAsync(appContext, ready -> {
                InstanceBridge.notifyChanged();
                LaunchBridge.notifyChanged();
            });
        }
        return m;
    }

    private static String keyOf(GameVersion v) {
        if (v == null) return "";
        if (!TextUtils.isEmpty(v.directoryName)) return v.directoryName;
        return v.versionCode + "|" + v.displayName;
    }

    /** 与旧 MainActivity.getInstanceDisplayName 一致：去掉结尾的 " (versionCode)"。 */
    private static String displayName(GameVersion v) {
        if (v == null) return "";
        String name = stripVersionSuffix(v.displayName, v.versionCode);
        if (TextUtils.isEmpty(name)) name = v.directoryName;
        if (TextUtils.isEmpty(name)) name = v.versionCode;
        return name == null ? "" : name;
    }

    private static String stripVersionSuffix(String name, String versionCode) {
        if (name == null || versionCode == null) return name;
        String suffix = " (" + versionCode + ")";
        if (name.endsWith(suffix)) {
            return name.substring(0, name.length() - suffix.length()).trim();
        }
        return name;
    }

    // ---------------------------------------------------------------- 状态

    @Override
    public boolean isReady() {
        return manager() != null;
    }

    @Override
    public LaunchStatus status() {
        VersionManager vm = manager();
        if (vm == null) return null;

        GameVersion selected = vm.getSelectedVersion();
        List<String> mods = enabledMods(selected);
        syncContent(selected);

        MsftAccountStore.MsftAccount account = MsftAccountStore.getActive(appContext);
        String accountName = "";
        boolean signedIn = false;
        if (account != null) {
            if (!TextUtils.isEmpty(account.minecraftUsername)) {
                accountName = account.minecraftUsername;
                signedIn = true;
            } else if (!TextUtils.isEmpty(account.xboxGamertag)) {
                accountName = account.xboxGamertag;
            }
        }

        return new LaunchStatus(
                true,
                keyOf(selected),
                displayName(selected),
                selected != null && selected.versionCode != null ? selected.versionCode : "",
                selected != null && selected.isInstalled,
                selected != null && selected.needsRepair,
                mods,
                worlds,
                resourcePacks,
                behaviorPacks,
                accountName,
                signedIn
        );
    }

    private List<String> enabledMods(GameVersion selected) {
        List<String> out = new ArrayList<>();
        if (selected == null) return out;
        try {
            ModManager mm = ModManager.getInstance();
            if (mm == null) return out;
            mm.setCurrentVersion(selected);
            List<Mod> mods = mm.getMods();
            if (mods == null) return out;
            for (Mod mod : mods) {
                if (mod == null || !mod.isEnabled()) continue;
                String name = mod.getDisplayName();
                out.add(TextUtils.isEmpty(name) ? String.valueOf(mod.getFileName()) : name);
            }
        } catch (Throwable ignored) {
            // 模组目录读不到时按空列表处理，不影响启动页其它内容
        }
        return out;
    }

    private void syncContent(GameVersion version) {
        ContentManager cm = ContentManager.getInstance(appContext);
        if (!contentObserversAttached) {
            contentObserversAttached = true;
            cm.getWorldsLiveData().observeForever(list -> {
                int n = list == null ? 0 : list.size();
                if (n != worlds) {
                    worlds = n;
                    LaunchBridge.notifyChanged();
                }
            });
            cm.getResourcePacksLiveData().observeForever(list -> {
                int n = list == null ? 0 : list.size();
                if (n != resourcePacks) {
                    resourcePacks = n;
                    LaunchBridge.notifyChanged();
                }
            });
            cm.getBehaviorPacksLiveData().observeForever(list -> {
                int n = list == null ? 0 : list.size();
                if (n != behaviorPacks) {
                    behaviorPacks = n;
                    LaunchBridge.notifyChanged();
                }
            });
        }
        if (version == null) return;

        String key = keyOf(version) + "|" + version.versionIsolation;
        if (!key.equals(contentVersionKey)) {
            contentVersionKey = key;
            cm.setCurrentVersion(version);
        }

        String base = contentBaseDir(version);
        if (base != null && !base.equals(contentBaseDir)) {
            contentBaseDir = base;
            cm.setStorageDirectories(
                    new File(base, "minecraftWorlds"),
                    new File(base, "resource_packs"),
                    new File(base, "behavior_packs"),
                    new File(base, "skin_packs"),
                    new File(base, "Screenshots"),
                    new File(base, "minecraftpe")
            );
        }
    }

    private String contentBaseDir(GameVersion version) {
        try {
            SharedPreferences cmPrefs = appContext.getSharedPreferences("content_management", Context.MODE_PRIVATE);
            String savedType = cmPrefs.getString("storage_type", "INTERNAL");
            FeatureSettings.StorageType storageType;
            try {
                storageType = FeatureSettings.StorageType.valueOf(savedType);
            } catch (IllegalArgumentException e) {
                storageType = FeatureSettings.StorageType.INTERNAL;
            }
            storageType = LauncherStorage.normalizeContentStorageType(storageType, version.versionIsolation);
            File dir = LauncherStorage.getContentGameDataDir(appContext, version.getStorageProfileId(), storageType);
            return dir == null ? null : dir.getAbsolutePath();
        } catch (Throwable ignored) {
            return null;
        }
    }

    // ---------------------------------------------------------------- 动作

    @Override
    public String launch() {
        VersionManager vm = manager();
        if (vm == null) return "启动器还在准备，稍等一下再点";
        Intent intent = new Intent(appContext, MainActivity.class);
        intent.putExtra(EXTRA_AUTO_LAUNCH, true);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            appContext.startActivity(intent);
        } catch (Exception e) {
            String msg = e.getMessage();
            return TextUtils.isEmpty(msg) ? "打不开启动流程" : msg;
        }
        return null;
    }

    @Override
    public void openMods() {
        start(new Intent(appContext, ModsFullscreenActivity.class));
    }

    @Override
    public void openContent() {
        if (!hasInstance()) return;
        start(new Intent(appContext, ContentManagementActivity.class));
    }

    @Override
    public void openContentList(int type) {
        if (!hasInstance()) return;
        Intent intent = new Intent(appContext, ContentListActivity.class);
        intent.putExtra(ContentListActivity.EXTRA_CONTENT_TYPE, type);
        start(intent);
    }

    @Override
    public void openAccounts() {
        start(new Intent(appContext, AccountsActivity.class));
    }

    @Override
    public void openCurseForge() {
        start(new Intent(appContext, CurseForgeActivity.class));
    }

    @Override
    public void openQuickLaunch() {
        start(new Intent(appContext, QuickLaunchActivity.class));
    }

    private boolean hasInstance() {
        VersionManager vm = manager();
        return vm != null && vm.getSelectedVersion() != null;
    }

    private void start(Intent intent) {
        if (intent == null) return;
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            appContext.startActivity(intent);
        } catch (Throwable ignored) {
        }
    }
}

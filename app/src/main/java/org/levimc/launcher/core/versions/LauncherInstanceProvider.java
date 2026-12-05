package org.levimc.launcher.core.versions;

import android.content.Context;
import android.content.Intent;

import com.liyue.mctoolbox.home.InstanceBridge;
import com.liyue.mctoolbox.home.InstanceInfo;
import com.liyue.mctoolbox.home.InstanceProvider;

import org.levimc.launcher.ui.activities.ImportApkActivity;
import org.levimc.launcher.ui.activities.InstanceSettingsActivity;
import org.levimc.launcher.ui.activities.InstancesActivity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** 把启动器的实例数据接到工具箱「启动游戏」页。 */
public class LauncherInstanceProvider implements InstanceProvider {
    private final Context appContext;

    public LauncherInstanceProvider(Context context) {
        this.appContext = context.getApplicationContext();
    }

    private static String keyOf(GameVersion v) {
        if (v == null) return "";
        if (v.directoryName != null && !v.directoryName.isEmpty()) return v.directoryName;
        return v.versionCode + "|" + v.displayName;
    }

    /** 数据还没初始化时后台初始化一次，完成后通知工具箱刷新。 */
    private VersionManager manager() {
        VersionManager m = VersionManager.getIfInitialized();
        if (m == null) {
            VersionManager.initializeAsync(appContext, ready -> InstanceBridge.notifyChanged());
        }
        return m;
    }

    private List<GameVersion> all(VersionManager vm) {
        List<GameVersion> list = new ArrayList<>();
        List<GameVersion> installed = vm.getInstalledVersions();
        if (installed != null) list.addAll(installed);
        List<GameVersion> custom = vm.getCustomVersions();
        if (custom != null) list.addAll(custom);
        Collections.sort(list, (a, b) -> {
            String va = a.versionCode != null ? a.versionCode : "";
            String vb = b.versionCode != null ? b.versionCode : "";
            return vb.compareTo(va);
        });
        return list;
    }

    private GameVersion find(VersionManager vm, String key) {
        for (GameVersion v : all(vm)) {
            if (keyOf(v).equals(key)) return v;
        }
        return null;
    }

    @Override
    public List<InstanceInfo> list() {
        VersionManager vm = manager();
        List<InstanceInfo> out = new ArrayList<>();
        if (vm == null) return out;
        String selectedKey = keyOf(vm.getSelectedVersion());
        for (GameVersion v : all(vm)) {
            out.add(new InstanceInfo(
                    keyOf(v),
                    v.versionCode != null ? v.versionCode : "",
                    v.displayName != null ? v.displayName : "",
                    v.isInstalled,
                    keyOf(v).equals(selectedKey),
                    v.needsRepair));
        }
        return out;
    }

    @Override
    public void select(String key) {
        VersionManager vm = manager();
        if (vm == null) return;
        GameVersion v = find(vm, key);
        if (v == null) return;
        vm.selectVersion(v);
        InstanceBridge.notifyChanged();
    }

    @Override
    public void openSettings(String key) {
        VersionManager vm = manager();
        if (vm == null) return;
        GameVersion v = find(vm, key);
        if (v == null) return;
        Intent intent = new Intent(appContext, InstanceSettingsActivity.class);
        intent.putExtra("version", v);
        intent.putExtra("from_shell", true);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        appContext.startActivity(intent);
    }

    @Override
    public void openAdvanced() {
        Intent intent = new Intent(appContext, InstancesActivity.class);
        intent.putExtra("from_shell", true);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        appContext.startActivity(intent);
    }

    @Override
    public void startImportApk() {
        Intent intent = new Intent(appContext, ImportApkActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        appContext.startActivity(intent);
    }
}

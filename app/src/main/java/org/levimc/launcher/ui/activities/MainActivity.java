package org.levimc.launcher.ui.activities;

import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.view.ViewTreeObserver;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.ViewModelProvider;

import org.levimc.launcher.R;
import org.levimc.launcher.core.auth.MsftAccountStore;
import org.levimc.launcher.core.launch.LauncherLaunchProvider;
import org.levimc.launcher.core.minecraft.LaunchTrace;
import org.levimc.launcher.core.minecraft.MinecraftImportIntents;
import org.levimc.launcher.core.minecraft.MinecraftLauncher;
import org.levimc.launcher.core.mods.FileHandler;
import org.levimc.launcher.core.news.ChangelogManager;
import org.levimc.launcher.core.versions.GameVersion;
import org.levimc.launcher.core.versions.VersionManager;
import org.levimc.launcher.settings.FeatureSettings;
import org.levimc.launcher.ui.dialogs.CustomAlertDialog;
import org.levimc.launcher.ui.views.MainViewModel;
import org.levimc.launcher.ui.views.MainViewModelFactory;
import org.levimc.launcher.util.InstanceShortcutManager;
import org.levimc.launcher.util.PermissionsHandler;
import org.levimc.launcher.util.ResourcepackHandler;
import org.levimc.launcher.util.UIHelper;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.levimc.launcher.core.minecraft.MinecraftProcessRestarterKt.ACTION_MAIN_ACTIVITY_FIRST_DRAWN;
import static org.levimc.launcher.core.minecraft.MinecraftProcessRestarterKt.EXTRA_CLOSE_RESTART_ACTIVITY_ON_FIRST_DRAW;

/**
 * 启动器原来的「启动」页已经搬进工具箱（com.liyue.mctoolbox.MainActivity 的「启动游戏」页）。
 * 这里只留后台职责：接外部 Intent（实例快捷方式、minecraft:// URI、文件导入）、走 EULA，
 * 真正把游戏拉起来，然后回到工具箱。本 Activity 不再有任何界面。
 */
public class MainActivity extends BaseActivity {

    private static final String SHELL_ACTIVITY = "com.liyue.mctoolbox.MainActivity";

    private View root;
    private MinecraftLauncher minecraftLauncher;
    private FileHandler fileHandler;
    private MainViewModel viewModel;
    private VersionManager versionManager;
    private ActivityResultLauncher<Intent> permissionResultLauncher;
    private PermissionsHandler permissionsHandler;
    private ExecutorService resourcepackExecutor;
    private boolean launcherInitialized;
    private boolean postEulaFlowRunning;

    @Override
    protected boolean shouldSkipNavBar() {
        return true;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        root = new View(this);
        root.setBackgroundColor(ContextCompat.getColor(this, R.color.background));
        setContentView(root);

        closeLauncherRestartAfterFirstDraw();

        permissionResultLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (permissionsHandler != null) {
                        permissionsHandler.onActivityResult(result.getResultCode(), result.getData());
                    }
                });
        permissionsHandler = PermissionsHandler.getInstance();
        permissionsHandler.setActivity(this, permissionResultLauncher);

        FeatureSettings.init(getApplicationContext());
        showEulaIfNeeded();
        root.post(this::showPostEulaFlow);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleVersionDependentIntent();
    }

    @Override
    protected void onDestroy() {
        if (resourcepackExecutor != null) {
            resourcepackExecutor.shutdownNow();
            resourcepackExecutor = null;
        }
        super.onDestroy();
    }

    /** 无界面跳板：左上角返回键直接回工具箱。 */
    @Override
    protected boolean onNavBackPressed() {
        goToShellAndFinish();
        return true;
    }

    // ---------------------------------------------------------------- 启动器重启握手

    private void closeLauncherRestartAfterFirstDraw() {
        Intent intent = getIntent();
        if (intent == null || !intent.getBooleanExtra(EXTRA_CLOSE_RESTART_ACTIVITY_ON_FIRST_DRAW, false)) {
            return;
        }
        intent.removeExtra(EXTRA_CLOSE_RESTART_ACTIVITY_ON_FIRST_DRAW);
        setIntent(intent);

        final View decor = root;
        decor.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
            @Override
            public boolean onPreDraw() {
                decor.getViewTreeObserver().removeOnPreDrawListener(this);
                decor.post(() -> {
                    hideSystemUI();
                    sendBroadcast(new Intent(ACTION_MAIN_ACTIVITY_FIRST_DRAWN).setPackage(getPackageName()));
                });
                return true;
            }
        });
    }

    // ---------------------------------------------------------------- 初始化

    private void showPostEulaFlow() {
        SharedPreferences prefs = getSharedPreferences("LauncherPrefs", MODE_PRIVATE);
        if (!prefs.getBoolean("eula_accepted", false) || postEulaFlowRunning || launcherInitialized) return;
        if (isFinishing() || isDestroyed()) return;
        if (isInstanceShortcutIntent()) {
            initializeLauncher();
            return;
        }
        postEulaFlowRunning = true;
        ChangelogManager.showIfNeeded(this, () -> {
            postEulaFlowRunning = false;
            initializeLauncher();
        });
    }

    private boolean isInstanceShortcutIntent() {
        Intent intent = getIntent();
        return intent != null && InstanceShortcutManager.ACTION_LAUNCH_INSTANCE.equals(intent.getAction());
    }

    private void showEulaIfNeeded() {
        SharedPreferences prefs = getSharedPreferences("LauncherPrefs", MODE_PRIVATE);
        if (!prefs.getBoolean("eula_accepted", false)) {
            showEulaDialog();
        }
    }

    private void showEulaDialog() {
        CustomAlertDialog dia = new CustomAlertDialog(this)
                .setTitleText(getString(R.string.eula_title))
                .setMessage(getString(R.string.eula_message))
                .setUseBorderedBackground(true)
                .setBlurBackground(true)
                .setPositiveButton(getString(R.string.eula_agree), v -> {
                    getSharedPreferences("LauncherPrefs", MODE_PRIVATE)
                            .edit().putBoolean("eula_accepted", true).apply();
                    root.postDelayed(this::showPostEulaFlow, 220L);
                })
                .setNegativeButton(getString(R.string.eula_exit), v -> finishAffinity());
        dia.setCancelable(false);
        dia.show();
    }

    private void initializeLauncher() {
        if (launcherInitialized) return;
        launcherInitialized = true;
        minecraftLauncher = new MinecraftLauncher(this);
        viewModel = new ViewModelProvider(this, new MainViewModelFactory(getApplication())).get(MainViewModel.class);
        initializeVersionManager();
    }

    private void initializeVersionManager() {
        versionManager = VersionManager.getIfInitialized();
        if (versionManager != null) {
            onVersionManagerReady();
            return;
        }
        VersionManager.initializeAsync(this, manager -> runOnUiThread(() -> {
            if (isFinishing() || isDestroyed()) return;
            versionManager = manager;
            onVersionManagerReady();
        }));
    }

    private void onVersionManagerReady() {
        if (versionManager == null) return;
        fileHandler = new FileHandler(this, viewModel, versionManager);
        updateViewModelVersion();
        repairNeededVersions();

        if (handleInstanceShortcutLaunch()) return;
        if (handleAutoLaunch()) return;
        if (!hasWorkIntent()) {
            goToShellAndFinish();
            return;
        }
        handleVersionDependentIntent();
    }

    private void updateViewModelVersion() {
        if (viewModel == null || versionManager == null) return;
        viewModel.setCurrentVersion(versionManager.getSelectedVersion());
    }

    private void repairNeededVersions() {
        GameVersion selected = versionManager != null ? versionManager.getSelectedVersion() : null;
        if (selected != null && selected.needsRepair) {
            VersionManager.attemptRepairLibs(this, selected);
        }
    }

    // ---------------------------------------------------------------- Intent 路由

    private boolean hasWorkIntent() {
        Intent intent = getIntent();
        if (intent == null) return false;
        if (InstanceShortcutManager.ACTION_LAUNCH_INSTANCE.equals(intent.getAction())) return true;
        if (intent.getBooleanExtra(LauncherLaunchProvider.EXTRA_AUTO_LAUNCH, false)) return true;
        if (intent.getBooleanExtra("LAUNCH_WITH_URI", false)) return true;
        if (MinecraftImportIntents.isMinecraftResourceIntent(this, intent)) return true;
        if (intent.getData() != null) return true;
        if (intent.hasExtra(Intent.EXTRA_STREAM)) return true;
        return intent.hasExtra("MINECRAFT_URI");
    }

    private void handleVersionDependentIntent() {
        if (versionManager == null || fileHandler == null) return;
        if (handleInstanceShortcutLaunch()) return;
        if (handleAutoLaunch()) return;
        if (!forwardIncomingMinecraftResourceToRunningGame()) {
            checkResourcepack();
            if (handleIncomingFiles()) return;
        } else {
            goToShellAndFinish();
            return;
        }
        if (handleMinecraftUriLaunch()) return;
        goToShellAndFinish();
    }

    private boolean handleInstanceShortcutLaunch() {
        Intent intent = getIntent();
        if (intent == null || !InstanceShortcutManager.ACTION_LAUNCH_INSTANCE.equals(intent.getAction())) {
            return false;
        }
        if (versionManager == null) return true;

        String type = intent.getStringExtra(InstanceShortcutManager.EXTRA_INSTANCE_TYPE);
        String key = intent.getStringExtra(InstanceShortcutManager.EXTRA_INSTANCE_KEY);
        intent.setAction(null);
        intent.removeExtra(InstanceShortcutManager.EXTRA_INSTANCE_TYPE);
        intent.removeExtra(InstanceShortcutManager.EXTRA_INSTANCE_KEY);
        setIntent(intent);

        GameVersion target = findShortcutVersion(type, key);
        if (target == null) {
            UIHelper.showToast(this, getString(R.string.instance_shortcut_missing));
            goToShellAndFinish();
            return true;
        }

        versionManager.selectVersion(target);
        setTextMinecraftVersion();
        updateViewModelVersion();
        if (viewModel != null) viewModel.refreshMods();
        root.post(this::performActualLaunch);
        return true;
    }

    private GameVersion findShortcutVersion(String type, String key) {
        if (versionManager == null || key == null) return null;
        if (InstanceShortcutManager.TYPE_INSTALLED.equals(type)) {
            List<GameVersion> installed = versionManager.getInstalledVersions();
            if (installed == null) return null;
            for (GameVersion v : installed) {
                if (v != null && key.equals(v.packageName)) return v;
            }
        } else if (InstanceShortcutManager.TYPE_CUSTOM.equals(type)) {
            List<GameVersion> custom = versionManager.getCustomVersions();
            if (custom == null) return null;
            for (GameVersion v : custom) {
                if (v != null && key.equals(v.directoryName)) return v;
            }
        }
        return null;
    }

    /** 工具箱「开始游戏」按钮：直接走启动流程。 */
    private boolean handleAutoLaunch() {
        Intent intent = getIntent();
        if (intent == null || !intent.getBooleanExtra(LauncherLaunchProvider.EXTRA_AUTO_LAUNCH, false)) {
            return false;
        }
        intent.removeExtra(LauncherLaunchProvider.EXTRA_AUTO_LAUNCH);
        setIntent(intent);

        GameVersion version = versionManager != null ? versionManager.getSelectedVersion() : null;
        if (version == null) {
            // 没有实例时回到工具箱，由「启动游戏」页自己显示空状态
            goToShellAndFinish();
            return true;
        }
        root.post(this::performActualLaunch);
        return true;
    }

    private boolean handleMinecraftUriLaunch() {
        Intent intent = getIntent();
        if (intent == null || !intent.getBooleanExtra("LAUNCH_WITH_URI", false)) return false;
        intent.removeExtra("LAUNCH_WITH_URI");
        setIntent(intent);
        root.post(this::launchGame);
        return true;
    }

    private void checkResourcepack() {
        if (minecraftLauncher == null) return;
        if (resourcepackExecutor == null) {
            resourcepackExecutor = Executors.newSingleThreadExecutor();
        }
        new ResourcepackHandler(this, minecraftLauncher, resourcepackExecutor).checkIntentForResourcepack();
    }

    private boolean handleIncomingFiles() {
        if (fileHandler == null) return false;
        Intent intent = getIntent();
        if (intent == null) return false;
        if (MinecraftImportIntents.isMinecraftResourceIntent(this, intent)) return false;
        Uri data = intent.getData();
        if (data != null && "minecraft".equals(data.getScheme())) return false;
        if (data == null && !intent.hasExtra(Intent.EXTRA_STREAM)) return false;

        fileHandler.processIncomingFilesWithConfirmation(intent, new FileHandler.FileOperationCallback() {
            @Override
            public void onSuccess(int processedFiles) {
                if (processedFiles > 0) {
                    UIHelper.showToast(MainActivity.this, getString(R.string.files_processed, processedFiles));
                }
                goToShellAndFinish();
            }

            @Override
            public void onError(String errorMessage) {
                if (!TextUtils.isEmpty(errorMessage)) {
                    UIHelper.showToast(MainActivity.this, errorMessage);
                }
                goToShellAndFinish();
            }

            @Override
            public void onProgressUpdate(int progress) {
                // 无界面，不显示进度
            }
        }, false);
        return true;
    }

    private boolean forwardIncomingMinecraftResourceToRunningGame() {
        Intent intent = getIntent();
        if (intent == null) return false;
        if (!MinecraftImportIntents.isMinecraftResourceIntent(this, intent)) return false;
        if (!MinecraftImportIntents.forwardToRunningMinecraft(this, intent)) return false;
        clearIncomingIntent();
        return true;
    }

    private void clearIncomingIntent() {
        setIntent(new Intent(this, MainActivity.class));
    }

    // ---------------------------------------------------------------- 启动游戏

    private void launchGame() {
        if (versionManager == null) {
            goToShellAndFinish();
            return;
        }
        performActualLaunch();
    }

    private void performActualLaunch() {
        LaunchTrace trace = LaunchTrace.create(null);
        trace.milestone("Launch requested");

        GameVersion version = versionManager != null ? versionManager.getSelectedVersion() : null;
        if (version == null) {
            trace.warning("Launch cancelled", "No version selected");
            goToShellAndFinish();
            return;
        }

        if (FeatureSettings.getInstance().isLauncherManagedMcLoginEnabled()) {
            MsftAccountStore.MsftAccount active = getActiveAccount();
            if (active == null || TextUtils.isEmpty(active.minecraftUsername)) {
                new CustomAlertDialog(this)
                        .setTitleText(getString(R.string.dialog_title_login_required))
                        .setMessage(getString(R.string.dialog_message_login_required))
                        .setUseBorderedBackground(true)
                        .setBlurBackground(true)
                        .setPositiveButton(getString(R.string.go_to_accounts), v -> {
                            startActivity(new Intent(this, AccountsActivity.class));
                            goToShellAndFinish();
                        })
                        .setNegativeButton(getString(R.string.disable_launcher_login_and_continue), v -> goToShellAndFinish())
                        .show();
                return;
            }
        }

        trace.mark("Launch preflight completed", version.directoryName + " " + version.versionCode);
        try {
            Intent launchIntent = createMinecraftLaunchIntent();
            launchIntent.putExtra(LaunchTrace.EXTRA_SESSION_ID, trace.getSessionId());
            launchIntent.putExtra(LaunchTrace.EXTRA_STARTED_ELAPSED_MS,
                    android.os.SystemClock.elapsedRealtime() - trace.elapsedMs());
            minecraftLauncher.launch(launchIntent, version, new MinecraftLauncher.LaunchCallback() {
                @Override
                public void onLaunchStarted() {
                    trace.milestone("Loading screen requested");
                    finish();
                }

                @Override
                public void onLaunchFailed(Exception e) {
                    trace.error("Launch failed before loading screen", e != null ? e.getMessage() : null);
                    runOnUiThread(MainActivity.this::goToShellAndFinish);
                }
            });
        } catch (Exception e) {
            trace.error("Launch failed", e.getMessage());
            UIHelper.showToast(this, getString(R.string.dialog_message_launch_failed, String.valueOf(e.getMessage())));
            goToShellAndFinish();
        }
    }

    private Intent createMinecraftLaunchIntent() {
        Intent launchIntent = new Intent();
        Intent sourceIntent = getIntent();
        if (sourceIntent == null) return launchIntent;

        String minecraftUri = sourceIntent.getStringExtra("MINECRAFT_URI");
        Uri sourceData = sourceIntent.getData();
        if (sourceData != null && "minecraft".equals(sourceData.getScheme())) {
            launchIntent.setAction(Intent.ACTION_VIEW);
            launchIntent.setData(sourceData);
        } else if (minecraftUri != null) {
            Uri parsed = Uri.parse(minecraftUri);
            if ("minecraft".equals(parsed.getScheme())) {
                launchIntent.setAction(Intent.ACTION_VIEW);
                launchIntent.setData(parsed);
            }
        }
        if (minecraftUri != null) {
            launchIntent.putExtra("MINECRAFT_URI", minecraftUri);
        }
        if (sourceIntent.hasExtra("MINECRAFT_URI_ACTION")) {
            launchIntent.putExtra("MINECRAFT_URI_ACTION", sourceIntent.getStringExtra("MINECRAFT_URI_ACTION"));
        }
        return launchIntent;
    }

    private MsftAccountStore.MsftAccount getActiveAccount() {
        try {
            List<MsftAccountStore.MsftAccount> accounts = MsftAccountStore.list(this);
            if (accounts == null) return null;
            for (MsftAccountStore.MsftAccount a : accounts) {
                if (a != null && a.active) return a;
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    // ---------------------------------------------------------------- 回工具箱

    /** 启动器已无界面：任何收尾都回到工具箱的「启动游戏」页。 */
    private void goToShellAndFinish() {
        if (isFinishing() || isDestroyed()) return;
        Intent intent = new Intent();
        intent.setClassName(getPackageName(), SHELL_ACTIVITY);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        try {
            startActivity(intent);
        } catch (Throwable ignored) {
        }
        finish();
    }

    /** VersionManager 修复库成功后回调（activity instanceof MainActivity）。 */
    public void setTextMinecraftVersion() {
        // 无界面：实例名由工具箱「启动游戏」页通过 LaunchBridge 读取
    }
}

package org.levimc.launcher.ui.activities;

import android.content.Intent;
import android.os.Bundle;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.liyue.mctoolbox.home.InstanceBridge;

import org.levimc.launcher.util.ApkImportManager;
import org.levimc.launcher.util.StorageAccess;

/**
 * 工具箱「导入安装包」的透明跳板：拉起文件选择器，把结果交给 {@link ApkImportManager}。
 *
 * ApkImportManager 需要 AppCompatActivity（它用 support FragmentManager 弹确认框），而工具箱外壳是
 * ComponentActivity，所以单独开这一个页面。导入完成后通知工具箱刷新实例列表并结束自己。
 */
public class ImportApkActivity extends AppCompatActivity {
    private ApkImportManager importManager;

    private final ActivityResultLauncher<Intent> apkPicker = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (importManager != null) {
                    importManager.handleActivityResult(result.getResultCode(), result.getData());
                } else {
                    finish();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        importManager = new ApkImportManager(this, null);
        importManager.setOnImportCompleteListener(() -> {
            InstanceBridge.notifyChanged();
            finish();
        });
        apkPicker.launch(StorageAccess.downloadsPicker(false));
    }
}

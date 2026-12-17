package com.screenrotation.app;

import android.app.Activity;
import android.content.Intent;
import android.content.res.Configuration;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    private static final String THEME_PREFERENCES = "theme_preferences";
    private static final String THEME_KEY = "theme";
    private static final String THEME_LIGHT = "light";
    private static final String THEME_DARK = "dark";
    private static final String THEME_SYSTEM = "system";
    private static final String ROTATION_PREFERENCES = "rotation_preferences";
    private static final String R_PORTRAIT_KEY = "r_portrait_enabled";
    private static final String FORCE_R_PORTRAIT_KEY = "force_r_portrait_enabled";
    private static final String PREVIOUS_USER_ROTATION_KEY = "previous_user_rotation";
    private static final String PREVIOUS_AUTO_ROTATION_KEY = "previous_auto_rotation";
    private static final String LAUNCH_ACTION_KEY = "launch_action";
    private static final String LAUNCH_FORCE_R_PORTRAIT = "force_r_portrait";
    private static final String LAUNCH_R_PORTRAIT = "r_portrait";
    private static final String LAUNCH_NONE = "none";
    private static final int R_PORTRAIT_ROTATION = 2;
    private static final int WRITE_ACTION_NONE = 0;
    private static final int WRITE_ACTION_AUTO_ENABLE = 1;
    private static final int WRITE_ACTION_AUTO_DISABLE = 2;
    private static final int WRITE_ACTION_R_PORTRAIT_ENABLE = 3;
    private static final int WRITE_ACTION_R_PORTRAIT_DISABLE = 4;
    private static final int WRITE_ACTION_FORCE_R_PORTRAIT_ENABLE = 5;

    private Switch autoRotationSwitch;
    private Switch rPortraitSwitch;
    private Switch forceRPortraitSwitch;
    private TextView statusText;
    private TextView rPortraitStatus;
    private TextView forceRPortraitStatus;
    private TextView permissionText;
    private Button permissionButton;
    private Button overlayPermissionButton;
    private boolean waitingForWriteAccess;
    private boolean waitingForOverlayAccess;
    private int pendingWriteAction;
    private boolean entryHandled;
    private boolean openingSettings;
    private boolean stopped;
    private boolean updatingSwitch;
    private boolean updatingRPortraitSwitch;
    private boolean updatingForceRPortraitSwitch;
    private boolean darkTheme;
    private int backgroundColor;
    private int cardColor;
    private int borderColor;
    private int primaryTextColor;
    private int secondaryTextColor;
    private int accentColor;
    private int buttonTextColor;
    private int buttonBackgroundColor;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        waitingForWriteAccess = savedInstanceState != null && savedInstanceState.getBoolean("waiting_for_write_access");
        waitingForOverlayAccess = savedInstanceState != null && savedInstanceState.getBoolean("waiting_for_overlay_access");
        pendingWriteAction = savedInstanceState != null
                ? savedInstanceState.getInt("pending_write_action", WRITE_ACTION_NONE)
                : WRITE_ACTION_NONE;
        entryHandled = savedInstanceState != null && savedInstanceState.getBoolean("entry_handled");
        buildScreen();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        // A second icon tap while already on screen is not a new entry.
        if (stopped) entryHandled = false;
    }

    @Override
    protected void onResume() {
        super.onResume();
        stopped = false;
        openingSettings = false;
        if (waitingForWriteAccess && Settings.System.canWrite(this)) {
            waitingForWriteAccess = false;
            int action = pendingWriteAction;
            pendingWriteAction = WRITE_ACTION_NONE;
            entryHandled = true;
            runWriteAction(action);
        }
        if (waitingForOverlayAccess && Settings.canDrawOverlays(this)) {
            waitingForOverlayAccess = false;
            entryHandled = true;
            setForceRPortraitEnabled(true);
        }
        if (!entryHandled) {
            entryHandled = true;
            handleAppEntry();
        }
        syncRPortraitSetting();
        syncForceRotationService();
        refreshState();
    }

    @Override
    protected void onStop() {
        super.onStop();
        stopped = true;
        // Recreation, our own settings screens and screen-off do not count as leaving the app.
        if (!openingSettings && !isChangingConfigurations()
                && getSystemService(PowerManager.class).isInteractive()) {
            entryHandled = false;
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean("waiting_for_write_access", waitingForWriteAccess);
        outState.putBoolean("waiting_for_overlay_access", waitingForOverlayAccess);
        outState.putInt("pending_write_action", pendingWriteAction);
        outState.putBoolean("entry_handled", entryHandled);
    }

    private void buildScreen() {
        darkTheme = isDarkTheme();
        applyColors(darkTheme);
        getWindow().setStatusBarColor(backgroundColor);
        getWindow().setNavigationBarColor(backgroundColor);
        getWindow().getDecorView().setSystemUiVisibility(darkTheme ? 0
                : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(backgroundColor);

        FrameLayout frame = new FrameLayout(this);
        scroll.addView(frame, new ScrollView.LayoutParams(-1, -1));
        setContentView(scroll);

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(24), dp(32), dp(24), dp(32));
        int maxWidth = Math.min(getResources().getDisplayMetrics().widthPixels - dp(48), dp(560));
        FrameLayout.LayoutParams pageParams = new FrameLayout.LayoutParams(maxWidth, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        frame.addView(page, pageParams);
        scroll.setOnApplyWindowInsetsListener((view, insets) -> {
            page.setPadding(dp(24), dp(32) + insets.getSystemWindowInsetTop(), dp(24),
                    dp(32) + insets.getSystemWindowInsetBottom());
            return insets;
        });

        TextView heading = text("화면 회전", 30, primaryTextColor, Typeface.BOLD);
        page.addView(heading, linear(-1, -2, 0, 0, 0, 12));

        TextView intro = text("자동 회전이 켜진 동안 세로 180°와 가로 방향을 모두 사용할 수 있게 합니다.", 17, secondaryTextColor, Typeface.NORMAL);
        intro.setLineSpacing(dp(4), 1f);
        page.addView(intro, linear(-1, -2, 0, 0, 0, 28));

        LinearLayout themeCard = card();
        themeCard.setOrientation(LinearLayout.VERTICAL);
        themeCard.setPadding(dp(20), dp(16), dp(20), dp(8));
        TextView themeTitle = text("화면 테마", 18, primaryTextColor, Typeface.BOLD);
        themeCard.addView(themeTitle, linear(-1, -2, 0, 0, 0, 4));
        RadioButton lightTheme = themeOption("라이트", THEME_LIGHT);
        RadioButton darkThemeOption = themeOption("다크", THEME_DARK);
        RadioButton systemTheme = themeOption("시스템에 따름", THEME_SYSTEM);
        RadioGroup themeGroup = new RadioGroup(this);
        themeGroup.setOrientation(LinearLayout.VERTICAL);
        themeGroup.addView(lightTheme, linear(-1, -2, 0, 0, 0, 0));
        themeGroup.addView(darkThemeOption, linear(-1, -2, 0, 0, 0, 0));
        themeGroup.addView(systemTheme, linear(-1, -2, 0, 0, 0, 0));
        String selectedThemeValue = selectedTheme();
        themeGroup.check(THEME_LIGHT.equals(selectedThemeValue) ? lightTheme.getId()
                : THEME_DARK.equals(selectedThemeValue) ? darkThemeOption.getId() : systemTheme.getId());
        themeGroup.setOnCheckedChangeListener((group, checkedId) -> {
            RadioButton selected = group.findViewById(checkedId);
            getSharedPreferences(THEME_PREFERENCES, MODE_PRIVATE).edit()
                    .putString(THEME_KEY, (String) selected.getTag()).apply();
            recreate();
        });
        themeCard.addView(themeGroup, linear(-1, -2, 0, 0, 0, 0));
        page.addView(themeCard, linear(-1, -2, 0, 0, 0, 24));

        LinearLayout launchCard = card();
        launchCard.setOrientation(LinearLayout.VERTICAL);
        launchCard.setPadding(dp(20), dp(16), dp(20), dp(8));
        launchCard.addView(text("앱 실행 시 기본 동작", 18, primaryTextColor, Typeface.BOLD), linear(-1, -2, 0, 0, 0, 4));
        TextView launchHint = text("회전 고정이 꺼져 있을 때 앱을 열면 실행합니다. 이미 켜져 있으면 앱을 열 때 꺼집니다.", 15, secondaryTextColor, Typeface.NORMAL);
        launchHint.setLineSpacing(dp(3), 1f);
        launchCard.addView(launchHint, linear(-1, -2, 0, 0, 0, 4));
        RadioButton launchForce = launchOption("강제 R세로", LAUNCH_FORCE_R_PORTRAIT);
        RadioButton launchRPortrait = launchOption("R세로 고정", LAUNCH_R_PORTRAIT);
        RadioButton launchNone = launchOption("자동 실행 안 함", LAUNCH_NONE);
        RadioGroup launchGroup = new RadioGroup(this);
        launchGroup.addView(launchForce, linear(-1, -2, 0, 0, 0, 0));
        launchGroup.addView(launchRPortrait, linear(-1, -2, 0, 0, 0, 0));
        launchGroup.addView(launchNone, linear(-1, -2, 0, 0, 0, 0));
        String selectedLaunchAction = launchAction();
        launchGroup.check(LAUNCH_R_PORTRAIT.equals(selectedLaunchAction) ? launchRPortrait.getId()
                : LAUNCH_NONE.equals(selectedLaunchAction) ? launchNone.getId() : launchForce.getId());
        launchGroup.setOnCheckedChangeListener((group, checkedId) -> {
            RadioButton selected = group.findViewById(checkedId);
            getSharedPreferences(ROTATION_PREFERENCES, MODE_PRIVATE).edit()
                    .putString(LAUNCH_ACTION_KEY, (String) selected.getTag()).apply();
        });
        launchCard.addView(launchGroup, linear(-1, -2, 0, 0, 0, 0));
        page.addView(launchCard, linear(-1, -2, 0, 0, 0, 24));

        LinearLayout rotationCard = card();
        TextView label = text("자동 회전", 19, primaryTextColor, Typeface.BOLD);
        rotationCard.addView(label, linear(0, -2, 0, 0, 0, 0, 1f));
        autoRotationSwitch = new Switch(this);
        autoRotationSwitch.setText("사용");
        autoRotationSwitch.setTextSize(15);
        autoRotationSwitch.setTextColor(primaryTextColor);
        autoRotationSwitch.setContentDescription("자동 회전 사용");
        autoRotationSwitch.setMinHeight(dp(48));
        styleSwitch(autoRotationSwitch);
        rotationCard.addView(autoRotationSwitch, new LinearLayout.LayoutParams(-2, dp(48)));
        autoRotationSwitch.setOnCheckedChangeListener((buttonView, checked) -> {
            if (updatingSwitch) return;
            if (Settings.System.canWrite(this)) {
                setAutoRotation(checked);
            } else {
                requestWriteAccess(checked ? WRITE_ACTION_AUTO_ENABLE : WRITE_ACTION_AUTO_DISABLE);
            }
        });
        page.addView(rotationCard, linear(-1, -2, 0, 0, 0, 16));

        statusText = text("", 15, secondaryTextColor, Typeface.NORMAL);
        statusText.setContentDescription("자동 회전 현재 상태");
        page.addView(statusText, linear(-1, -2, 4, 0, 4, 28));

        LinearLayout rPortraitCard = card();
        rPortraitCard.setOrientation(LinearLayout.VERTICAL);
        rPortraitCard.setPadding(dp(20), dp(16), dp(16), dp(16));
        LinearLayout rPortraitHeader = new LinearLayout(this);
        rPortraitHeader.setGravity(Gravity.CENTER_VERTICAL);
        TextView rPortraitTitle = text("R세로 고정", 18, primaryTextColor, Typeface.BOLD);
        rPortraitHeader.addView(rPortraitTitle, linear(0, -2, 0, 0, 0, 0, 1f));
        rPortraitSwitch = new Switch(this);
        rPortraitSwitch.setText("사용");
        rPortraitSwitch.setTextSize(15);
        rPortraitSwitch.setTextColor(primaryTextColor);
        rPortraitSwitch.setContentDescription("R세로 고정 사용");
        rPortraitSwitch.setMinHeight(dp(48));
        styleSwitch(rPortraitSwitch);
        rPortraitHeader.addView(rPortraitSwitch, new LinearLayout.LayoutParams(-2, dp(48)));
        rPortraitCard.addView(rPortraitHeader, linear(-1, -2, 0, 0, 0, 4));
        rPortraitStatus = text("", 15, secondaryTextColor, Typeface.NORMAL);
        rPortraitStatus.setLineSpacing(dp(3), 1f);
        rPortraitCard.addView(rPortraitStatus, linear(-1, -2, 0, 0, 4, 0));
        rPortraitSwitch.setOnCheckedChangeListener((buttonView, checked) -> {
            if (updatingRPortraitSwitch) return;
            if (Settings.System.canWrite(this)) {
                setRPortraitEnabled(checked);
            } else {
                requestWriteAccess(checked ? WRITE_ACTION_R_PORTRAIT_ENABLE : WRITE_ACTION_R_PORTRAIT_DISABLE);
            }
        });
        page.addView(rPortraitCard, linear(-1, -2, 0, 0, 0, 24));

        LinearLayout forceRPortraitCard = card();
        forceRPortraitCard.setOrientation(LinearLayout.VERTICAL);
        forceRPortraitCard.setPadding(dp(20), dp(16), dp(16), dp(16));
        LinearLayout forceRPortraitHeader = new LinearLayout(this);
        forceRPortraitHeader.setGravity(Gravity.CENTER_VERTICAL);
        TextView forceRPortraitTitle = text("강제 R세로", 18, primaryTextColor, Typeface.BOLD);
        forceRPortraitHeader.addView(forceRPortraitTitle, linear(0, -2, 0, 0, 0, 0, 1f));
        forceRPortraitSwitch = new Switch(this);
        forceRPortraitSwitch.setText("사용");
        forceRPortraitSwitch.setTextSize(15);
        forceRPortraitSwitch.setTextColor(primaryTextColor);
        forceRPortraitSwitch.setContentDescription("강제 R세로 사용");
        forceRPortraitSwitch.setMinHeight(dp(48));
        styleSwitch(forceRPortraitSwitch);
        forceRPortraitHeader.addView(forceRPortraitSwitch, new LinearLayout.LayoutParams(-2, dp(48)));
        forceRPortraitCard.addView(forceRPortraitHeader, linear(-1, -2, 0, 0, 0, 4));
        forceRPortraitStatus = text("", 15, secondaryTextColor, Typeface.NORMAL);
        forceRPortraitStatus.setLineSpacing(dp(3), 1f);
        forceRPortraitCard.addView(forceRPortraitStatus, linear(-1, -2, 0, 0, 4, 0));
        forceRPortraitSwitch.setOnCheckedChangeListener((buttonView, checked) -> {
            if (updatingForceRPortraitSwitch) return;
            setForceRPortraitEnabled(checked);
        });
        page.addView(forceRPortraitCard, linear(-1, -2, 0, 0, 0, 24));

        LinearLayout permissionCard = card();
        permissionCard.setOrientation(LinearLayout.VERTICAL);
        TextView permissionTitle = text("시스템 설정 권한", 18, primaryTextColor, Typeface.BOLD);
        permissionCard.addView(permissionTitle, linear(-1, -2, 0, 0, 0, 8));
        permissionText = text("", 15, secondaryTextColor, Typeface.NORMAL);
        permissionText.setLineSpacing(dp(3), 1f);
        permissionCard.addView(permissionText, linear(-1, -2, 0, 0, 0, 16));
        permissionButton = button("권한 허용");
        permissionButton.setContentDescription("시스템 설정 변경 권한 허용");
        permissionButton.setOnClickListener(view -> requestWriteAccess(WRITE_ACTION_NONE));
        permissionCard.addView(permissionButton, linear(-1, dp(52), 0, 0, 0, 0));
        page.addView(permissionCard, linear(-1, -2, 0, 0, 0, 24));

        LinearLayout overlayPermissionCard = card();
        overlayPermissionCard.setOrientation(LinearLayout.VERTICAL);
        TextView overlayPermissionTitle = text("다른 앱 위에 표시 권한", 18, primaryTextColor, Typeface.BOLD);
        overlayPermissionCard.addView(overlayPermissionTitle, linear(-1, -2, 0, 0, 0, 8));
        TextView overlayPermissionText = text("강제 R세로는 투명 창으로 다른 앱의 회전 고정보다 우선 적용합니다.", 15, secondaryTextColor, Typeface.NORMAL);
        overlayPermissionText.setLineSpacing(dp(3), 1f);
        overlayPermissionCard.addView(overlayPermissionText, linear(-1, -2, 0, 0, 0, 16));
        overlayPermissionButton = button("권한 허용");
        overlayPermissionButton.setContentDescription("다른 앱 위에 표시 권한 허용");
        overlayPermissionButton.setOnClickListener(view -> requestOverlayAccess());
        overlayPermissionCard.addView(overlayPermissionButton, linear(-1, dp(52), 0, 0, 0, 0));
        page.addView(overlayPermissionCard, linear(-1, -2, 0, 0, 0, 24));

        TextView privacyTitle = text("알림과 표시", 18, primaryTextColor, Typeface.BOLD);
        page.addView(privacyTitle, linear(-1, -2, 0, 0, 0, 8));
        TextView privacy = text("기본 R세로는 다른 앱 위에 표시하지 않습니다. 강제 R세로를 켜면 Android가 ‘화면 회전(이)가 다른 앱 위에 표시됨’을 알립니다.", 15, secondaryTextColor, Typeface.NORMAL);
        privacy.setLineSpacing(dp(3), 1f);
        page.addView(privacy, linear(-1, -2, 0, 0, 0, 24));

        TextView limitTitle = text("알아둘 점", 18, primaryTextColor, Typeface.BOLD);
        page.addView(limitTitle, linear(-1, -2, 0, 0, 0, 8));
        TextView limit = text("강제 R세로도 보안 정책이 적용된 일부 앱에서는 동작하지 않을 수 있습니다.", 15, secondaryTextColor, Typeface.NORMAL);
        limit.setLineSpacing(dp(3), 1f);
        page.addView(limit, linear(-1, -2, 0, 0, 0, 24));

        Button displaySettings = button("기기 화면 설정 열기");
        displaySettings.setContentDescription("기기의 화면 설정 열기");
        displaySettings.setOnClickListener(view -> openSettings(new Intent(Settings.ACTION_DISPLAY_SETTINGS)));
        page.addView(displaySettings, linear(-1, dp(52), 0, 0, 0, 0));
    }

    private void handleAppEntry() {
        boolean wasActive = isRotationActive();
        if (wasActive && rPortraitEnabled() && !Settings.System.canWrite(this)) {
            requestWriteAccess(WRITE_ACTION_R_PORTRAIT_DISABLE);
            return;
        }
        // Also clears a saved mode that is no longer in effect, such as after the service was killed.
        if (forceRPortraitEnabled()) setForceRPortraitEnabled(false);
        if (rPortraitEnabled()) setRPortraitEnabled(false);
        if (wasActive) return;

        String action = launchAction();
        if (LAUNCH_FORCE_R_PORTRAIT.equals(action)) {
            setForceRPortraitEnabled(true);
        } else if (LAUNCH_R_PORTRAIT.equals(action)) {
            if (Settings.System.canWrite(this)) {
                setRPortraitEnabled(true);
            } else {
                requestWriteAccess(WRITE_ACTION_R_PORTRAIT_ENABLE);
            }
        }
    }

    private boolean isRotationActive() {
        boolean forceActive = ForceRotationService.isRunning() && Settings.canDrawOverlays(this);
        // USER_ROTATION is not checked: some launchers reset it to 0 when the user goes home.
        boolean rPortraitActive = rPortraitEnabled() && !isAutoRotationEnabled();
        return forceActive || rPortraitActive;
    }

    private void openSettings(Intent intent) {
        openingSettings = true;
        startActivity(intent);
    }

    private void requestWriteAccess(int action) {
        waitingForWriteAccess = true;
        pendingWriteAction = action;
        Intent intent = new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS,
                Uri.parse("package:" + getPackageName()));
        openSettings(intent);
    }

    private void requestOverlayAccess() {
        waitingForOverlayAccess = true;
        Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:" + getPackageName()));
        openSettings(intent);
    }

    private void setAutoRotation(boolean enabled) {
        if (!Settings.System.putInt(getContentResolver(), Settings.System.ACCELEROMETER_ROTATION, enabled ? 1 : 0)) {
            Toast.makeText(this, "자동 회전 설정을 변경하지 못했습니다.", Toast.LENGTH_LONG).show();
        }
        refreshState();
    }

    private void setRPortraitEnabled(boolean enabled) {
        android.content.SharedPreferences preferences = getSharedPreferences(ROTATION_PREFERENCES, MODE_PRIVATE);
        if (enabled) {
            if (forceRPortraitEnabled()) {
                setForceRPortraitEnabled(false);
            }
            int previousRotation = currentUserRotation();
            if (!preferences.getBoolean(R_PORTRAIT_KEY, false)) {
                preferences.edit().putInt(PREVIOUS_USER_ROTATION_KEY, previousRotation)
                        .putBoolean(PREVIOUS_AUTO_ROTATION_KEY, isAutoRotationEnabled()).apply();
            }
            if (!Settings.System.putInt(getContentResolver(), Settings.System.USER_ROTATION, R_PORTRAIT_ROTATION)
                    || !Settings.System.putInt(getContentResolver(), Settings.System.ACCELEROMETER_ROTATION, 0)) {
                Toast.makeText(this, "R세로 기본 방향을 변경하지 못했습니다.", Toast.LENGTH_LONG).show();
                refreshState();
                return;
            }
            preferences.edit().putBoolean(R_PORTRAIT_KEY, true).apply();
        } else {
            if (preferences.getBoolean(R_PORTRAIT_KEY, false) && Settings.System.canWrite(this)) {
                if (currentUserRotation() == R_PORTRAIT_ROTATION) {
                    Settings.System.putInt(getContentResolver(), Settings.System.USER_ROTATION,
                            preferences.getInt(PREVIOUS_USER_ROTATION_KEY, 0));
                }
                restoreAutoRotation();
            }
            preferences.edit().remove(R_PORTRAIT_KEY).remove(PREVIOUS_USER_ROTATION_KEY).apply();
        }
        refreshState();
    }

    private void setForceRPortraitEnabled(boolean enabled) {
        if (enabled && !Settings.canDrawOverlays(this)) {
            requestOverlayAccess();
            refreshState();
            return;
        }
        if (enabled && !Settings.System.canWrite(this)) {
            Toast.makeText(this, "강제 R세로에는 시스템 설정 권한이 필요합니다.", Toast.LENGTH_LONG).show();
            requestWriteAccess(WRITE_ACTION_FORCE_R_PORTRAIT_ENABLE);
            refreshState();
            return;
        }
        if (enabled && rPortraitEnabled()) {
            setRPortraitEnabled(false);
        }
        if (enabled && !forceRPortraitEnabled()) {
            getSharedPreferences(ROTATION_PREFERENCES, MODE_PRIVATE).edit()
                    .putBoolean(PREVIOUS_AUTO_ROTATION_KEY, isAutoRotationEnabled()).apply();
        }
        if (!enabled && forceRPortraitEnabled() && Settings.System.canWrite(this)) {
            restoreAutoRotation();
        }
        if (enabled && !Settings.System.putInt(getContentResolver(), Settings.System.ACCELEROMETER_ROTATION, 0)) {
            Toast.makeText(this, "자동 회전 설정을 변경하지 못했습니다.", Toast.LENGTH_LONG).show();
            refreshState();
            return;
        }
        getSharedPreferences(ROTATION_PREFERENCES, MODE_PRIVATE).edit()
                .putBoolean(FORCE_R_PORTRAIT_KEY, enabled).apply();
        syncForceRotationService();
        refreshState();
    }

    private void restoreAutoRotation() {
        if (getSharedPreferences(ROTATION_PREFERENCES, MODE_PRIVATE)
                .getBoolean(PREVIOUS_AUTO_ROTATION_KEY, false)) {
            Settings.System.putInt(getContentResolver(), Settings.System.ACCELEROMETER_ROTATION, 1);
        }
    }

    private void syncForceRotationService() {
        Intent intent = new Intent(this, ForceRotationService.class);
        if (forceRPortraitEnabled() && Settings.canDrawOverlays(this)) {
            intent.setAction(ForceRotationService.ACTION_ENABLE);
            startService(intent);
        } else {
            stopService(intent);
        }
    }

    private void syncRPortraitSetting() {
        if (rPortraitEnabled() && Settings.System.canWrite(this)
                && (isAutoRotationEnabled() || currentUserRotation() != R_PORTRAIT_ROTATION)) {
            setRPortraitEnabled(true);
        }
    }

    private void runWriteAction(int action) {
        switch (action) {
            case WRITE_ACTION_AUTO_ENABLE:
                setAutoRotation(true);
                break;
            case WRITE_ACTION_AUTO_DISABLE:
                setAutoRotation(false);
                break;
            case WRITE_ACTION_R_PORTRAIT_ENABLE:
                setRPortraitEnabled(true);
                break;
            case WRITE_ACTION_R_PORTRAIT_DISABLE:
                setRPortraitEnabled(false);
                break;
            case WRITE_ACTION_FORCE_R_PORTRAIT_ENABLE:
                setForceRPortraitEnabled(true);
                break;
            default:
                refreshState();
        }
    }

    private void refreshState() {
        boolean canWrite = Settings.System.canWrite(this);
        boolean enabled = isAutoRotationEnabled();
        updatingSwitch = true;
        autoRotationSwitch.setChecked(enabled);
        autoRotationSwitch.setEnabled(canWrite);
        updatingSwitch = false;
        boolean rPortraitEnabled = rPortraitEnabled();
        updatingRPortraitSwitch = true;
        rPortraitSwitch.setChecked(rPortraitEnabled);
        rPortraitSwitch.setEnabled(canWrite);
        updatingRPortraitSwitch = false;
        boolean forceRPortraitEnabled = forceRPortraitEnabled();
        updatingForceRPortraitSwitch = true;
        forceRPortraitSwitch.setChecked(forceRPortraitEnabled);
        forceRPortraitSwitch.setEnabled(true);
        updatingForceRPortraitSwitch = false;
        statusText.setText(enabled ? "현재 상태: 자동 회전 켜짐 · 세로 180° 포함" : "현재 상태: 자동 회전 꺼짐");
        rPortraitStatus.setText(rPortraitEnabled
                ? "자동 회전을 끄고 R세로(세로의 반대, 180°)로 고정합니다."
                : "켜면 현재 각도와 관계없이 자동 회전을 끄고 R세로로 고정합니다.");
        forceRPortraitStatus.setText(forceRPortraitEnabled
                ? "자동 회전을 끄고, 다른 앱이 회전을 고정해도 R세로를 우선 적용합니다. 일부 앱은 키보드 입력 중 레이아웃이 어긋날 수 있습니다."
                : "켜면 자동 회전을 끄고 기본 R세로를 끈 뒤, 다른 앱의 회전 고정에도 R세로를 적용합니다.");
        permissionText.setText(canWrite
                ? "권한이 허용되었습니다. 위의 스위치에서 자동 회전을 켜거나 끌 수 있습니다."
                : "자동 회전 설정을 바꾸려면 Android의 시스템 설정 변경 권한이 필요합니다.");
        permissionButton.setVisibility(canWrite ? View.GONE : View.VISIBLE);
        overlayPermissionButton.setVisibility(Settings.canDrawOverlays(this) ? View.GONE : View.VISIBLE);
    }

    private boolean isAutoRotationEnabled() {
        return Settings.System.getInt(getContentResolver(), Settings.System.ACCELEROMETER_ROTATION, 0) == 1;
    }

    private boolean rPortraitEnabled() {
        return getSharedPreferences(ROTATION_PREFERENCES, MODE_PRIVATE)
                .getBoolean(R_PORTRAIT_KEY, false);
    }

    private boolean forceRPortraitEnabled() {
        return getSharedPreferences(ROTATION_PREFERENCES, MODE_PRIVATE)
                .getBoolean(FORCE_R_PORTRAIT_KEY, false);
    }

    private String launchAction() {
        return getSharedPreferences(ROTATION_PREFERENCES, MODE_PRIVATE)
                .getString(LAUNCH_ACTION_KEY, LAUNCH_FORCE_R_PORTRAIT);
    }

    private int currentUserRotation() {
        return Settings.System.getInt(getContentResolver(), Settings.System.USER_ROTATION, 0);
    }

    private String selectedTheme() {
        return getSharedPreferences(THEME_PREFERENCES, MODE_PRIVATE).getString(THEME_KEY, THEME_SYSTEM);
    }

    private boolean isDarkTheme() {
        String selected = selectedTheme();
        if (THEME_DARK.equals(selected)) return true;
        if (THEME_LIGHT.equals(selected)) return false;
        return (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
    }

    private void applyColors(boolean darkTheme) {
        backgroundColor = darkTheme ? Color.rgb(18, 18, 18) : Color.WHITE;
        cardColor = darkTheme ? Color.rgb(31, 31, 31) : Color.rgb(248, 248, 248);
        borderColor = darkTheme ? Color.rgb(68, 68, 68) : Color.rgb(229, 229, 229);
        primaryTextColor = darkTheme ? Color.rgb(245, 245, 245) : Color.rgb(23, 23, 23);
        secondaryTextColor = darkTheme ? Color.rgb(210, 210, 210) : Color.rgb(64, 64, 64);
        accentColor = darkTheme ? Color.rgb(229, 174, 88) : Color.rgb(161, 98, 7);
        buttonTextColor = darkTheme ? Color.rgb(23, 23, 23) : Color.WHITE;
        buttonBackgroundColor = darkTheme ? accentColor : Color.rgb(23, 23, 23);
    }

    private RadioButton themeOption(String label, String value) {
        return radioOption(label, value, label + " 테마");
    }

    private RadioButton launchOption(String label, String value) {
        return radioOption(label, value, "앱 실행 시 " + label);
    }

    private RadioButton radioOption(String label, String value, String description) {
        RadioButton option = new RadioButton(this);
        option.setId(View.generateViewId());
        option.setText(label);
        option.setTextSize(16);
        option.setTextColor(primaryTextColor);
        option.setContentDescription(description);
        option.setMinHeight(dp(48));
        option.setTag(value);
        option.setButtonTintList(new ColorStateList(
                new int[][] {new int[] {android.R.attr.state_checked}, new int[] {}},
                new int[] {accentColor, secondaryTextColor}));
        return option;
    }

    private void styleSwitch(Switch control) {
        control.setThumbTintList(new ColorStateList(
                new int[][] {new int[] {android.R.attr.state_checked}, new int[] {}},
                new int[] {accentColor, borderColor}));
        control.setTrackTintList(new ColorStateList(
                new int[][] {new int[] {android.R.attr.state_checked}, new int[] {}},
                new int[] {darkTheme ? Color.rgb(111, 82, 38) : Color.rgb(232, 216, 190), borderColor}));
    }

    private LinearLayout card() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(20), dp(16), dp(16), dp(16));
        card.setBackground(shape(cardColor, 20, borderColor));
        return card;
    }

    private Button button(String label) {
        Button button = new Button(this);
        button.setText(label);
        button.setTextSize(16);
        button.setAllCaps(false);
        button.setTextColor(buttonTextColor);
        button.setBackgroundTintList(ColorStateList.valueOf(buttonBackgroundColor));
        return button;
    }

    private TextView text(String value, int size, int color, int style) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setTypeface(null, style);
        return view;
    }

    private GradientDrawable shape(int color, int radius, int strokeColor) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radius));
        drawable.setStroke(dp(1), strokeColor);
        return drawable;
    }

    private LinearLayout.LayoutParams linear(int width, int height, int left, int top, int right, int bottom) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(width, height);
        params.setMargins(dp(left), dp(top), dp(right), dp(bottom));
        return params;
    }

    private LinearLayout.LayoutParams linear(int width, int height, int left, int top, int right, int bottom, float weight) {
        LinearLayout.LayoutParams params = linear(width, height, left, top, right, bottom);
        params.weight = weight;
        return params;
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }
}

package com.dadcar.launcher;

import android.Manifest;
import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.media.AudioManager;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/**
 * Ultra-lightweight Senior-Friendly Car Home Launcher v1.4 for 800x480 Android 6.0.1 x86.
 * - Real FYT MCU volume bar OSD (2.5s popup) + live top-bar volume number via MODULE_SOUND (U_VOL / U_MUTE).
 * - Built-in USB Music Player overlay (playlist, play all, shuffle, rescan) staying inside our app.
 * - Grandchildren Hero photo + Media Control Bar + 4 giant buttons (YouTube/NewPipe, FM Radio, BT Music, USB Music).
 */
public class MainActivity extends Activity {

    private static final int REQ_STORAGE_PERM = 201;

    private static final int COLOR_BG = 0xFF000000;
    private static final int COLOR_CARD_SOLID = 0xFF181D26;
    private static final int COLOR_CARD_SOLID_PRESSED = 0xFF283548;
    private static final int COLOR_CARD_GLASS = 0xCC141A24;
    private static final int COLOR_CARD_GLASS_PRESSED = 0xE6283548;
    private static final int COLOR_MEDIA_BAR = 0xCC111827;
    private static final int COLOR_MEDIA_BTN = 0xFF1F2937;
    private static final int COLOR_MEDIA_BTN_PRESSED = 0xFF374151;
    private static final int COLOR_BORDER = 0xFF334155;
    private static final int COLOR_TOPBAR_SOLID = 0xFF0E1218;
    private static final int COLOR_TOPBAR_GLASS = 0xB80E1218;
    private static final int COLOR_RAIL_BG = 0xFF0E1218;
    private static final int COLOR_RAIL_BTN = 0xFF1A202B;
    private static final int COLOR_RAIL_BTN_PRESSED = 0xFF2C3A50;
    private static final int COLOR_TEXT_MAIN = 0xFFFFFFFF;
    private static final int COLOR_TEXT_SUB = 0xFFD5DFED;

    private static final String[] THAI_DAYS = {
            "", "อา.", "จ.", "อ.", "พ.", "พฤ.", "ศ.", "ส."
    };
    private static final String[] THAI_MONTHS = {
            "ม.ค.", "ก.พ.", "มี.ค.", "เม.ย.", "พ.ค.", "มิ.ย.",
            "ก.ค.", "ส.ค.", "ก.ย.", "ต.ค.", "พ.ย.", "ธ.ค."
    };

    private int screenW = 800;
    private int screenH = 480;
    private int railW;
    private int topH;
    private int gap;

    private int currentGridMode = Prefs.GRID_MODE_HERO_4;
    private int currentBgMode = Prefs.BG_MODE_KIDS;
    private int currentBgDim = Prefs.BG_DIM_LIGHT;
    private boolean currentAutoNight = true;
    private boolean currentNightActive = false;
    private boolean currentMuted = false;
    private long currentCustomBgMtime = -1L;

    private String activeSource = ""; // "bt", "usb", "radio", ""
    private String nowPlayingTitle = "พร้อมเล่นเพลง (BT / USB)";

    private FrameLayout rootFrame;
    private ImageView bgImageView;
    private View bgScrimView;
    private Bitmap bgBitmap;
    private LinearLayout topBarView;
    private LinearLayout gridContainer;
    private TextView clockText;
    private TextView dateText;
    private TextView volumeText;
    private TextView sourceBadgeText;
    private TextView mediaTitleText;
    private FrameLayout muteBtnFrame;
    private TileIconView muteIconView;
    private TileIconView wifiIconView;
    private TextView wifiLabelText;

    // Floating Volume OSD
    private LinearLayout volumeOsdOverlay;
    private TextView volumeOsdTitle;
    private View volumeOsdFill;
    private View volumeOsdEmpty;

    // App Drawer Overlay
    private FrameLayout appDrawerOverlay;
    private LinearLayout appDrawerGridContainer;

    // Built-in USB Music Overlay
    private FrameLayout usbOverlay;
    private TextView usbHeaderTitle;
    private TextView usbShuffleBtn;
    private HorizontalScrollView usbFolderScroll;
    private LinearLayout usbFolderBar;
    private TextView usbEmptyText;
    private ListView usbListView;
    private UsbTrackAdapter usbAdapter;
    private final List<UsbMusicPlayer.Track> usbTracksView = new ArrayList<UsbMusicPlayer.Track>();
    private UsbMusicPlayer usbPlayer;

    // Screen Sleep Overlay
    private View sleepOverlay;
    private boolean isSleeping = false;

    private AudioManager audioManager;
    private WifiManager wifiManager;
    private ConnectivityManager connectivityManager;
    private FytBridge fytBridge;
    private boolean receiversRegistered = false;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable returnFromBtRunnable = new Runnable() {
        @Override
        public void run() {
            try {
                Intent back = new Intent(MainActivity.this, MainActivity.class);
                back.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_SINGLE_TOP
                        | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
                startActivity(back);
            } catch (Throwable ignored) {
            }
        }
    };
    private final Runnable hideVolumeOsdRunnable = new Runnable() {
        @Override
        public void run() {
            if (volumeOsdOverlay != null) {
                volumeOsdOverlay.setVisibility(View.GONE);
            }
        }
    };

    private final BroadcastReceiver systemReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent == null || intent.getAction() == null) return;
            String act = intent.getAction();
            if (Intent.ACTION_TIME_TICK.equals(act)
                    || Intent.ACTION_TIME_CHANGED.equals(act)
                    || Intent.ACTION_TIMEZONE_CHANGED.equals(act)) {
                updateClock();
            } else if (WifiManager.WIFI_STATE_CHANGED_ACTION.equals(act)
                    || ConnectivityManager.CONNECTIVITY_ACTION.equals(act)) {
                updateWifiStatus();
            } else {
                handleMediaMetadataBroadcast(intent);
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setVolumeControlStream(AudioManager.STREAM_MUSIC);
        applyImmersiveMode();

        audioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        wifiManager = (WifiManager) getApplicationContext().getSystemService(Context.WIFI_SERVICE);
        connectivityManager = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);

        fytBridge = new FytBridge(this, new FytBridge.Listener() {
            @Override
            public void onFytStateChanged() {
                syncFromFytBridge();
            }

            @Override
            public void onFytVolumeChanged(int vol, int maxVol, boolean muted, boolean showOsd) {
                updateVolumeUi(vol, maxVol, muted, showOsd);
            }
        });
        fytBridge.start();

        usbPlayer = new UsbMusicPlayer(this, new UsbMusicPlayer.Listener() {
            @Override
            public void onTracksScanned(List<UsbMusicPlayer.Track> tracks, String scanNote) {
                usbTracksView.clear();
                usbTracksView.addAll(tracks);
                if (usbAdapter != null) usbAdapter.notifyDataSetChanged();
                if (usbHeaderTitle != null) {
                    String sel = usbPlayer.getSelectedFolder();
                    String prefix = sel.isEmpty() ? "เพลงใน USB" : sel;
                    usbHeaderTitle.setText(prefix + " (" + tracks.size() + ")");
                }
                rebuildUsbFolderChips();
                if (usbEmptyText != null) {
                    usbEmptyText.setText(scanNote);
                    usbEmptyText.setVisibility(tracks.isEmpty() ? View.VISIBLE : View.GONE);
                }
                if (usbListView != null) {
                    usbListView.setVisibility(tracks.isEmpty() ? View.GONE : View.VISIBLE);
                }
            }

            @Override
            public void onPlaybackChanged() {
                if (usbAdapter != null) usbAdapter.notifyDataSetChanged();
                UsbMusicPlayer.Track cur = usbPlayer.getCurrentTrack();
                if (cur != null) {
                    activeSource = "usb";
                    nowPlayingTitle = (usbPlayer.isPlaying() ? "" : "[หยุด] ") + cur.title;
                    if (mediaTitleText != null) mediaTitleText.setText(nowPlayingTitle);
                    updateSourceBadge();
                }
            }
        });

        DisplayMetrics dm = getResources().getDisplayMetrics();
        screenW = Math.max(dm.widthPixels, 480);
        screenH = Math.max(dm.heightPixels, 320);

        railW = Math.round(screenW * 0.145f);
        if (railW < 92) railW = 92;
        if (railW > 180) railW = 180;

        topH = Math.round(screenH * 0.138f);
        if (topH < 50) topH = 50;
        if (topH > 100) topH = 100;

        gap = Math.max(7, Math.round(screenH * 0.020f));

        currentGridMode = Prefs.getGridMode(this);
        currentBgMode = Prefs.getBgMode(this);
        currentBgDim = Prefs.getBgDim(this);
        currentAutoNight = Prefs.isAutoNight(this);
        currentNightActive = currentAutoNight && isNightTimeNow();

        buildRootUi();
        setContentView(rootFrame);

        applyBackground();
        registerReceivers();
        updateClock();
        updateWifiStatus();
        updateSourceBadge();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        hideAppDrawer();
        hideUsbOverlay();
        setSleepMode(false);
    }

    @Override
    protected void onResume() {
        super.onResume();
        applyImmersiveMode();

        int newMode = Prefs.getGridMode(this);
        int newBg = Prefs.getBgMode(this);
        int newDim = Prefs.getBgDim(this);
        boolean newAutoNight = Prefs.isAutoNight(this);
        boolean newNightActive = newAutoNight && isNightTimeNow();
        File customFile = Prefs.getCustomBgFile(this);
        long newMtime = customFile.exists() ? customFile.lastModified() : -1L;

        boolean bgChanged = (newBg != currentBgMode)
                || (newDim != currentBgDim)
                || (newBg == Prefs.BG_MODE_CUSTOM && newMtime != currentCustomBgMtime);
        boolean nightChanged = (newAutoNight != currentAutoNight) || (newNightActive != currentNightActive);
        boolean gridChanged = (newMode != currentGridMode) || (newBg != currentBgMode);

        currentGridMode = newMode;
        currentBgMode = newBg;
        currentBgDim = newDim;
        currentAutoNight = newAutoNight;
        currentNightActive = newNightActive;

        if (bgChanged) {
            applyBackground();
        } else if (nightChanged) {
            applyNightModeAndScrim();
        }
        if (gridChanged) {
            updateTopBarStyle();
            rebuildShortcutGrid();
        }

        updateClock();
        updateWifiStatus();
        updateSourceBadge();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        if (fytBridge != null) {
            fytBridge.stop();
        }
        if (usbPlayer != null) {
            usbPlayer.release();
        }
        unregisterReceivers();
        releaseBgBitmap();
        super.onDestroy();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            applyImmersiveMode();
        }
    }

    @Override
    public void onBackPressed() {
        if (isSleeping) {
            setSleepMode(false);
            return;
        }
        if (usbOverlay != null && usbOverlay.getVisibility() == View.VISIBLE) {
            hideUsbOverlay();
            return;
        }
        if (appDrawerOverlay != null && appDrawerOverlay.getVisibility() == View.VISIBLE) {
            hideAppDrawer();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_STORAGE_PERM) {
            if (grantResults != null && grantResults.length > 0
                    && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                showUsbOverlay(true);
            } else {
                AppLoader.toast(this, "กรุณาอนุญาตการเข้าถึงไฟล์เพื่อเล่นเพลง USB");
            }
        }
    }

    private void applyImmersiveMode() {
        try {
            View decor = getWindow().getDecorView();
            decor.setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                            | View.SYSTEM_UI_FLAG_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        } catch (Throwable ignored) {
        }
    }

    private void registerReceivers() {
        if (receiversRegistered) return;
        try {
            IntentFilter filter = new IntentFilter();
            filter.addAction(Intent.ACTION_TIME_TICK);
            filter.addAction(Intent.ACTION_TIME_CHANGED);
            filter.addAction(Intent.ACTION_TIMEZONE_CHANGED);
            filter.addAction(WifiManager.WIFI_STATE_CHANGED_ACTION);
            filter.addAction(ConnectivityManager.CONNECTIVITY_ACTION);
            filter.addAction("com.android.music.metachanged");
            filter.addAction("com.android.music.playstatechanged");
            filter.addAction("com.syu.bt.music");
            filter.addAction("com.syu.bt.info");
            filter.addAction("com.syu.music.info");
            filter.addAction("android.bluetooth.avrcp-controller.profile.action.TRACK_EVENT");
            if (Build.VERSION.SDK_INT >= 33) {
                registerReceiver(systemReceiver, filter, Context.RECEIVER_EXPORTED);
            } else {
                registerReceiver(systemReceiver, filter);
            }
            receiversRegistered = true;
        } catch (Throwable ignored) {
        }
    }

    private void unregisterReceivers() {
        if (!receiversRegistered) return;
        try {
            unregisterReceiver(systemReceiver);
        } catch (Throwable ignored) {
        }
        receiversRegistered = false;
    }

    private void handleMediaMetadataBroadcast(Intent intent) {
        if (usbPlayer != null && usbPlayer.isPlaying()) return;
        try {
            Bundle ex = intent.getExtras();
            if (ex == null) return;
            String title = firstNonEmpty(ex, "track", "title", "music_title", "song", "name");
            String artist = firstNonEmpty(ex, "artist", "singer", "author");
            if (!title.isEmpty()) {
                nowPlayingTitle = artist.isEmpty() ? title : (title + " - " + artist);
                if (mediaTitleText != null) {
                    mediaTitleText.setText(nowPlayingTitle);
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private static String firstNonEmpty(Bundle b, String... keys) {
        for (int i = 0; i < keys.length; i++) {
            Object val = b.get(keys[i]);
            if (val != null) {
                String s = String.valueOf(val).trim();
                if (!s.isEmpty() && !"null".equalsIgnoreCase(s)) {
                    return s;
                }
            }
        }
        return "";
    }

    // -------------------------------------------------------------------------
    // UI Construction
    // -------------------------------------------------------------------------

    private void buildRootUi() {
        rootFrame = new FrameLayout(this);
        rootFrame.setBackgroundColor(COLOR_BG);

        LinearLayout mainRow = new LinearLayout(this);
        mainRow.setOrientation(LinearLayout.HORIZONTAL);
        rootFrame.addView(mainRow, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        FrameLayout leftFrame = new FrameLayout(this);
        leftFrame.setBackgroundColor(COLOR_BG);
        LinearLayout.LayoutParams leftLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        mainRow.addView(leftFrame, leftLp);

        bgImageView = new ImageView(this);
        bgImageView.setScaleType(ImageView.ScaleType.CENTER_CROP);
        leftFrame.addView(bgImageView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        bgScrimView = new View(this);
        leftFrame.addView(bgScrimView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout leftCol = new LinearLayout(this);
        leftCol.setOrientation(LinearLayout.VERTICAL);
        leftCol.setPadding(gap, gap, gap, gap);
        leftFrame.addView(leftCol, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        topBarView = buildTopBar();
        leftCol.addView(topBarView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, topH));

        gridContainer = new LinearLayout(this);
        gridContainer.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams gridLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        gridLp.topMargin = gap;
        leftCol.addView(gridContainer, gridLp);

        // Floating Volume OSD right below top bar (never blocks faces long — auto-hides in 2.5s)
        buildVolumeOsd();
        FrameLayout.LayoutParams osdLp = new FrameLayout.LayoutParams(
                Math.round(screenW * 0.44f), ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        osdLp.topMargin = topH + gap * 2;
        leftFrame.addView(volumeOsdOverlay, osdLp);

        updateTopBarStyle();
        rebuildShortcutGrid();

        View divider = new View(this);
        divider.setBackgroundColor(COLOR_BORDER);
        mainRow.addView(divider, new LinearLayout.LayoutParams(
                2, ViewGroup.LayoutParams.MATCH_PARENT));

        mainRow.addView(buildRightRail(), new LinearLayout.LayoutParams(
                railW, ViewGroup.LayoutParams.MATCH_PARENT));

        buildAppDrawerOverlay();
        rootFrame.addView(appDrawerOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        buildUsbOverlay();
        rootFrame.addView(usbOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        sleepOverlay = new View(this);
        sleepOverlay.setBackgroundColor(Color.BLACK);
        sleepOverlay.setVisibility(View.GONE);
        sleepOverlay.setClickable(true);
        sleepOverlay.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setSleepMode(false);
            }
        });
        rootFrame.addView(sleepOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private LinearLayout buildTopBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        int hPad = Math.round(screenW * 0.022f);
        bar.setPadding(hPad, 0, hPad, 0);

        clockText = new TextView(this);
        clockText.setTextColor(COLOR_TEXT_MAIN);
        clockText.setTypeface(Typeface.DEFAULT_BOLD);
        clockText.setTextSize(TypedValue.COMPLEX_UNIT_PX, topH * 0.56f);
        clockText.setSingleLine(true);
        bar.addView(clockText, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        dateText = new TextView(this);
        dateText.setTextColor(COLOR_TEXT_SUB);
        dateText.setTypeface(Typeface.DEFAULT_BOLD);
        dateText.setTextSize(TypedValue.COMPLEX_UNIT_PX, topH * 0.29f);
        dateText.setSingleLine(true);
        LinearLayout.LayoutParams dateLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        dateLp.leftMargin = Math.round(screenW * 0.018f);
        bar.addView(dateText, dateLp);

        sourceBadgeText = new TextView(this);
        sourceBadgeText.setTextColor(0xFF38BDF8);
        sourceBadgeText.setTypeface(Typeface.DEFAULT_BOLD);
        sourceBadgeText.setTextSize(TypedValue.COMPLEX_UNIT_PX, topH * 0.26f);
        sourceBadgeText.setSingleLine(true);
        LinearLayout.LayoutParams srcLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        srcLp.rightMargin = Math.round(screenW * 0.018f);
        bar.addView(sourceBadgeText, srcLp);

        volumeText = new TextView(this);
        volumeText.setTextColor(0xFFE2E8F0);
        volumeText.setTypeface(Typeface.DEFAULT_BOLD);
        volumeText.setTextSize(TypedValue.COMPLEX_UNIT_PX, topH * 0.26f);
        volumeText.setSingleLine(true);
        volumeText.setGravity(Gravity.END);
        volumeText.setClickable(true);
        volumeText.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleMute();
            }
        });
        bar.addView(volumeText, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        return bar;
    }

    private void buildVolumeOsd() {
        volumeOsdOverlay = new LinearLayout(this);
        volumeOsdOverlay.setOrientation(LinearLayout.VERTICAL);
        volumeOsdOverlay.setGravity(Gravity.CENTER_HORIZONTAL);
        volumeOsdOverlay.setVisibility(View.GONE);
        int padH = Math.round(screenW * 0.025f);
        int padV = Math.round(screenH * 0.022f);
        volumeOsdOverlay.setPadding(padH, padV, padH, padV);
        volumeOsdOverlay.setBackgroundDrawable(makeCardDrawable(0xE80F172A, 0xFF38BDF8,
                Math.round(screenH * 0.032f), 3));

        volumeOsdTitle = new TextView(this);
        volumeOsdTitle.setText("เสียง 0");
        volumeOsdTitle.setTextColor(Color.WHITE);
        volumeOsdTitle.setTypeface(Typeface.DEFAULT_BOLD);
        volumeOsdTitle.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(22f, screenH * 0.062f));
        volumeOsdTitle.setGravity(Gravity.CENTER);
        volumeOsdOverlay.addView(volumeOsdTitle, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout track = new LinearLayout(this);
        track.setOrientation(LinearLayout.HORIZONTAL);
        int trackH = Math.max(12, Math.round(screenH * 0.032f));
        track.setBackgroundDrawable(makeCardDrawable(0xFF1E293B, 0xFF475569, trackH / 2, 1));
        LinearLayout.LayoutParams trackLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, trackH);
        trackLp.topMargin = Math.max(6, Math.round(screenH * 0.018f));

        volumeOsdFill = new View(this);
        volumeOsdFill.setBackgroundDrawable(makeCardDrawable(0xFF38BDF8, 0xFF38BDF8, trackH / 2, 0));
        track.addView(volumeOsdFill, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));

        volumeOsdEmpty = new View(this);
        volumeOsdEmpty.setBackgroundColor(Color.TRANSPARENT);
        track.addView(volumeOsdEmpty, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));

        volumeOsdOverlay.addView(track, trackLp);
    }

    private void updateVolumeUi(int vol, int maxVol, boolean muted, boolean showOsd) {
        int safeMax = Math.max(1, maxVol);
        int safeVol = Math.max(0, Math.min(safeMax, vol));
        currentMuted = muted;
        updateMuteButtonUi(muted);

        if (volumeText != null) {
            if (muted) {
                volumeText.setText("ปิดเสียง");
                volumeText.setTextColor(0xFFF87171);
            } else if (vol >= 0) {
                volumeText.setText("เสียง " + safeVol);
                volumeText.setTextColor(0xFFE2E8F0);
            } else {
                volumeText.setText("");
            }
        }

        if (showOsd && volumeOsdOverlay != null && volumeOsdTitle != null) {
            if (muted) {
                volumeOsdTitle.setText("ปิดเสียง");
                volumeOsdTitle.setTextColor(0xFFF87171);
            } else {
                volumeOsdTitle.setText("เสียง " + safeVol + " / " + safeMax);
                volumeOsdTitle.setTextColor(Color.WHITE);
            }
            float fillW = muted ? 0f : (float) safeVol;
            float emptyW = muted ? (float) safeMax : Math.max(0f, (float) (safeMax - safeVol));
            if (fillW <= 0f && emptyW <= 0f) emptyW = 1f;
            volumeOsdFill.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, fillW));
            volumeOsdEmpty.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, emptyW));
            volumeOsdOverlay.setVisibility(View.VISIBLE);
            handler.removeCallbacks(hideVolumeOsdRunnable);
            handler.postDelayed(hideVolumeOsdRunnable, 2500L);
        }
    }

    private void updateTopBarStyle() {
        if (topBarView == null) return;
        boolean hasPhoto = (currentBgMode != Prefs.BG_MODE_BLACK);
        int bg = hasPhoto ? COLOR_TOPBAR_GLASS : COLOR_TOPBAR_SOLID;
        int stroke = hasPhoto ? 0x88FFFFFF : COLOR_BORDER;
        topBarView.setBackgroundDrawable(makeCardDrawable(bg, stroke, Math.round(screenH * 0.026f), 2));
    }

    private void rebuildShortcutGrid() {
        gridContainer.removeAllViews();
        mediaTitleText = null;
        boolean hasPhoto = (currentBgMode != Prefs.BG_MODE_BLACK);
        int dockGap = Math.max(6, Math.round(gap * 0.72f));

        if (currentGridMode == Prefs.GRID_MODE_HERO_4) {
            View openWindow = new View(this);
            openWindow.setBackgroundColor(Color.TRANSPARENT);
            gridContainer.addView(openWindow, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1.56f));

            int barH = Math.max(48, Math.round(screenH * 0.122f));
            LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, barH);
            barLp.bottomMargin = dockGap;
            gridContainer.addView(buildMediaControlBar(barH, hasPhoto), barLp);

            LinearLayout dock = new LinearLayout(this);
            dock.setOrientation(LinearLayout.HORIZONTAL);
            gridContainer.addView(dock, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1.0f));

            addHeroTile(dock, buildDockTile(TileIconView.ICON_YOUTUBE, 0xFFEF4444,
                    "YouTube", hasPhoto, new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            openYoutube();
                        }
                    }, null), false, true, dockGap);

            addHeroTile(dock, buildDockTile(TileIconView.ICON_RADIO, 0xFF06B6D4,
                    "วิทยุ FM", hasPhoto, new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            openRadio();
                        }
                    }, null), true, true, dockGap);

            addHeroTile(dock, buildDockTile(TileIconView.ICON_BLUETOOTH, 0xFF3B82F6,
                    "เพลง BT", hasPhoto, new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            openBtMusic();
                        }
                    }, new View.OnLongClickListener() {
                        @Override
                        public boolean onLongClick(View v) {
                            if (usbPlayer != null) usbPlayer.pause();
                            handler.removeCallbacks(returnFromBtRunnable);
                            AppLoader.launchBluetoothPairing(MainActivity.this);
                            return true;
                        }
                    }), true, true, dockGap);

            addHeroTile(dock, buildDockTile(TileIconView.ICON_MUSIC, 0xFFF59E0B,
                    "เพลง USB", hasPhoto, new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            openUsbMusic();
                        }
                    }, null), true, false, dockGap);
            return;
        }

        LinearLayout row1 = new LinearLayout(this);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams r1Lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        r1Lp.bottomMargin = gap / 2;
        gridContainer.addView(row1, r1Lp);

        LinearLayout row2 = new LinearLayout(this);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams r2Lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        r2Lp.topMargin = gap / 2;
        gridContainer.addView(row2, r2Lp);

        if (currentGridMode == Prefs.GRID_MODE_6) {
            addTileToRow(row1, buildTile(TileIconView.ICON_YOUTUBE, 0xFFEF4444,
                    "YouTube", "NewPipe / เว็บ", true, hasPhoto, new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            openYoutube();
                        }
                    }, null), false, true);

            addTileToRow(row1, buildTile(TileIconView.ICON_RADIO, 0xFF06B6D4,
                    "วิทยุ FM", "เปิดวิทยุรถ", true, hasPhoto, new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            openRadio();
                        }
                    }, null), true, true);

            addTileToRow(row1, buildTile(TileIconView.ICON_MAP, 0xFF22C55E,
                    "แผนที่", "นำทาง", true, hasPhoto, new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            AppLoader.launchMap(MainActivity.this);
                        }
                    }, null), true, false);

            addTileToRow(row2, buildTile(TileIconView.ICON_BLUETOOTH, 0xFF3B82F6,
                    "เพลง BT", "ค้าง=จับคู่", true, hasPhoto, new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            openBtMusic();
                        }
                    }, new View.OnLongClickListener() {
                        @Override
                        public boolean onLongClick(View v) {
                            if (usbPlayer != null) usbPlayer.pause();
                            handler.removeCallbacks(returnFromBtRunnable);
                            AppLoader.launchBluetoothPairing(MainActivity.this);
                            return true;
                        }
                    }), false, true);

            addTileToRow(row2, buildTile(TileIconView.ICON_MUSIC, 0xFFF59E0B,
                    "เพลง USB", "เล่นไฟล์เพลง", true, hasPhoto, new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            openUsbMusic();
                        }
                    }, null), true, true);

            addTileToRow(row2, buildTile(TileIconView.ICON_AUX, 0xFFA855F7,
                    "AUX", "ช่องต่อสาย", true, hasPhoto, new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            if (usbPlayer != null) usbPlayer.pause();
                            if (!AppLoader.launchBoundOrCandidate(MainActivity.this,
                                    Prefs.KEY_PKG_AUX, Prefs.AUX_ONLY_CANDIDATES,
                                    "ยังไม่ได้ผูกแอป AUX กดค้างปุ่มพักจอ")) {
                                showAppDrawer();
                            }
                        }
                    }, null), true, false);
        } else {
            addTileToRow(row1, buildTile(TileIconView.ICON_YOUTUBE, 0xFFEF4444,
                    "YouTube", "NewPipe / เว็บ", false, hasPhoto, new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            openYoutube();
                        }
                    }, null), false, true);

            addTileToRow(row1, buildTile(TileIconView.ICON_RADIO, 0xFF06B6D4,
                    "วิทยุ FM", "เปิดวิทยุรถ", false, hasPhoto, new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            openRadio();
                        }
                    }, null), true, false);

            addTileToRow(row2, buildTile(TileIconView.ICON_BLUETOOTH, 0xFF3B82F6,
                    "เพลง BT", "แตะค้าง=จับคู่", false, hasPhoto, new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            openBtMusic();
                        }
                    }, new View.OnLongClickListener() {
                        @Override
                        public boolean onLongClick(View v) {
                            if (usbPlayer != null) usbPlayer.pause();
                            handler.removeCallbacks(returnFromBtRunnable);
                            AppLoader.launchBluetoothPairing(MainActivity.this);
                            return true;
                        }
                    }), false, true);

            addTileToRow(row2, buildTile(TileIconView.ICON_MUSIC, 0xFFF59E0B,
                    "เพลง USB", "เล่นไฟล์เพลง", false, hasPhoto, new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            openUsbMusic();
                        }
                    }, null), true, false);

            int barH = Math.max(46, Math.round(screenH * 0.115f));
            LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, barH);
            barLp.topMargin = dockGap;
            gridContainer.addView(buildMediaControlBar(barH, hasPhoto), barLp);
        }
    }

    private View buildMediaControlBar(int barH, boolean hasPhoto) {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        int bg = hasPhoto ? COLOR_MEDIA_BAR : COLOR_CARD_SOLID;
        int stroke = hasPhoto ? 0x9938BDF8 : COLOR_BORDER;
        bar.setBackgroundDrawable(makeCardDrawable(bg, stroke, Math.round(barH * 0.28f), 2));
        int hPad = Math.max(8, Math.round(screenW * 0.014f));
        bar.setPadding(hPad, 0, Math.max(5, Math.round(barH * 0.10f)), 0);

        TileIconView noteIcon = new TileIconView(this, TileIconView.ICON_MUSIC, 0xFF38BDF8);
        int noteSz = Math.round(barH * 0.44f);
        LinearLayout.LayoutParams noteLp = new LinearLayout.LayoutParams(noteSz, noteSz);
        noteLp.rightMargin = Math.max(6, Math.round(screenW * 0.010f));
        bar.addView(noteIcon, noteLp);

        mediaTitleText = new TextView(this);
        mediaTitleText.setText(nowPlayingTitle);
        mediaTitleText.setTextColor(COLOR_TEXT_MAIN);
        mediaTitleText.setTypeface(Typeface.DEFAULT_BOLD);
        mediaTitleText.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(14f, barH * 0.30f));
        mediaTitleText.setSingleLine(true);
        mediaTitleText.setEllipsize(TextUtils.TruncateAt.END);
        mediaTitleText.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if ("usb".equals(activeSource) && Prefs.isBuiltinUsbPlayer(MainActivity.this)) {
                    openUsbMusic();
                }
            }
        });
        bar.addView(mediaTitleText, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        int btnW = Math.max(46, Math.round(barH * 0.96f));
        int btnH = Math.round(barH * 0.78f);
        int btnGap = Math.max(4, Math.round(barH * 0.10f));

        View prevBtn = makeMediaBtn(TileIconView.ICON_PREV, COLOR_TEXT_MAIN, btnW, btnH, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                handleMediaButton(-1);
            }
        });
        LinearLayout.LayoutParams prevLp = new LinearLayout.LayoutParams(btnW, btnH);
        prevLp.leftMargin = btnGap;
        bar.addView(prevBtn, prevLp);

        View playBtn = makeMediaBtn(TileIconView.ICON_PLAY_PAUSE, 0xFF38BDF8, btnW, btnH, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                handleMediaButton(0);
            }
        });
        LinearLayout.LayoutParams playLp = new LinearLayout.LayoutParams(btnW, btnH);
        playLp.leftMargin = btnGap;
        bar.addView(playBtn, playLp);

        View nextBtn = makeMediaBtn(TileIconView.ICON_NEXT, COLOR_TEXT_MAIN, btnW, btnH, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                handleMediaButton(1);
            }
        });
        LinearLayout.LayoutParams nextLp = new LinearLayout.LayoutParams(btnW, btnH);
        nextLp.leftMargin = btnGap;
        bar.addView(nextBtn, nextLp);

        muteBtnFrame = new FrameLayout(this);
        muteBtnFrame.setClickable(true);
        muteBtnFrame.setFocusable(true);
        muteBtnFrame.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleMute();
            }
        });
        int muteIconSz = Math.round(btnH * 0.54f);
        muteIconView = new TileIconView(this, TileIconView.ICON_MUTE, COLOR_TEXT_MAIN);
        muteBtnFrame.addView(muteIconView, new FrameLayout.LayoutParams(muteIconSz, muteIconSz, Gravity.CENTER));
        LinearLayout.LayoutParams muteLp = new LinearLayout.LayoutParams(btnW, btnH);
        muteLp.leftMargin = btnGap;
        bar.addView(muteBtnFrame, muteLp);
        updateMuteButtonUi(currentMuted);

        return bar;
    }

    private void updateMuteButtonUi(boolean muted) {
        if (muteBtnFrame == null || muteIconView == null) return;
        int barH = Math.max(48, Math.round(screenH * 0.122f));
        int btnH = Math.round(barH * 0.78f);
        int radius = Math.round(btnH * 0.25f);
        if (muted) {
            muteBtnFrame.setBackgroundDrawable(makeButtonBg(0xFF7F1D1D, 0xFF991B1B, 0xFFF87171, radius, 2));
            muteIconView.setIconColor(0xFFFCA5A5);
        } else {
            muteBtnFrame.setBackgroundDrawable(makeButtonBg(COLOR_MEDIA_BTN, COLOR_MEDIA_BTN_PRESSED, 0xFF64748B, radius, 2));
            muteIconView.setIconColor(COLOR_TEXT_MAIN);
        }
    }

    private View makeMediaBtn(int iconType, int iconColor, int w, int h, View.OnClickListener onClick) {
        FrameLayout frame = new FrameLayout(this);
        frame.setClickable(true);
        frame.setFocusable(true);
        frame.setBackgroundDrawable(makeButtonBg(COLOR_MEDIA_BTN, COLOR_MEDIA_BTN_PRESSED, 0xFF64748B,
                Math.round(h * 0.25f), 2));
        frame.setOnClickListener(onClick);

        int iconSz = Math.round(h * 0.56f);
        TileIconView icon = new TileIconView(this, iconType, iconColor);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(iconSz, iconSz, Gravity.CENTER);
        frame.addView(icon, lp);
        return frame;
    }

    private void addHeroTile(LinearLayout row, View tile, boolean leftMargin, boolean rightMargin, int g) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        if (leftMargin) lp.leftMargin = g / 2;
        if (rightMargin) lp.rightMargin = g / 2;
        row.addView(tile, lp);
    }

    private View buildDockTile(int iconType, int accentColor, String title,
                               boolean hasPhoto, View.OnClickListener onClick,
                               View.OnLongClickListener onLongClick) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER);
        card.setClickable(true);
        card.setFocusable(true);
        int radius = Math.round(screenH * 0.032f);
        int normalBg = hasPhoto ? COLOR_CARD_GLASS : COLOR_CARD_SOLID;
        int pressedBg = hasPhoto ? COLOR_CARD_GLASS_PRESSED : COLOR_CARD_SOLID_PRESSED;
        card.setBackgroundDrawable(makeButtonBg(normalBg, pressedBg, accentColor, radius, 3));
        card.setOnClickListener(onClick);
        if (onLongClick != null) {
            card.setOnLongClickListener(onLongClick);
        } else {
            card.setOnLongClickListener(new View.OnLongClickListener() {
                @Override
                public boolean onLongClick(View v) {
                    openSettings();
                    return true;
                }
            });
        }

        int barH = Math.max(48, Math.round(screenH * 0.122f));
        int availH = screenH - topH - gap * 3 - barH - Math.max(6, Math.round(gap * 0.72f));
        int dockH = Math.max(78, Math.round(availH * (1.0f / 2.56f)));
        int iconSize = Math.round(dockH * 0.44f);

        TileIconView icon = new TileIconView(this, iconType, accentColor);
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(iconSize, iconSize);
        iconLp.bottomMargin = Math.max(3, Math.round(dockH * 0.05f));
        card.addView(icon, iconLp);

        TextView titleView = new TextView(this);
        titleView.setText(title);
        titleView.setTextColor(COLOR_TEXT_MAIN);
        titleView.setTypeface(Typeface.DEFAULT_BOLD);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(15f, dockH * 0.21f));
        titleView.setGravity(Gravity.CENTER);
        titleView.setSingleLine(true);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        int hPad = Math.max(4, Math.round(screenW * 0.008f));
        titleView.setPadding(hPad, 0, hPad, 0);
        card.addView(titleView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        return card;
    }

    private void addTileToRow(LinearLayout row, View tile, boolean leftMargin, boolean rightMargin) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        if (leftMargin) lp.leftMargin = gap / 2;
        if (rightMargin) lp.rightMargin = gap / 2;
        row.addView(tile, lp);
    }

    private View buildTile(int iconType, int accentColor, String title, String subtitle,
                           boolean compact, boolean hasPhoto, View.OnClickListener onClick,
                           View.OnLongClickListener onLongClick) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER);
        card.setClickable(true);
        card.setFocusable(true);
        int radius = Math.round(screenH * 0.036f);
        int normalBg = hasPhoto ? 0xB8141A24 : COLOR_CARD_SOLID;
        int pressedBg = hasPhoto ? 0xDD283548 : COLOR_CARD_SOLID_PRESSED;
        card.setBackgroundDrawable(makeButtonBg(normalBg, pressedBg, accentColor, radius, 3));
        card.setOnClickListener(onClick);
        if (onLongClick != null) {
            card.setOnLongClickListener(onLongClick);
        } else {
            card.setOnLongClickListener(new View.OnLongClickListener() {
                @Override
                public boolean onLongClick(View v) {
                    openSettings();
                    return true;
                }
            });
        }

        int availH = screenH - topH - gap * 3;
        int tileH = availH / 2;
        int iconSize = Math.round(tileH * (compact ? 0.34f : 0.36f));

        TileIconView icon = new TileIconView(this, iconType, accentColor);
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(iconSize, iconSize);
        iconLp.bottomMargin = Math.round(tileH * 0.04f);
        card.addView(icon, iconLp);

        TextView titleView = new TextView(this);
        titleView.setText(title);
        titleView.setTextColor(COLOR_TEXT_MAIN);
        titleView.setTypeface(Typeface.DEFAULT_BOLD);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_PX, tileH * (compact ? 0.16f : 0.18f));
        titleView.setGravity(Gravity.CENTER);
        titleView.setSingleLine(true);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        int hPad = Math.max(6, Math.round(screenW * 0.01f));
        titleView.setPadding(hPad, 0, hPad, 0);
        card.addView(titleView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView subView = new TextView(this);
        subView.setText(subtitle);
        subView.setTextColor(COLOR_TEXT_SUB);
        subView.setTextSize(TypedValue.COMPLEX_UNIT_PX, tileH * (compact ? 0.092f : 0.105f));
        subView.setGravity(Gravity.CENTER);
        subView.setSingleLine(true);
        subView.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = Math.max(2, Math.round(tileH * 0.02f));
        subView.setPadding(hPad, 0, hPad, 0);
        card.addView(subView, subLp);

        return card;
    }

    // -------------------------------------------------------------------------
    // Source Actions & Media Control Routing
    // -------------------------------------------------------------------------

    private void syncFromFytBridge() {
        if (fytBridge == null) return;
        int src = fytBridge.getFytSource();
        if (src == FytBridge.SRC_BT_MUSIC) {
            activeSource = "bt";
        } else if (src == FytBridge.SRC_USB_MUSIC) {
            activeSource = "usb";
        } else if (src == FytBridge.SRC_RADIO) {
            activeSource = "radio";
        }
        updateSourceBadge();

        boolean usbPlaying = (usbPlayer != null && usbPlayer.isPlaying());
        if (!usbPlaying) {
            String title = fytBridge.getBtTitle();
            String artist = fytBridge.getBtArtist();
            if (!title.isEmpty() && (src == FytBridge.SRC_BT_MUSIC || "bt".equals(activeSource) || fytBridge.isBtConnected())) {
                nowPlayingTitle = artist.isEmpty() ? title : (title + " - " + artist);
                if (mediaTitleText != null) {
                    mediaTitleText.setText(nowPlayingTitle);
                }
            }
        }
    }

    private void handleMediaButton(int dir) {
        // Built-in USB music player takes priority when active
        if (Prefs.isBuiltinUsbPlayer(this) && usbPlayer != null
                && (usbPlayer.isPlaying() || ("usb".equals(activeSource) && !usbPlayer.getTracks().isEmpty()))) {
            if (fytBridge != null && fytBridge.getFytSource() != FytBridge.SRC_ANDROID_APP) {
                fytBridge.activateAndroidAudioSource();
            }
            if (dir < 0) usbPlayer.prev();
            else if (dir > 0) usbPlayer.next();
            else usbPlayer.togglePlayPause();
            return;
        }

        int keyCode = (dir < 0) ? KeyEvent.KEYCODE_MEDIA_PREVIOUS
                : (dir > 0 ? KeyEvent.KEYCODE_MEDIA_NEXT : KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE);

        int fytSrc = (fytBridge != null) ? fytBridge.getFytSource() : -1;
        boolean useBt = (fytSrc == FytBridge.SRC_BT_MUSIC) || (fytSrc < 0 && "bt".equals(activeSource));
        boolean useUsb = (fytSrc == FytBridge.SRC_USB_MUSIC) || (fytSrc < 0 && "usb".equals(activeSource));

        if (useBt) {
            boolean sent = (fytBridge != null) && fytBridge.controlBtMusic(dir);
            if (!sent) {
                AppLoader.sendMediaControl(this, keyCode, "bt");
            }
            return;
        }

        if (useUsb) {
            boolean sent = (fytBridge != null) && fytBridge.controlUsbMusic(dir);
            if (!sent) {
                AppLoader.sendMediaControl(this, keyCode, "usb");
            }
            return;
        }

        if (fytBridge != null && fytBridge.isBtConnected()) {
            fytBridge.controlBtMusic(dir);
        }
        AppLoader.sendMediaControl(this, keyCode, activeSource);
    }

    private void openYoutube() {
        if (usbPlayer != null) usbPlayer.pause();
        AppLoader.launchYoutube(this);
    }

    private void openBtMusic() {
        if (usbPlayer != null) usbPlayer.pause();
        activeSource = "bt";
        if (fytBridge != null && !fytBridge.getBtTitle().isEmpty()) {
            String t = fytBridge.getBtTitle();
            String a = fytBridge.getBtArtist();
            nowPlayingTitle = a.isEmpty() ? t : (t + " - " + a);
        } else {
            nowPlayingTitle = "เพลง Bluetooth (กด < ▶⏸ >)";
        }
        updateSourceBadge();
        if (mediaTitleText != null) {
            mediaTitleText.setText(nowPlayingTitle);
        }

        if (fytBridge != null && fytBridge.activateBtMusicSource()) {
            AppLoader.toast(this, "สลับเสียงไปเพลง Bluetooth แล้ว");
            return;
        }

        boolean launched = AppLoader.launchBluetoothMusic(this);
        if (launched && Prefs.isAutoReturnBt(this)) {
            handler.removeCallbacks(returnFromBtRunnable);
            handler.postDelayed(returnFromBtRunnable, 1200L);
        }
    }

    private void openUsbMusic() {
        if (!Prefs.isBuiltinUsbPlayer(this)) {
            activeSource = "usb";
            nowPlayingTitle = "เพลง USB (กด < ▶⏸ >)";
            updateSourceBadge();
            if (mediaTitleText != null) mediaTitleText.setText(nowPlayingTitle);
            if (!AppLoader.launchBoundOrCandidate(this,
                    Prefs.KEY_PKG_USB_MUSIC, Prefs.MUSIC_CANDIDATES,
                    "ยังไม่ได้ผูกแอปเพลง USB กดค้างปุ่มพักจอ")) {
                showAppDrawer();
            }
            return;
        }

        String perm = (Build.VERSION.SDK_INT >= 33)
                ? Manifest.permission.READ_MEDIA_AUDIO
                : Manifest.permission.READ_EXTERNAL_STORAGE;
        if (checkSelfPermission(perm) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{perm}, REQ_STORAGE_PERM);
            return;
        }
        showUsbOverlay(usbTracksView.isEmpty());
    }

    private void openRadio() {
        if (usbPlayer != null) usbPlayer.pause();
        activeSource = "radio";
        updateSourceBadge();
        if (!AppLoader.launchBoundOrCandidate(this,
                Prefs.KEY_PKG_RADIO, Prefs.RADIO_CANDIDATES,
                "ยังไม่ได้ผูกแอปวิทยุ FM กดค้างปุ่มพักจอ")) {
            showAppDrawer();
        }
    }

    private void updateSourceBadge() {
        if (sourceBadgeText == null) return;
        if ("bt".equals(activeSource)) {
            sourceBadgeText.setText("เพลง BT");
            sourceBadgeText.setTextColor(0xFF60A5FA);
        } else if ("usb".equals(activeSource)) {
            sourceBadgeText.setText("เพลง USB");
            sourceBadgeText.setTextColor(0xFFFBBF24);
        } else if ("radio".equals(activeSource)) {
            sourceBadgeText.setText("วิทยุ FM");
            sourceBadgeText.setTextColor(0xFF22D3EE);
        } else {
            sourceBadgeText.setText("");
        }
    }

    // -------------------------------------------------------------------------
    // Built-in USB Music Overlay (Playlist + Play All + Shuffle + Rescan)
    // -------------------------------------------------------------------------

    private void buildUsbOverlay() {
        usbOverlay = new FrameLayout(this);
        usbOverlay.setBackgroundColor(0xFF0A0D12);
        usbOverlay.setVisibility(View.GONE);
        usbOverlay.setClickable(true);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(gap, gap, gap, gap);
        usbOverlay.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        // Header Row
        LinearLayout hdr = new LinearLayout(this);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);
        int hdrH = Math.max(54, Math.round(screenH * 0.130f));

        usbHeaderTitle = new TextView(this);
        usbHeaderTitle.setText("เพลงใน USB");
        usbHeaderTitle.setTextColor(0xFFFBBF24);
        usbHeaderTitle.setTypeface(Typeface.DEFAULT_BOLD);
        usbHeaderTitle.setTextSize(TypedValue.COMPLEX_UNIT_PX, hdrH * 0.36f);
        usbHeaderTitle.setSingleLine(true);
        usbHeaderTitle.setEllipsize(TextUtils.TruncateAt.END);
        hdr.addView(usbHeaderTitle, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        int btnH = Math.round(hdrH * 0.80f);
        int bGap = Math.max(6, Math.round(gap * 0.8f));

        TextView playAllBtn = makeUsbActionBtn("เล่นทั้งหมด", 0xFF15803D, 0xFF16A34A, hdrH);
        playAllBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (usbPlayer.getTracks().isEmpty()) {
                    AppLoader.toast(MainActivity.this, "ยังไม่มีเพลงให้เล่น");
                    return;
                }
                if (fytBridge != null) fytBridge.activateAndroidAudioSource();
                usbPlayer.playAll();
                hideUsbOverlay();
            }
        });
        LinearLayout.LayoutParams paLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, btnH);
        paLp.rightMargin = bGap;
        hdr.addView(playAllBtn, paLp);

        usbShuffleBtn = makeUsbActionBtn(
                usbPlayer.isShuffle() ? "สุ่ม: เปิด" : "สุ่ม: ปิด",
                0xFF1D4ED8, 0xFF2563EB, hdrH);
        usbShuffleBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                boolean next = !usbPlayer.isShuffle();
                usbPlayer.setShuffle(next);
                usbShuffleBtn.setText(next ? "สุ่ม: เปิด" : "สุ่ม: ปิด");
            }
        });
        LinearLayout.LayoutParams shLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, btnH);
        shLp.rightMargin = bGap;
        hdr.addView(usbShuffleBtn, shLp);

        TextView scanBtn = makeUsbActionBtn("สแกนใหม่", 0xFF334155, 0xFF475569, hdrH);
        scanBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (usbEmptyText != null) {
                    usbEmptyText.setText("กำลังค้นหาเพลงใน USB...");
                    usbEmptyText.setVisibility(View.VISIBLE);
                }
                usbPlayer.scanAsync();
            }
        });
        LinearLayout.LayoutParams scLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, btnH);
        scLp.rightMargin = bGap;
        hdr.addView(scanBtn, scLp);

        TextView closeBtn = makeUsbActionBtn("ปิด", 0xFFB91C1C, 0xFFDC2626, hdrH);
        closeBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                hideUsbOverlay();
            }
        });
        hdr.addView(closeBtn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, btnH));

        col.addView(hdr, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, hdrH));

        // Horizontal scrollable Folder Filter Bar
        usbFolderScroll = new HorizontalScrollView(this);
        usbFolderScroll.setHorizontalScrollBarEnabled(false);
        usbFolderScroll.setVisibility(View.GONE);
        usbFolderBar = new LinearLayout(this);
        usbFolderBar.setOrientation(LinearLayout.HORIZONTAL);
        usbFolderBar.setGravity(Gravity.CENTER_VERTICAL);
        usbFolderScroll.addView(usbFolderBar, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams folderLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        folderLp.topMargin = gap;
        col.addView(usbFolderScroll, folderLp);

        // Body: Empty state + ListView
        FrameLayout body = new FrameLayout(this);
        LinearLayout.LayoutParams bodyLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        bodyLp.topMargin = gap;
        col.addView(body, bodyLp);

        usbEmptyText = new TextView(this);
        usbEmptyText.setText("กำลังค้นหาเพลงใน USB...");
        usbEmptyText.setTextColor(COLOR_TEXT_SUB);
        usbEmptyText.setTypeface(Typeface.DEFAULT_BOLD);
        usbEmptyText.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(18f, screenH * 0.048f));
        usbEmptyText.setGravity(Gravity.CENTER);
        body.addView(usbEmptyText, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        usbListView = new ListView(this);
        usbListView.setDivider(null);
        usbListView.setDividerHeight(Math.max(6, gap));
        usbListView.setCacheColorHint(Color.TRANSPARENT);
        usbAdapter = new UsbTrackAdapter();
        usbListView.setAdapter(usbAdapter);
        usbListView.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                if (fytBridge != null) fytBridge.activateAndroidAudioSource();
                usbPlayer.playIndex(position);
                hideUsbOverlay();
            }
        });
        body.addView(usbListView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private TextView makeUsbActionBtn(String text, int bg, int bgPressed, int hdrH) {
        TextView btn = new TextView(this);
        btn.setText(text);
        btn.setTextColor(Color.WHITE);
        btn.setTypeface(Typeface.DEFAULT_BOLD);
        btn.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(14f, hdrH * 0.28f));
        btn.setGravity(Gravity.CENTER);
        int hPad = Math.max(12, Math.round(screenW * 0.018f));
        btn.setPadding(hPad, 0, hPad, 0);
        btn.setClickable(true);
        btn.setFocusable(true);
        btn.setBackgroundDrawable(makeButtonBg(bg, bgPressed, 0xFF94A3B8, Math.round(hdrH * 0.20f), 2));
        return btn;
    }

    private void rebuildUsbFolderChips() {
        if (usbFolderScroll == null || usbFolderBar == null || usbPlayer == null) return;
        usbFolderBar.removeAllViews();
        List<String> flds = usbPlayer.getFolders();
        if (usbPlayer.getAllTrackCount() == 0 || flds.isEmpty()) {
            usbFolderScroll.setVisibility(View.GONE);
            return;
        }
        String selected = usbPlayer.getSelectedFolder();
        int chipGap = Math.max(6, Math.round(gap * 0.8f));

        addFolderChip("ทั้งหมด (" + usbPlayer.getAllTrackCount() + ")", "", selected.isEmpty(), chipGap);
        for (int i = 0; i < flds.size(); i++) {
            String f = flds.get(i);
            int cnt = usbPlayer.getFolderTrackCount(f);
            addFolderChip(f + " (" + cnt + ")", f, f.equals(selected), chipGap);
        }
        usbFolderScroll.setVisibility(View.VISIBLE);
    }

    private void addFolderChip(String label, final String folderKey, boolean active, int rightGap) {
        TextView chip = new TextView(this);
        chip.setText(label);
        chip.setTextColor(active ? Color.WHITE : COLOR_TEXT_SUB);
        chip.setTypeface(Typeface.DEFAULT_BOLD);
        chip.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(14f, screenH * 0.032f));
        chip.setSingleLine(true);
        chip.setGravity(Gravity.CENTER);
        int hPad = Math.max(14, Math.round(screenW * 0.020f));
        int vPad = Math.max(8, Math.round(screenH * 0.014f));
        chip.setPadding(hPad, vPad, hPad, vPad);
        chip.setClickable(true);
        chip.setFocusable(true);
        int rad = Math.round(screenH * 0.022f);
        if (active) {
            chip.setBackgroundDrawable(makeButtonBg(0xFF1D4ED8, 0xFF2563EB, 0xFF93C5FD, rad, 2));
        } else {
            chip.setBackgroundDrawable(makeButtonBg(COLOR_CARD_SOLID, COLOR_CARD_SOLID_PRESSED, COLOR_BORDER, rad, 2));
        }
        chip.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                usbPlayer.setSelectedFolder(folderKey);
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = rightGap;
        usbFolderBar.addView(chip, lp);
    }

    private void showUsbOverlay(boolean rescan) {
        if (usbShuffleBtn != null) {
            usbShuffleBtn.setText(usbPlayer.isShuffle() ? "สุ่ม: เปิด" : "สุ่ม: ปิด");
        }
        usbOverlay.setVisibility(View.VISIBLE);
        if (rescan) {
            if (usbEmptyText != null) {
                usbEmptyText.setText("กำลังค้นหาเพลงใน USB...");
                usbEmptyText.setVisibility(View.VISIBLE);
            }
            if (usbListView != null) usbListView.setVisibility(View.GONE);
            usbPlayer.scanAsync();
        } else if (usbAdapter != null) {
            usbAdapter.notifyDataSetChanged();
        }
    }

    private void hideUsbOverlay() {
        if (usbOverlay != null) {
            usbOverlay.setVisibility(View.GONE);
        }
    }

    private final class UsbTrackAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return usbTracksView.size();
        }

        @Override
        public Object getItem(int position) {
            return usbTracksView.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            LinearLayout row;
            TextView titleTv;
            TextView subTv;

            if (convertView instanceof LinearLayout && convertView.getTag() instanceof TextView[]) {
                row = (LinearLayout) convertView;
                TextView[] holder = (TextView[]) row.getTag();
                titleTv = holder[0];
                subTv = holder[1];
            } else {
                row = new LinearLayout(MainActivity.this);
                row.setOrientation(LinearLayout.VERTICAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                int padH = Math.max(14, Math.round(screenW * 0.022f));
                int padV = Math.max(10, Math.round(screenH * 0.020f));
                row.setPadding(padH, padV, padH, padV);

                titleTv = new TextView(MainActivity.this);
                titleTv.setTypeface(Typeface.DEFAULT_BOLD);
                titleTv.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(18f, screenH * 0.044f));
                titleTv.setSingleLine(true);
                titleTv.setEllipsize(TextUtils.TruncateAt.END);
                row.addView(titleTv);

                subTv = new TextView(MainActivity.this);
                subTv.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(13f, screenH * 0.030f));
                subTv.setSingleLine(true);
                subTv.setEllipsize(TextUtils.TruncateAt.END);
                row.addView(subTv);

                row.setTag(new TextView[]{titleTv, subTv});
            }

            UsbMusicPlayer.Track t = usbTracksView.get(position);
            boolean active = (position == usbPlayer.getCurrentIndex());
            int rad = Math.round(screenH * 0.024f);
            if (active) {
                row.setBackgroundDrawable(makeCardDrawable(0xFF1E3A5F, 0xFF38BDF8, rad, 2));
                titleTv.setTextColor(0xFF7DD3FC);
                titleTv.setText((usbPlayer.isPlaying() ? "กำลังเล่น • " : "หยุดอยู่ • ") + t.title);
                subTv.setTextColor(0xFFBAE6FD);
            } else {
                row.setBackgroundDrawable(makeCardDrawable(COLOR_CARD_SOLID, COLOR_BORDER, rad, 2));
                titleTv.setTextColor(COLOR_TEXT_MAIN);
                titleTv.setText(t.title);
                subTv.setTextColor(COLOR_TEXT_SUB);
            }
            subTv.setText(t.folder);
            return row;
        }
    }

    // -------------------------------------------------------------------------
    // Right Control Rail
    // -------------------------------------------------------------------------

    private View buildRightRail() {
        LinearLayout rail = new LinearLayout(this);
        rail.setOrientation(LinearLayout.VERTICAL);
        rail.setBackgroundColor(COLOR_RAIL_BG);
        int pad = Math.max(6, Math.round(gap * 0.65f));
        rail.setPadding(pad, pad, pad, pad);

        LinearLayout wifiBtn = makeRailButtonShell(pad);
        wifiIconView = new TileIconView(this, TileIconView.ICON_WIFI, 0xFF38BDF8);
        int iconSz = Math.round(Math.min(railW * 0.36f, screenH * 0.082f));
        wifiBtn.addView(wifiIconView, new LinearLayout.LayoutParams(iconSz, iconSz));
        wifiLabelText = makeRailLabel("Wi-Fi");
        wifiBtn.addView(wifiLabelText, makeRailLabelLp());
        wifiBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                AppLoader.openWifiSettings(MainActivity.this);
            }
        });
        rail.addView(wifiBtn, makeRailItemLp(pad, false));

        LinearLayout volUpBtn = makeRailButtonShell(pad);
        volUpBtn.addView(new TileIconView(this, TileIconView.ICON_VOL_UP, COLOR_TEXT_MAIN),
                new LinearLayout.LayoutParams(iconSz, iconSz));
        volUpBtn.addView(makeRailLabel("ดังขึ้น"), makeRailLabelLp());
        volUpBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                adjustVolume(true);
            }
        });
        rail.addView(volUpBtn, makeRailItemLp(pad, true));

        LinearLayout volDownBtn = makeRailButtonShell(pad);
        volDownBtn.addView(new TileIconView(this, TileIconView.ICON_VOL_DOWN, COLOR_TEXT_MAIN),
                new LinearLayout.LayoutParams(iconSz, iconSz));
        volDownBtn.addView(makeRailLabel("เบาลง"), makeRailLabelLp());
        volDownBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                adjustVolume(false);
            }
        });
        rail.addView(volDownBtn, makeRailItemLp(pad, true));

        LinearLayout appsBtn = makeRailButtonShell(pad);
        appsBtn.addView(new TileIconView(this, TileIconView.ICON_APPS, 0xFF38BDF8),
                new LinearLayout.LayoutParams(iconSz, iconSz));
        appsBtn.addView(makeRailLabel("แอป"), makeRailLabelLp());
        appsBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showAppDrawer();
            }
        });
        rail.addView(appsBtn, makeRailItemLp(pad, true));

        LinearLayout sleepBtn = makeRailButtonShell(pad);
        sleepBtn.addView(new TileIconView(this, TileIconView.ICON_SLEEP, 0xFFFCA5A5),
                new LinearLayout.LayoutParams(iconSz, iconSz));
        sleepBtn.addView(makeRailLabel("พักจอ"), makeRailLabelLp());
        sleepBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setSleepMode(true);
            }
        });
        sleepBtn.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                openSettings();
                return true;
            }
        });
        rail.addView(sleepBtn, makeRailItemLp(pad, true));

        return rail;
    }

    private LinearLayout makeRailButtonShell(int pad) {
        LinearLayout btn = new LinearLayout(this);
        btn.setOrientation(LinearLayout.VERTICAL);
        btn.setGravity(Gravity.CENTER);
        btn.setClickable(true);
        btn.setFocusable(true);
        int radius = Math.round(screenH * 0.024f);
        btn.setBackgroundDrawable(makeButtonBg(COLOR_RAIL_BTN, COLOR_RAIL_BTN_PRESSED, COLOR_BORDER, radius, 2));
        btn.setPadding(2, pad / 2, 2, pad / 2);
        return btn;
    }

    private TextView makeRailLabel(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(COLOR_TEXT_MAIN);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(12f, railW * 0.145f));
        tv.setGravity(Gravity.CENTER);
        tv.setSingleLine(true);
        return tv;
    }

    private LinearLayout.LayoutParams makeRailLabelLp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Math.max(2, Math.round(screenH * 0.008f));
        return lp;
    }

    private LinearLayout.LayoutParams makeRailItemLp(int pad, boolean topGap) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        if (topGap) lp.topMargin = pad;
        return lp;
    }

    // -------------------------------------------------------------------------
    // Wallpaper Loading (RGB_565, <=800x480, <1 MB RAM)
    // -------------------------------------------------------------------------

    private void applyBackground() {
        if (bgImageView == null || bgScrimView == null) return;

        if (currentBgMode == Prefs.BG_MODE_BLACK) {
            bgImageView.setImageBitmap(null);
            releaseBgBitmap();
            bgImageView.setVisibility(View.GONE);
            bgScrimView.setVisibility(View.GONE);
            currentCustomBgMtime = -1L;
            return;
        }

        Bitmap nextBmp = null;
        if (currentBgMode == Prefs.BG_MODE_CUSTOM) {
            File f = Prefs.getCustomBgFile(this);
            if (f.exists()) {
                nextBmp = decodeSampledFile(f.getAbsolutePath(), 800, 480);
                currentCustomBgMtime = f.lastModified();
            } else {
                currentCustomBgMtime = -1L;
            }
        } else {
            currentCustomBgMtime = -1L;
        }

        if (nextBmp == null) {
            nextBmp = decodeSampledResource(R.drawable.bg_kids, 800, 480);
        }

        Bitmap oldBmp = bgBitmap;
        bgBitmap = nextBmp;
        bgImageView.setImageBitmap(bgBitmap);
        bgImageView.setVisibility(bgBitmap != null ? View.VISIBLE : View.GONE);
        if (oldBmp != null && oldBmp != bgBitmap && !oldBmp.isRecycled()) {
            oldBmp.recycle();
        }

        applyNightModeAndScrim();
    }

    private boolean isNightTimeNow() {
        Calendar cal = Calendar.getInstance();
        int mins = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE);
        // Night hours: 18:30 (1110) through 05:29 (329)
        return (mins >= 18 * 60 + 30) || (mins < 5 * 60 + 30);
    }

    private void applyNightModeAndScrim() {
        boolean night = currentAutoNight && isNightTimeNow();
        currentNightActive = night;

        if (bgScrimView != null) {
            if (currentBgMode == Prefs.BG_MODE_BLACK) {
                bgScrimView.setVisibility(View.GONE);
            } else {
                int scrimColor;
                if (currentBgDim == Prefs.BG_DIM_DARK) {
                    scrimColor = night ? 0x99000000 : 0x8C000000;
                } else if (currentBgDim == Prefs.BG_DIM_MEDIUM) {
                    scrimColor = night ? 0x73000000 : 0x4D000000;
                } else {
                    scrimColor = night ? 0x62000000 : 0x10000000;
                }
                bgScrimView.setBackgroundColor(scrimColor);
                bgScrimView.setVisibility(View.VISIBLE);
            }
        }

        if (!isSleeping) {
            try {
                WindowManager.LayoutParams lp = getWindow().getAttributes();
                lp.screenBrightness = night ? 0.40f : WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE;
                getWindow().setAttributes(lp);
            } catch (Throwable ignored) {
            }
        }
    }

    private void releaseBgBitmap() {
        if (bgBitmap != null && !bgBitmap.isRecycled()) {
            bgBitmap.recycle();
        }
        bgBitmap = null;
    }

    private Bitmap decodeSampledResource(int resId, int reqW, int reqH) {
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeResource(getResources(), resId, bounds);

            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, reqW, reqH);
            opts.inPreferredConfig = Bitmap.Config.RGB_565;
            opts.inDither = true;
            return BitmapFactory.decodeResource(getResources(), resId, opts);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private Bitmap decodeSampledFile(String path, int reqW, int reqH) {
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(path, bounds);

            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, reqW, reqH);
            opts.inPreferredConfig = Bitmap.Config.RGB_565;
            opts.inDither = true;
            return BitmapFactory.decodeFile(path, opts);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static int calculateInSampleSize(int rawW, int rawH, int reqW, int reqH) {
        int inSampleSize = 1;
        if (rawH > reqH || rawW > reqW) {
            int halfH = rawH / 2;
            int halfW = rawW / 2;
            while ((halfH / inSampleSize) >= reqH && (halfW / inSampleSize) >= reqW) {
                inSampleSize *= 2;
            }
        }
        return inSampleSize;
    }

    // -------------------------------------------------------------------------
    // App Drawer Overlay
    // -------------------------------------------------------------------------

    private void buildAppDrawerOverlay() {
        appDrawerOverlay = new FrameLayout(this);
        appDrawerOverlay.setBackgroundColor(0xFF0A0D12);
        appDrawerOverlay.setVisibility(View.GONE);
        appDrawerOverlay.setClickable(true);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(gap, gap, gap, gap);
        appDrawerOverlay.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout hdr = new LinearLayout(this);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);
        int hdrH = Math.max(56, Math.round(screenH * 0.135f));

        TextView title = new TextView(this);
        title.setText("แอปทั้งหมด");
        title.setTextColor(COLOR_TEXT_MAIN);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextSize(TypedValue.COMPLEX_UNIT_PX, hdrH * 0.42f);
        hdr.addView(title, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView settingsBtn = makeHeaderActionBtn("ตั้งค่า", 0xFF1D4ED8, 0xFF2563EB, hdrH);
        settingsBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                hideAppDrawer();
                openSettings();
            }
        });
        LinearLayout.LayoutParams setLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, Math.round(hdrH * 0.82f));
        setLp.rightMargin = gap;
        hdr.addView(settingsBtn, setLp);

        TextView closeBtn = makeHeaderActionBtn("ปิด", 0xFF334155, 0xFF475569, hdrH);
        closeBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                hideAppDrawer();
            }
        });
        hdr.addView(closeBtn, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, Math.round(hdrH * 0.82f)));

        col.addView(hdr, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, hdrH));

        ScrollView scroll = new ScrollView(this);
        appDrawerGridContainer = new LinearLayout(this);
        appDrawerGridContainer.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(appDrawerGridContainer, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout.LayoutParams scrollLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        scrollLp.topMargin = gap;
        col.addView(scroll, scrollLp);
    }

    private TextView makeHeaderActionBtn(String text, int bg, int bgPressed, int hdrH) {
        TextView btn = new TextView(this);
        btn.setText(text);
        btn.setTextColor(Color.WHITE);
        btn.setTypeface(Typeface.DEFAULT_BOLD);
        btn.setTextSize(TypedValue.COMPLEX_UNIT_PX, hdrH * 0.34f);
        btn.setGravity(Gravity.CENTER);
        int hPad = Math.max(20, Math.round(screenW * 0.032f));
        btn.setPadding(hPad, 0, hPad, 0);
        btn.setClickable(true);
        btn.setFocusable(true);
        btn.setBackgroundDrawable(makeButtonBg(bg, bgPressed, 0xFF94A3B8, Math.round(hdrH * 0.22f), 2));
        return btn;
    }

    private void showAppDrawer() {
        appDrawerGridContainer.removeAllViews();
        final List<AppLoader.AppItem> apps = AppLoader.loadInstalledApps(this, true);
        final int cols = 4;
        int cellH = Math.max(96, Math.round(screenH * 0.27f));
        int iconSz = Math.round(cellH * 0.48f);
        int radius = Math.round(screenH * 0.025f);

        LinearLayout row = null;
        for (int i = 0; i < apps.size(); i++) {
            final AppLoader.AppItem item = apps.get(i);
            if (i % cols == 0) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, cellH);
                rowLp.bottomMargin = gap;
                appDrawerGridContainer.addView(row, rowLp);
            }

            LinearLayout tile = new LinearLayout(this);
            tile.setOrientation(LinearLayout.VERTICAL);
            tile.setGravity(Gravity.CENTER);
            tile.setClickable(true);
            tile.setFocusable(true);
            tile.setBackgroundDrawable(makeButtonBg(COLOR_CARD_SOLID, COLOR_CARD_SOLID_PRESSED, COLOR_BORDER, radius, 2));
            tile.setPadding(8, 8, 8, 8);
            tile.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    hideAppDrawer();
                    AppLoader.launchPackage(MainActivity.this, item.packageName);
                }
            });

            ImageView iv = new ImageView(this);
            if (item.icon != null) {
                iv.setImageDrawable(item.icon);
            }
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            tile.addView(iv, new LinearLayout.LayoutParams(iconSz, iconSz));

            TextView tv = new TextView(this);
            tv.setText(item.label);
            tv.setTextColor(COLOR_TEXT_MAIN);
            tv.setTypeface(Typeface.DEFAULT_BOLD);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(14f, cellH * 0.145f));
            tv.setGravity(Gravity.CENTER);
            tv.setSingleLine(true);
            tv.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams tvLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            tvLp.topMargin = Math.max(4, Math.round(cellH * 0.06f));
            tile.addView(tv, tvLp);

            LinearLayout.LayoutParams tileLp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
            if (i % cols != 0) tileLp.leftMargin = gap / 2;
            if (i % cols != cols - 1) tileLp.rightMargin = gap / 2;
            row.addView(tile, tileLp);
        }

        int rem = apps.size() % cols;
        if (rem != 0 && row != null) {
            for (int k = rem; k < cols; k++) {
                View spacer = new View(this);
                LinearLayout.LayoutParams spLp = new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
                if (k != 0) spLp.leftMargin = gap / 2;
                if (k != cols - 1) spLp.rightMargin = gap / 2;
                row.addView(spacer, spLp);
            }
        }

        appDrawerOverlay.setVisibility(View.VISIBLE);
    }

    private void hideAppDrawer() {
        if (appDrawerOverlay != null) {
            appDrawerOverlay.setVisibility(View.GONE);
        }
    }

    private void openSettings() {
        try {
            Intent i = new Intent(this, SettingsActivity.class);
            startActivity(i);
        } catch (Throwable ignored) {
            AppLoader.toast(this, "เปิดหน้าตั้งค่าไม่สำเร็จ");
        }
    }

    // -------------------------------------------------------------------------
    // System Controls: Volume (+ live OSD), Wi-Fi, Clock, Sleep
    // -------------------------------------------------------------------------

    private void toggleMute() {
        boolean targetMuted = !currentMuted;
        if (fytBridge != null && fytBridge.toggleMcuMute()) {
            int cur = Math.max(0, fytBridge.getMcuVol());
            int max = fytBridge.getMcuMaxVol();
            updateVolumeUi(cur, max, targetMuted, true);
            return;
        }
        if (audioManager != null) {
            try {
                audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_TOGGLE_MUTE, AudioManager.FLAG_SHOW_UI);
                int cur = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC);
                int max = Math.max(1, audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
                updateVolumeUi(cur, max, cur == 0, true);
            } catch (Throwable ignored) {
            }
        }
    }

    private void adjustVolume(boolean up) {
        if (fytBridge != null && fytBridge.adjustMcuVolume(up)) {
            int cur = fytBridge.getMcuVol();
            int max = fytBridge.getMcuMaxVol();
            if (cur >= 0) {
                int preview = Math.max(0, Math.min(max, cur + (up ? 1 : -1)));
                updateVolumeUi(preview, max, false, true);
            }
            return;
        }

        int dir = up ? AudioManager.ADJUST_RAISE : AudioManager.ADJUST_LOWER;
        if (audioManager != null) {
            try {
                audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, dir, AudioManager.FLAG_SHOW_UI);
                int cur = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC);
                int max = Math.max(1, audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
                updateVolumeUi(cur, max, false, true);
            } catch (Throwable ignored) {
            }
        }
    }

    @SuppressWarnings("deprecation")
    private void updateWifiStatus() {
        boolean connected = false;
        boolean enabled = false;
        try {
            if (wifiManager != null) {
                enabled = wifiManager.isWifiEnabled();
            }
        } catch (Throwable ignored) {
        }

        if (enabled && connectivityManager != null) {
            try {
                NetworkInfo ni = connectivityManager.getNetworkInfo(ConnectivityManager.TYPE_WIFI);
                if (ni != null && ni.isConnected()) {
                    connected = true;
                }
            } catch (Throwable ignored) {
            }
        }

        if (wifiIconView != null) {
            wifiIconView.setWifiConnected(connected);
        }
        if (wifiLabelText != null) {
            wifiLabelText.setText(connected ? "Wi-Fi ต่ออยู่" : "Wi-Fi");
            wifiLabelText.setTextColor(connected ? 0xFF38BDF8 : 0xFF9CA3AF);
        }
    }

    private void updateClock() {
        if (clockText == null || dateText == null) return;
        Calendar cal = Calendar.getInstance();
        int h = cal.get(Calendar.HOUR_OF_DAY);
        int m = cal.get(Calendar.MINUTE);
        String hh = (h < 10 ? "0" : "") + h;
        String mm = (m < 10 ? "0" : "") + m;
        clockText.setText(hh + ":" + mm);

        int dow = cal.get(Calendar.DAY_OF_WEEK);
        int day = cal.get(Calendar.DAY_OF_MONTH);
        int mon = cal.get(Calendar.MONTH);
        String dayName = (dow >= 1 && dow <= 7) ? THAI_DAYS[dow] : "";
        String monName = (mon >= 0 && mon <= 11) ? THAI_MONTHS[mon] : "";
        dateText.setText(dayName + " " + day + " " + monName);

        boolean nowNight = currentAutoNight && isNightTimeNow();
        if (nowNight != currentNightActive) {
            applyNightModeAndScrim();
        }
    }

    private void setSleepMode(boolean sleep) {
        isSleeping = sleep;
        if (sleepOverlay != null) {
            sleepOverlay.setVisibility(sleep ? View.VISIBLE : View.GONE);
        }
        try {
            WindowManager.LayoutParams lp = getWindow().getAttributes();
            if (sleep) {
                lp.screenBrightness = 0.01f;
                getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            } else {
                boolean night = currentAutoNight && isNightTimeNow();
                lp.screenBrightness = night ? 0.40f : WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE;
                getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            }
            getWindow().setAttributes(lp);
            applyImmersiveMode();
        } catch (Throwable ignored) {
        }
    }

    private static GradientDrawable makeCardDrawable(int bgColor, int strokeColor, int radiusPx, int strokePx) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(bgColor);
        d.setCornerRadius(radiusPx);
        d.setStroke(strokePx, strokeColor);
        return d;
    }

    private static StateListDrawable makeButtonBg(int normalColor, int pressedColor,
                                                  int strokeColor, int radiusPx, int strokePx) {
        StateListDrawable sld = new StateListDrawable();
        sld.addState(new int[]{android.R.attr.state_pressed},
                makeCardDrawable(pressedColor, strokeColor, radiusPx, strokePx));
        sld.addState(new int[]{},
                makeCardDrawable(normalColor, strokeColor, radiusPx, strokePx));
        return sld;
    }
}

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
import android.graphics.drawable.GradientDrawable;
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
import java.util.Locale;

/**
 * Car Home Launcher v1.7.0 — Senior-friendly Thai Automotive Cockpit for 800x480 Android 6.0.1 x86.
 * - Dual selectable themes: Sport HUD (beveled cockpit + 4 right giant buttons) & CarPlay Clean Card.
 * - Legacy themes (Hero 4, 2x2, 3x2) preserved in Settings.
 * - 6 switchable accent colors (Lime, Cyan, Blue, Amber, Red, Purple).
 * - Bundled Prompt font, Let's Encrypt ISRG Root X1/X2 + TLS 1.2 OTA, FM/BT/Music Library overlays.
 */
public class MainActivity extends Activity {

    private static final int REQ_STORAGE_PERM = 201;
    private static final int REQ_LOCATION_PERM = 202;

    private static final int ACCENT_YOUTUBE = 0xFFEF4444;
    private static final int ACCENT_RADIO = 0xFF06B6D4;
    private static final int ACCENT_BT = 0xFF3B82F6;
    private static final int ACCENT_USB = 0xFFF59E0B;
    private static final int ACCENT_MAP = 0xFF22C55E;
    private static final int ACCENT_AUX = 0xFFA855F7;
    private static final int ACCENT_SKY = 0xFF38BDF8;

    private static final String[] THAI_DAYS_SHORT = {
            "", "อา.", "จ.", "อ.", "พ.", "พฤ.", "ศ.", "ส."
    };
    private static final String[] THAI_DAYS_FULL = {
            "", "วันอาทิตย์", "วันจันทร์", "วันอังคาร", "วันพุธ", "วันพฤหัสบดี", "วันศุกร์", "วันเสาร์"
    };
    private static final String[] THAI_MONTHS_SHORT = {
            "ม.ค.", "ก.พ.", "มี.ค.", "เม.ย.", "พ.ค.", "มิ.ย.",
            "ก.ค.", "ส.ค.", "ก.ย.", "ต.ค.", "พ.ย.", "ธ.ค."
    };
    private static final String[] THAI_MONTHS_FULL = {
            "มกราคม", "กุมภาพันธ์", "มีนาคม", "เมษายน", "พฤษภาคม", "มิถุนายน",
            "กรกฎาคม", "สิงหาคม", "กันยายน", "ตุลาคม", "พฤศจิกายน", "ธันวาคม"
    };

    private int screenW = 800;
    private int screenH = 480;
    private int railW;
    private int topH;
    private int gap;

    private int currentGridMode = Prefs.GRID_MODE_SPORT;
    private int currentAccentIndex = 0;
    private int currentAccentColor = 0xFFA3E635;
    private int currentBgMode = Prefs.BG_MODE_KIDS;
    private int currentBgDim = Prefs.BG_DIM_LIGHT;
    private boolean currentAutoNight = true;
    private boolean currentNightActive = false;
    private boolean currentMuted = false;
    private boolean wifiConnected = false;
    private long currentCustomBgMtime = -1L;

    private String activeSource = ""; // "bt", "usb", "radio", ""
    private String nowPlayingTitle = "พร้อมเล่นเพลง (FM / BT / คลังเพลง)";
    private int currentSpeedKmh = -1;
    private boolean pendingUsbAutoResume = false;

    private FrameLayout rootFrame;
    private FrameLayout homeHost;
    private ImageView bgImageView;
    private View bgScrimView;
    private SportDrawable.RoundedPhotoView cardPhotoView;
    private SportDrawable.SportVisualizerView sportVisualizer;
    private Bitmap bgBitmap;
    private LinearLayout topBarView;
    private LinearLayout gridContainer;
    private TextView clockText;
    private TextView dateText;
    private TextView speedPillText;
    private TextView weatherPillText;
    private TextView sourceBadgeText;
    private TextView volumeText;

    private TileIconView mediaSourceIcon;
    private TextView mediaTitleText;
    private FrameLayout mediaPlayBtn;
    private FrameLayout muteBtnFrame;
    private TileIconView muteIconView;
    private LinearLayout tileRadio;
    private LinearLayout tileBt;
    private LinearLayout tileUsb;
    private TileIconView tileRadioIcon;
    private TileIconView tileBtIcon;
    private TileIconView tileUsbIcon;
    private TextView tileRadioLabel;
    private TextView tileBtLabel;
    private TextView tileUsbLabel;

    private LinearLayout wifiRailBtn;
    private TileIconView wifiIconView;
    private TextView wifiLabelText;
    private TextView wifiSubText;

    // Floating Volume OSD
    private LinearLayout volumeOsdOverlay;
    private TextView volumeOsdTitle;
    private View volumeOsdFill;
    private View volumeOsdEmpty;

    // App Drawer Overlay
    private FrameLayout appDrawerOverlay;
    private LinearLayout appDrawerGridContainer;

    // Built-in Music Library Overlay (Internal + USB)
    private FrameLayout usbOverlay;
    private TextView usbHeaderTitle;
    private TextView usbShuffleBtn;
    private TextView usbTabAll;
    private TextView usbTabInternal;
    private TextView usbTabUsb;
    private HorizontalScrollView usbFolderScroll;
    private LinearLayout usbFolderBar;
    private TextView usbEmptyText;
    private ListView usbListView;
    private UsbTrackAdapter usbAdapter;
    private final List<UsbMusicPlayer.Track> usbTracksView = new ArrayList<UsbMusicPlayer.Track>();
    private UsbMusicPlayer usbPlayer;

    // Built-in FM Radio Overlay
    private FrameLayout fmOverlay;
    private TextView fmFreqHeroText;
    private TextView fmRdsSubText;
    private final TextView[] fmPresetViews = new TextView[6];

    // Built-in Bluetooth Overlay
    private FrameLayout btOverlay;
    private TextView btLocalInfoText;
    private TextView btPhoneStatusText;
    private TextView btScanBtn;
    private TextView btReconnectBtn;
    private TextView btCutBtn;
    private TextView btEmptyText;
    private ListView btListView;
    private BtDeviceAdapter btAdapter;
    private final List<FytBridge.BtDevice> btDevicesView = new ArrayList<FytBridge.BtDevice>();
    private boolean btScanning = false;
    private boolean heroMediaBarMode = false;

    private final Runnable btAutoStopScanRunnable = new Runnable() {
        @Override
        public void run() {
            if (!btScanning) return;
            btScanning = false;
            if (fytBridge != null) {
                fytBridge.btStopDiscovery();
            }
            if (btScanBtn != null) {
                btScanBtn.setText("สแกนหา");
            }
        }
    };

    // Giant Night Clock Sleep Overlay
    private FrameLayout sleepOverlay;
    private LinearLayout sleepClockContainer;
    private TextView sleepClockText;
    private TextView sleepDateText;
    private TextView sleepMetaText;
    private TextView sleepModeToggleBtn;
    private boolean isSleeping = false;
    private boolean sleepPitchBlack = false;

    private AudioManager audioManager;
    private WifiManager wifiManager;
    private ConnectivityManager connectivityManager;
    private FytBridge fytBridge;
    private GpsSpeedMonitor gpsMonitor;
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
                maybeFetchWeather();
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

        gpsMonitor = new GpsSpeedMonitor(this, new GpsSpeedMonitor.Listener() {
            @Override
            public void onSpeedChanged(int speedKmh) {
                currentSpeedKmh = speedKmh;
                updateSpeedPill();
                updateSleepTelemetry();
            }
        });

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
                    int src = usbPlayer.getSelectedSource();
                    String base = (src == UsbMusicPlayer.SOURCE_INTERNAL) ? "ในเครื่อง"
                            : (src == UsbMusicPlayer.SOURCE_USB ? "USB" : "คลังเพลง");
                    String prefix = sel.isEmpty() ? base : sel;
                    usbHeaderTitle.setText(prefix + " (" + tracks.size() + ")");
                }
                updateUsbSourceTabs();
                rebuildUsbFolderChips();
                if (usbEmptyText != null) {
                    usbEmptyText.setText(scanNote);
                    usbEmptyText.setVisibility(tracks.isEmpty() ? View.VISIBLE : View.GONE);
                }
                if (usbListView != null) {
                    usbListView.setVisibility(tracks.isEmpty() ? View.GONE : View.VISIBLE);
                }

                if (pendingUsbAutoResume) {
                    pendingUsbAutoResume = false;
                    if (!tracks.isEmpty() && !isSleeping && Prefs.isBuiltinUsbPlayer(MainActivity.this)
                            && Prefs.isUsbAutoResume(MainActivity.this)) {
                        if (fytBridge != null) fytBridge.activateAndroidAudioSource();
                        usbPlayer.autoResumeSavedTrack();
                    }
                }
            }

            @Override
            public void onPlaybackChanged() {
                if (usbAdapter != null) usbAdapter.notifyDataSetChanged();
                UsbMusicPlayer.Track cur = usbPlayer.getCurrentTrack();
                if (cur != null) {
                    activeSource = "usb";
                    nowPlayingTitle = (usbPlayer.isPlaying() ? "" : "[หยุด] ") + cur.title;
                    updateMediaBarDisplay();
                    updateSourceBadge();
                    updateDockActiveStates();
                }
            }
        });

        DisplayMetrics dm = getResources().getDisplayMetrics();
        screenW = Math.max(dm.widthPixels, 480);
        screenH = Math.max(dm.heightPixels, 320);

        railW = Math.round(screenW * 0.145f);
        if (railW < 92) railW = 92;
        if (railW > 180) railW = 180;

        topH = Math.round(screenH * 0.132f);
        if (topH < 50) topH = 50;
        if (topH > 96) topH = 96;

        gap = Math.max(7, Math.round(screenH * 0.018f));

        currentGridMode = Prefs.getGridMode(this);
        currentAccentIndex = Prefs.getAccentIndex(this);
        currentAccentColor = Prefs.getAccentColor(this);
        currentBgMode = Prefs.getBgMode(this);
        currentBgDim = Prefs.getBgDim(this);
        currentAutoNight = Prefs.isAutoNight(this);
        currentNightActive = currentAutoNight && isNightTimeNow();

        buildRootUi();
        setContentView(rootFrame);

        rebuildHomeLayout();
        registerReceivers();
        maybeFetchWeather();

        // Schedule USB auto-resume on fresh launch if enabled & saved track exists
        if (Prefs.isBuiltinUsbPlayer(this) && Prefs.isUsbAutoResume(this)
                && !Prefs.getUsbLastPath(this).isEmpty() && hasStoragePermission()) {
            pendingUsbAutoResume = true;
            handler.postDelayed(new Runnable() {
                @Override
                public void run() {
                    if (pendingUsbAutoResume && usbPlayer != null) {
                        usbPlayer.scanAsync();
                    }
                }
            }, 1500L);
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        hideAllOverlays();
        setSleepMode(false);
    }

    @Override
    protected void onResume() {
        super.onResume();
        applyImmersiveMode();

        int newMode = Prefs.getGridMode(this);
        int newAccentIdx = Prefs.getAccentIndex(this);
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
        boolean themeChanged = (newMode != currentGridMode) || (newAccentIdx != currentAccentIndex)
                || (newBg != currentBgMode);

        currentGridMode = newMode;
        currentAccentIndex = newAccentIdx;
        currentAccentColor = Prefs.getAccentColor(this);
        currentBgMode = newBg;
        currentBgDim = newDim;
        currentAutoNight = newAutoNight;
        currentNightActive = newNightActive;

        if (themeChanged) {
            rebuildHomeLayout();
        } else if (bgChanged) {
            applyBackground();
        } else if (nightChanged) {
            applyNightModeAndScrim();
        }

        if (Prefs.isShowGpsSpeed(this)) {
            if (gpsMonitor.hasLocationPermission()) {
                gpsMonitor.start();
            } else if (!Prefs.isGpsPermAsked(this)) {
                Prefs.setGpsPermAsked(this, true);
                try {
                    requestPermissions(new String[]{
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                    }, REQ_LOCATION_PERM);
                } catch (Throwable ignored) {
                }
            }
        } else {
            gpsMonitor.stop();
            currentSpeedKmh = -1;
        }

        updateClock();
        updateWifiStatus();
        updateSpeedPill();
        updateWeatherPill();
        updateSourceBadge();
        updateMediaBarDisplay();
        maybeFetchWeather();
    }

    @Override
    protected void onPause() {
        if (gpsMonitor != null) {
            gpsMonitor.stop();
        }
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        if (gpsMonitor != null) {
            gpsMonitor.stop();
        }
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
        if (btOverlay != null && btOverlay.getVisibility() == View.VISIBLE) {
            hideBtOverlay();
            return;
        }
        if (fmOverlay != null && fmOverlay.getVisibility() == View.VISIBLE) {
            hideFmOverlay();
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
        } else if (requestCode == REQ_LOCATION_PERM) {
            if (grantResults != null && grantResults.length > 0
                    && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                if (Prefs.isShowGpsSpeed(this) && gpsMonitor != null) {
                    gpsMonitor.start();
                }
            }
        }
    }

    private boolean hasStoragePermission() {
        String perm = (Build.VERSION.SDK_INT >= 33)
                ? Manifest.permission.READ_MEDIA_AUDIO
                : Manifest.permission.READ_EXTERNAL_STORAGE;
        return checkSelfPermission(perm) == PackageManager.PERMISSION_GRANTED;
    }

    private void hideAllOverlays() {
        hideAppDrawer();
        hideUsbOverlay();
        hideFmOverlay();
        hideBtOverlay();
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
        if ("radio".equals(activeSource)) return;
        try {
            Bundle ex = intent.getExtras();
            if (ex == null) return;
            String title = firstNonEmpty(ex, "track", "title", "music_title", "song", "name");
            String artist = firstNonEmpty(ex, "artist", "singer", "author");
            if (!title.isEmpty()) {
                nowPlayingTitle = artist.isEmpty() ? title : (title + " - " + artist);
                updateMediaBarDisplay();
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
        rootFrame.setBackgroundColor(0xFF06080C);

        homeHost = new FrameLayout(this);
        rootFrame.addView(homeHost, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Floating Volume OSD centered near top (auto-hides in 2.5s)
        buildVolumeOsd();
        FrameLayout.LayoutParams osdLp = new FrameLayout.LayoutParams(
                Math.round(screenW * 0.44f), ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        osdLp.topMargin = Math.round(screenH * 0.045f);
        rootFrame.addView(volumeOsdOverlay, osdLp);

        buildAppDrawerOverlay();
        rootFrame.addView(appDrawerOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        buildUsbOverlay();
        rootFrame.addView(usbOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        buildFmOverlay();
        rootFrame.addView(fmOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        buildBtOverlay();
        rootFrame.addView(btOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        buildSleepOverlay();
        rootFrame.addView(sleepOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private void resetHomeRefs() {
        bgImageView = null;
        bgScrimView = null;
        cardPhotoView = null;
        sportVisualizer = null;
        topBarView = null;
        gridContainer = null;
        clockText = null;
        dateText = null;
        speedPillText = null;
        weatherPillText = null;
        sourceBadgeText = null;
        volumeText = null;
        mediaSourceIcon = null;
        mediaTitleText = null;
        mediaPlayBtn = null;
        muteBtnFrame = null;
        muteIconView = null;
        tileRadio = null;
        tileBt = null;
        tileUsb = null;
        tileRadioIcon = null;
        tileBtIcon = null;
        tileUsbIcon = null;
        tileRadioLabel = null;
        tileBtLabel = null;
        tileUsbLabel = null;
        wifiRailBtn = null;
        wifiIconView = null;
        wifiLabelText = null;
        wifiSubText = null;
        heroMediaBarMode = false;
    }

    private void rebuildHomeLayout() {
        if (homeHost == null) return;
        homeHost.removeAllViews();
        resetHomeRefs();

        if (currentGridMode == Prefs.GRID_MODE_SPORT) {
            buildSportHudHome();
        } else if (currentGridMode == Prefs.GRID_MODE_CARPLAY) {
            buildCarPlayHome();
        } else {
            buildLegacyPhotoHome();
        }

        applyBackground();
        updateClock();
        updateWifiStatus();
        updateSpeedPill();
        updateWeatherPill();
        updateSourceBadge();
        updateMediaBarDisplay();
        updateDockActiveStates();
        if (fytBridge != null) {
            updateVolumeUi(fytBridge.getMcuVol(), fytBridge.getMcuMaxVol(), fytBridge.isMcuMuted(), false);
        }
    }

    private void buildLegacyPhotoHome() {
        LinearLayout mainRow = new LinearLayout(this);
        mainRow.setOrientation(LinearLayout.HORIZONTAL);
        homeHost.addView(mainRow, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        FrameLayout leftFrame = new FrameLayout(this);
        leftFrame.setBackgroundColor(UiStyle.COLOR_BG);
        mainRow.addView(leftFrame, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));

        bgImageView = new ImageView(this);
        bgImageView.setScaleType(ImageView.ScaleType.CENTER_CROP);
        leftFrame.addView(bgImageView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        bgScrimView = new View(this);
        leftFrame.addView(bgScrimView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout leftCol = new LinearLayout(this);
        leftCol.setOrientation(LinearLayout.VERTICAL);
        leftCol.setPadding(gap, gap, gap, gap);
        leftFrame.addView(leftCol, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        topBarView = buildTopBar();
        leftCol.addView(topBarView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, topH));

        gridContainer = new LinearLayout(this);
        gridContainer.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams gridLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        gridLp.topMargin = gap;
        leftCol.addView(gridContainer, gridLp);

        updateTopBarStyle();
        rebuildShortcutGrid();

        View divider = new View(this);
        divider.setBackgroundColor(0x28FFFFFF);
        mainRow.addView(divider, new LinearLayout.LayoutParams(1, ViewGroup.LayoutParams.MATCH_PARENT));
        mainRow.addView(buildRightRail(), new LinearLayout.LayoutParams(
                railW, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    // -------------------------------------------------------------------------
    // Theme 1: Sport HUD (Beveled Cockpit + 6 Switchable Accent Colors)
    // -------------------------------------------------------------------------

    private void buildSportHudHome() {
        final int accent = currentAccentColor;
        final int accentDark = UiStyle.withAlpha(accent, 0xCC);
        final int accentBorder = UiStyle.withAlpha(accent, 0xA8);
        final int contrast = Prefs.getAccentContrastText(accent);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.HORIZONTAL);
        root.setBackgroundColor(0xFF06080C);
        int pad = Math.max(8, Math.round(screenH * 0.020f));
        root.setPadding(pad, pad, pad, pad);
        homeHost.addView(root, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // 1. Left HUD Status Column (~21.5% width)
        int leftW = Math.max(140, Math.round(screenW * 0.212f));
        LinearLayout leftHud = new LinearLayout(this);
        leftHud.setOrientation(LinearLayout.VERTICAL);
        leftHud.setBackgroundDrawable(new SportDrawable.BevelDrawable(
                0xFF141A22, 0xFF0A0E14, accentBorder,
                16f, 6f, 16f, 6f, 2.2f, false, false, 0));
        int lPadH = Math.round(leftW * 0.08f);
        int lPadV = Math.round(screenH * 0.028f);
        leftHud.setPadding(lPadH, lPadV, lPadH, lPadV);

        clockText = new TextView(this);
        clockText.setTextColor(0xFFFFFFFF);
        FontCache.applyBold(clockText);
        clockText.setIncludeFontPadding(false);
        clockText.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(30f, screenH * 0.082f));
        clockText.setSingleLine(true);
        leftHud.addView(clockText);

        dateText = new TextView(this);
        dateText.setTextColor(0xFFCBD5E1);
        FontCache.applyMedium(dateText);
        dateText.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(13f, screenH * 0.032f));
        dateText.setSingleLine(true);
        LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dLp.topMargin = 2;
        leftHud.addView(dateText, dLp);

        leftHud.addView(makeSportDivider(), makeSportDivLp());

        // Weather + GPS speed block
        LinearLayout envBlock = new LinearLayout(this);
        envBlock.setOrientation(LinearLayout.VERTICAL);
        envBlock.setGravity(Gravity.CENTER_VERTICAL);
        weatherPillText = new TextView(this);
        weatherPillText.setText("--°C");
        weatherPillText.setTextColor(0xFFF8FAFC);
        FontCache.applyBold(weatherPillText);
        weatherPillText.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(20f, screenH * 0.056f));
        weatherPillText.setSingleLine(true);
        envBlock.addView(weatherPillText);

        speedPillText = new TextView(this);
        speedPillText.setTextColor(accent);
        FontCache.applyBold(speedPillText);
        speedPillText.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(13f, screenH * 0.030f));
        speedPillText.setSingleLine(true);
        speedPillText.setVisibility(View.GONE);
        envBlock.addView(speedPillText);
        leftHud.addView(envBlock, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 0.95f));

        leftHud.addView(makeSportDivider(), makeSportDivLp());

        // Clickable Wi-Fi status row
        LinearLayout wifiRow = new LinearLayout(this);
        wifiRow.setOrientation(LinearLayout.HORIZONTAL);
        wifiRow.setGravity(Gravity.CENTER_VERTICAL);
        wifiRow.setClickable(true);
        wifiRow.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                AppLoader.openWifiSettings(MainActivity.this);
            }
        });
        int wIconSz = Math.max(24, Math.round(screenH * 0.062f));
        wifiIconView = new TileIconView(this, TileIconView.ICON_WIFI, accent);
        wifiRow.addView(wifiIconView, new LinearLayout.LayoutParams(wIconSz, wIconSz));

        LinearLayout wifiTxtCol = new LinearLayout(this);
        wifiTxtCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams wtLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        wtLp.leftMargin = 8;

        wifiLabelText = new TextView(this);
        wifiLabelText.setText("Wi-Fi");
        wifiLabelText.setTextColor(0xFFFFFFFF);
        FontCache.applyBold(wifiLabelText);
        wifiLabelText.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(14f, screenH * 0.034f));
        wifiLabelText.setSingleLine(true);
        wifiTxtCol.addView(wifiLabelText);

        wifiSubText = new TextView(this);
        wifiSubText.setText("ไม่ได้ต่อ");
        wifiSubText.setTextColor(0xFF94A3B8);
        FontCache.applyMedium(wifiSubText);
        wifiSubText.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(12f, screenH * 0.026f));
        wifiSubText.setSingleLine(true);
        wifiTxtCol.addView(wifiSubText);

        wifiRow.addView(wifiTxtCol, wtLp);
        leftHud.addView(wifiRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1.0f));

        leftHud.addView(makeSportDivider(), makeSportDivLp());

        // Clickable Volume / Mute row
        LinearLayout volRow = new LinearLayout(this);
        volRow.setOrientation(LinearLayout.HORIZONTAL);
        volRow.setGravity(Gravity.CENTER_VERTICAL);
        volRow.setClickable(true);
        volRow.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleMute();
            }
        });
        muteIconView = new TileIconView(this, TileIconView.ICON_VOL_UP, accent);
        volRow.addView(muteIconView, new LinearLayout.LayoutParams(wIconSz, wIconSz));

        volumeText = new TextView(this);
        volumeText.setText("เสียง --");
        volumeText.setTextColor(0xFFFFFFFF);
        FontCache.applyBold(volumeText);
        volumeText.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(16f, screenH * 0.042f));
        volumeText.setSingleLine(true);
        LinearLayout.LayoutParams vtLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        vtLp.leftMargin = 8;
        volRow.addView(volumeText, vtLp);
        leftHud.addView(volRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 0.9f));

        root.addView(leftHud, new LinearLayout.LayoutParams(leftW, ViewGroup.LayoutParams.MATCH_PARENT));

        // 2. Center Main Cockpit Column
        LinearLayout center = new LinearLayout(this);
        center.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        cLp.leftMargin = pad;
        cLp.rightMargin = pad;
        root.addView(center, cLp);

        // Hero Sport Card
        LinearLayout heroCard = new LinearLayout(this);
        heroCard.setOrientation(LinearLayout.VERTICAL);
        heroCard.setBackgroundDrawable(new SportDrawable.BevelDrawable(
                0xFF151C25, 0xFF0A0E14, accentBorder,
                6f, 20f, 6f, 20f, 2.2f, true, true, accentDark));
        int chPad = Math.round(screenW * 0.016f);
        int cvPad = Math.round(screenH * 0.024f);
        heroCard.setPadding(chPad, cvPad + 4, chPad, cvPad + 4);

        LinearLayout heroTop = new LinearLayout(this);
        heroTop.setOrientation(LinearLayout.HORIZONTAL);
        heroTop.setGravity(Gravity.CENTER_VERTICAL);

        int photoW = Math.round(screenW * 0.258f);
        cardPhotoView = new SportDrawable.RoundedPhotoView(
                this, 14f, UiStyle.withAlpha(accent, 0x45), 1.5f);
        heroTop.addView(cardPhotoView, new LinearLayout.LayoutParams(
                photoW, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout metaCol = new LinearLayout(this);
        metaCol.setOrientation(LinearLayout.VERTICAL);
        metaCol.setGravity(Gravity.CENTER_VERTICAL);
        metaCol.setClickable(true);
        metaCol.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openActiveSourceOverlay();
            }
        });
        LinearLayout.LayoutParams mcLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        mcLp.leftMargin = chPad;

        sourceBadgeText = new TextView(this);
        sourceBadgeText.setText("คลังเพลง");
        sourceBadgeText.setTextColor(contrast);
        FontCache.applyBold(sourceBadgeText);
        sourceBadgeText.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(13f, screenH * 0.031f));
        sourceBadgeText.setSingleLine(true);
        sourceBadgeText.setPadding(14, 4, 14, 4);
        sourceBadgeText.setBackgroundDrawable(new SportDrawable.BevelDrawable(
                accent, accent, accent, 4f, 10f, 4f, 10f, 0f, false, false, 0));
        metaCol.addView(sourceBadgeText, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        mediaTitleText = new TextView(this);
        mediaTitleText.setText(nowPlayingTitle);
        mediaTitleText.setTextColor(0xFFFFFFFF);
        FontCache.applyBold(mediaTitleText);
        mediaTitleText.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(16f, screenH * 0.041f));
        mediaTitleText.setMaxLines(2);
        mediaTitleText.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams mtLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mtLp.topMargin = Math.max(8, Math.round(screenH * 0.018f));
        metaCol.addView(mediaTitleText, mtLp);

        sportVisualizer = new SportDrawable.SportVisualizerView(this, accent);
        LinearLayout.LayoutParams vizLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(24, Math.round(screenH * 0.068f)));
        vizLp.topMargin = Math.max(8, Math.round(screenH * 0.018f));
        metaCol.addView(sportVisualizer, vizLp);

        heroTop.addView(metaCol, mcLp);
        heroCard.addView(heroTop, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // Giant 3-button beveled media transport row
        int ctrlH = Math.max(54, Math.round(screenH * 0.132f));
        LinearLayout ctrlRow = new LinearLayout(this);
        ctrlRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams ctrlLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ctrlH);
        ctrlLp.topMargin = Math.max(8, Math.round(screenH * 0.022f));

        int iconSz = Math.round(ctrlH * 0.48f);
        View prevBtn = makeSportMediaBtn(TileIconView.ICON_PREV, 0xFFFFFFFF, false, accent, contrast, iconSz,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        handleMediaButton(-1);
                    }
                });
        ctrlRow.addView(prevBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.0f));

        mediaPlayBtn = (FrameLayout) makeSportMediaBtn(TileIconView.ICON_PLAY_PAUSE, contrast, true, accent, contrast,
                iconSz + 2, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        handleMediaButton(0);
                    }
                });
        LinearLayout.LayoutParams ppLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.28f);
        ppLp.leftMargin = pad;
        ctrlRow.addView(mediaPlayBtn, ppLp);

        View nextBtn = makeSportMediaBtn(TileIconView.ICON_NEXT, 0xFFFFFFFF, false, accent, contrast, iconSz,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        handleMediaButton(1);
                    }
                });
        LinearLayout.LayoutParams nxLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.0f);
        nxLp.leftMargin = pad;
        ctrlRow.addView(nextBtn, nxLp);

        heroCard.addView(ctrlRow, ctrlLp);
        center.addView(heroCard, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // Bottom 4 beveled source dock buttons
        int dockH = Math.max(70, Math.round(screenH * 0.168f));
        LinearLayout dockRow = new LinearLayout(this);
        dockRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams dkLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dockH);
        dkLp.topMargin = pad;

        LinearLayout ytTile = buildSportDockTile(TileIconView.ICON_YOUTUBE, "YouTube", ACCENT_YOUTUBE, false, dockH,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        openYoutube();
                    }
                }, null, 0);
        dockRow.addView(ytTile, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));

        tileRadio = buildSportDockTile(TileIconView.ICON_RADIO, "วิทยุ FM", 0xFFFFFFFF, "radio".equals(activeSource), dockH,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        onRadioTileClick();
                    }
                }, new View.OnLongClickListener() {
                    @Override
                    public boolean onLongClick(View v) {
                        openFmOverlay();
                        return true;
                    }
                }, 1);
        LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        rLp.leftMargin = pad;
        dockRow.addView(tileRadio, rLp);

        tileBt = buildSportDockTile(TileIconView.ICON_BLUETOOTH, "เพลง BT", 0xFFFFFFFF, "bt".equals(activeSource), dockH,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        onBtTileClick();
                    }
                }, new View.OnLongClickListener() {
                    @Override
                    public boolean onLongClick(View v) {
                        openBtOverlay();
                        return true;
                    }
                }, 2);
        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        bLp.leftMargin = pad;
        dockRow.addView(tileBt, bLp);

        tileUsb = buildSportDockTile(TileIconView.ICON_MUSIC, "คลังเพลง", 0xFFFFFFFF, "usb".equals(activeSource), dockH,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        openUsbMusic();
                    }
                }, null, 3);
        LinearLayout.LayoutParams uLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        uLp.leftMargin = pad;
        dockRow.addView(tileUsb, uLp);

        center.addView(dockRow, dkLp);

        // 3. Right 4 Giant Beveled Control Buttons
        int rightW = Math.max(96, Math.round(screenW * 0.145f));
        LinearLayout rightCol = new LinearLayout(this);
        rightCol.setOrientation(LinearLayout.VERTICAL);

        View.OnLongClickListener eqLong = new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                AppLoader.launchEq(MainActivity.this);
                return true;
            }
        };

        rightCol.addView(makeSportRailBtn(TileIconView.ICON_VOL_UP, "ดังขึ้น", accent, rightW,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        adjustVolume(true);
                    }
                }, eqLong), makeRailItemLp(pad, false));

        rightCol.addView(makeSportRailBtn(TileIconView.ICON_VOL_DOWN, "เบาลง", accent, rightW,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        adjustVolume(false);
                    }
                }, eqLong), makeRailItemLp(pad, true));

        rightCol.addView(makeSportRailBtn(TileIconView.ICON_APPS, "แอป", accent, rightW,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        showAppDrawer();
                    }
                }, null), makeRailItemLp(pad, true));

        rightCol.addView(makeSportRailBtn(TileIconView.ICON_SLEEP, "พักจอ", accent, rightW,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        setSleepMode(true);
                    }
                }, new View.OnLongClickListener() {
                    @Override
                    public boolean onLongClick(View v) {
                        openSettings();
                        return true;
                    }
                }), makeRailItemLp(pad, true));

        root.addView(rightCol, new LinearLayout.LayoutParams(rightW, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private View makeSportDivider() {
        View v = new View(this);
        v.setBackgroundColor(0x28FFFFFF);
        return v;
    }

    private LinearLayout.LayoutParams makeSportDivLp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 1);
        lp.topMargin = Math.max(4, Math.round(screenH * 0.012f));
        lp.bottomMargin = Math.max(4, Math.round(screenH * 0.012f));
        return lp;
    }

    private View makeSportMediaBtn(int iconType, int iconColor, boolean primary,
                                   int accent, int contrast, int iconSz, View.OnClickListener onClick) {
        FrameLayout f = new FrameLayout(this);
        f.setClickable(true);
        f.setFocusable(true);
        if (primary) {
            f.setBackgroundDrawable(SportDrawable.makeBevelButton(
                    accent, UiStyle.withAlpha(accent, 0xE6),
                    UiStyle.withAlpha(accent, 0xC8), accent,
                    accent, 0xFFFFFFFF, 14f, 6f, 14f, 6f, 1.5f, false, 0));
        } else {
            f.setBackgroundDrawable(SportDrawable.makeBevelButton(
                    0xFF1A222E, 0xFF11161F, 0xFF283446, 0xFF1A222E,
                    0xFF3A4658, accent, 14f, 6f, 14f, 6f, 1.5f, false, 0));
        }
        f.setOnClickListener(onClick);
        TileIconView ic = new TileIconView(this, iconType, iconColor);
        f.addView(ic, new FrameLayout.LayoutParams(iconSz, iconSz, Gravity.CENTER));
        return f;
    }

    private LinearLayout buildSportDockTile(int iconType, String label, int iconColor,
                                            boolean active, int dockH,
                                            View.OnClickListener onClick,
                                            View.OnLongClickListener onLongClick, int slot) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER);
        card.setClickable(true);
        card.setFocusable(true);
        card.setOnClickListener(onClick);
        card.setOnLongClickListener(onLongClick != null ? onLongClick : new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                openSettings();
                return true;
            }
        });

        int iconSz = Math.round(dockH * 0.42f);
        TileIconView ic = new TileIconView(this, iconType, active ? Prefs.getAccentContrastText(currentAccentColor) : iconColor);
        card.addView(ic, new LinearLayout.LayoutParams(iconSz, iconSz));

        TextView tv = new TextView(this);
        tv.setText(label);
        FontCache.applyBold(tv);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(13f, dockH * 0.20f));
        tv.setSingleLine(true);
        tv.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tLp.topMargin = 3;
        card.addView(tv, tLp);

        if (slot == 1) { tileRadioIcon = ic; tileRadioLabel = tv; }
        else if (slot == 2) { tileBtIcon = ic; tileBtLabel = tv; }
        else if (slot == 3) { tileUsbIcon = ic; tileUsbLabel = tv; }

        int accent = currentAccentColor;
        if (active) {
            int contrast = Prefs.getAccentContrastText(accent);
            card.setBackgroundDrawable(SportDrawable.makeBevelButton(
                    accent, UiStyle.withAlpha(accent, 0xE6),
                    UiStyle.withAlpha(accent, 0xC8), accent,
                    accent, 0xFFFFFFFF, 14f, 6f, 14f, 6f, 1.5f, false, 0));
            tv.setTextColor(contrast);
        } else {
            card.setBackgroundDrawable(SportDrawable.makeBevelButton(
                    0xFF171E28, 0xFF0F141C, 0xFF253042, 0xFF18202B,
                    0xFF334155, accent, 14f, 6f, 14f, 6f, 1.5f, false, 0));
            tv.setTextColor(0xFFE2E8F0);
        }
        return card;
    }

    private LinearLayout makeSportRailBtn(int iconType, String label, int accent, int rightW,
                                          View.OnClickListener onClick, View.OnLongClickListener onLongClick) {
        LinearLayout btn = new LinearLayout(this);
        btn.setOrientation(LinearLayout.VERTICAL);
        btn.setGravity(Gravity.CENTER);
        btn.setClickable(true);
        btn.setFocusable(true);
        btn.setBackgroundDrawable(SportDrawable.makeBevelButton(
                0xFF1A222E, 0xFF10161E, 0xFF283446, 0xFF1A222E,
                UiStyle.withAlpha(accent, 0x88), accent,
                14f, 4f, 4f, 14f, 2f, false, 0));
        btn.setOnClickListener(onClick);
        if (onLongClick != null) btn.setOnLongClickListener(onLongClick);

        int iconSz = Math.round(Math.min(rightW * 0.36f, screenH * 0.080f));
        btn.addView(new TileIconView(this, iconType, 0xFFFFFFFF),
                new LinearLayout.LayoutParams(iconSz, iconSz));

        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(0xFFFFFFFF);
        FontCache.applyBold(tv);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(12.5f, rightW * 0.140f));
        tv.setSingleLine(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = 4;
        btn.addView(tv, lp);
        return btn;
    }

    // -------------------------------------------------------------------------
    // Theme 2: CarPlay Clean Card (Minimalist Dark + Accent Border Highlight)
    // -------------------------------------------------------------------------

    private void buildCarPlayHome() {
        final int accent = currentAccentColor;
        final int contrast = Prefs.getAccentContrastText(accent);

        LinearLayout mainRow = new LinearLayout(this);
        mainRow.setOrientation(LinearLayout.HORIZONTAL);
        mainRow.setBackgroundColor(0xFF070A10);
        homeHost.addView(mainRow, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        int pad = Math.max(8, Math.round(screenH * 0.020f));
        LinearLayout leftCol = new LinearLayout(this);
        leftCol.setOrientation(LinearLayout.VERTICAL);
        leftCol.setPadding(pad, pad, pad, pad);
        mainRow.addView(leftCol, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));

        // 1. Clean Top Status Bar with "|" dividers
        int barTopH = Math.max(48, Math.round(screenH * 0.115f));
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setBackgroundDrawable(UiStyle.makeFlatCard(0xFF0F141E, 0x26FFFFFF, Math.round(barTopH * 0.30f), 1));
        int tpH = Math.round(screenW * 0.022f);
        topBar.setPadding(tpH, 0, tpH, 0);

        clockText = new TextView(this);
        clockText.setTextColor(0xFFFFFFFF);
        FontCache.applyBold(clockText);
        clockText.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(22f, barTopH * 0.48f));
        clockText.setSingleLine(true);
        topBar.addView(clockText);

        topBar.addView(makeCarPlayDivider(barTopH));

        dateText = new TextView(this);
        dateText.setTextColor(0xFFCBD5E1);
        FontCache.applyMedium(dateText);
        dateText.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(14f, barTopH * 0.30f));
        dateText.setSingleLine(true);
        topBar.addView(dateText);

        weatherPillText = new TextView(this);
        weatherPillText.setTextColor(0xFFE2E8F0);
        FontCache.applyMedium(weatherPillText);
        weatherPillText.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(14f, barTopH * 0.30f));
        weatherPillText.setSingleLine(true);
        LinearLayout.LayoutParams wpLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wpLp.leftMargin = Math.round(screenW * 0.020f);
        topBar.addView(weatherPillText, wpLp);

        speedPillText = new TextView(this);
        speedPillText.setTextColor(accent);
        FontCache.applyBold(speedPillText);
        speedPillText.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(13f, barTopH * 0.28f));
        speedPillText.setSingleLine(true);
        speedPillText.setVisibility(View.GONE);
        LinearLayout.LayoutParams spLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        spLp.leftMargin = Math.round(screenW * 0.018f);
        topBar.addView(speedPillText, spLp);

        View topSpacer = new View(this);
        topBar.addView(topSpacer, new LinearLayout.LayoutParams(0, 1, 1f));

        volumeText = new TextView(this);
        volumeText.setText("เสียง --");
        volumeText.setTextColor(0xFFE2E8F0);
        FontCache.applyBold(volumeText);
        volumeText.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(14f, barTopH * 0.30f));
        volumeText.setSingleLine(true);
        volumeText.setClickable(true);
        volumeText.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleMute();
            }
        });
        topBar.addView(volumeText);
        leftCol.addView(topBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, barTopH));

        // 2. Main Clean Media Card (photo left, big title + 3 media controls right)
        LinearLayout heroCard = new LinearLayout(this);
        heroCard.setOrientation(LinearLayout.HORIZONTAL);
        heroCard.setGravity(Gravity.CENTER_VERTICAL);
        heroCard.setBackgroundDrawable(UiStyle.makeFlatCard(0xFF121824, 0x26FFFFFF, 20, 1));
        int chPad = Math.round(screenW * 0.020f);
        heroCard.setPadding(chPad, chPad, chPad, chPad);
        LinearLayout.LayoutParams hcLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        hcLp.topMargin = pad;

        int photoW = Math.round(screenW * 0.340f);
        cardPhotoView = new SportDrawable.RoundedPhotoView(this, 16f, 0x22FFFFFF, 1f);
        heroCard.addView(cardPhotoView, new LinearLayout.LayoutParams(
                photoW, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout rightInfo = new LinearLayout(this);
        rightInfo.setOrientation(LinearLayout.VERTICAL);
        rightInfo.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams riLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        riLp.leftMargin = chPad;

        LinearLayout infoTap = new LinearLayout(this);
        infoTap.setOrientation(LinearLayout.VERTICAL);
        infoTap.setGravity(Gravity.CENTER_VERTICAL);
        infoTap.setClickable(true);
        infoTap.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openActiveSourceOverlay();
            }
        });

        sourceBadgeText = new TextView(this);
        sourceBadgeText.setText("คลังเพลง");
        sourceBadgeText.setTextColor(0xFFFFFFFF);
        FontCache.applyBold(sourceBadgeText);
        sourceBadgeText.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(22f, screenH * 0.056f));
        sourceBadgeText.setSingleLine(true);
        infoTap.addView(sourceBadgeText);

        mediaTitleText = new TextView(this);
        mediaTitleText.setText(nowPlayingTitle);
        mediaTitleText.setTextColor(0xFFCBD5E1);
        FontCache.applyMedium(mediaTitleText);
        mediaTitleText.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(15f, screenH * 0.036f));
        mediaTitleText.setMaxLines(2);
        mediaTitleText.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams mtLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mtLp.topMargin = 4;
        infoTap.addView(mediaTitleText, mtLp);
        rightInfo.addView(infoTap, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // 3 giant rounded media buttons
        int ctrlH = Math.max(54, Math.round(screenH * 0.132f));
        LinearLayout ctrlRow = new LinearLayout(this);
        ctrlRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams ctrlLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ctrlH);
        ctrlLp.topMargin = pad;

        int cIconSz = Math.round(ctrlH * 0.48f);
        View prevBtn = makeCarPlayMediaBtn(TileIconView.ICON_PREV, 0xFFFFFFFF, false, accent, cIconSz,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        handleMediaButton(-1);
                    }
                });
        ctrlRow.addView(prevBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));

        mediaPlayBtn = (FrameLayout) makeCarPlayMediaBtn(TileIconView.ICON_PLAY_PAUSE, contrast, true, accent,
                cIconSz + 2, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        handleMediaButton(0);
                    }
                });
        LinearLayout.LayoutParams ppLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.3f);
        ppLp.leftMargin = pad;
        ctrlRow.addView(mediaPlayBtn, ppLp);

        View nextBtn = makeCarPlayMediaBtn(TileIconView.ICON_NEXT, 0xFFFFFFFF, false, accent, cIconSz,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        handleMediaButton(1);
                    }
                });
        LinearLayout.LayoutParams nxLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        nxLp.leftMargin = pad;
        ctrlRow.addView(nextBtn, nxLp);

        rightInfo.addView(ctrlRow, ctrlLp);
        heroCard.addView(rightInfo, riLp);
        leftCol.addView(heroCard, hcLp);

        // 3. Bottom 4 Rounded Source Dock Tiles
        int dockH = Math.max(76, Math.round(screenH * 0.182f));
        LinearLayout dockRow = new LinearLayout(this);
        dockRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams dkLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dockH);
        dkLp.topMargin = pad;

        dockRow.addView(buildCarPlayDockTile(TileIconView.ICON_YOUTUBE, "YouTube", ACCENT_YOUTUBE, false, dockH,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        openYoutube();
                    }
                }, null, 0), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));

        tileRadio = buildCarPlayDockTile(TileIconView.ICON_RADIO, "วิทยุ FM", 0xFFFFFFFF, "radio".equals(activeSource), dockH,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        onRadioTileClick();
                    }
                }, new View.OnLongClickListener() {
                    @Override
                    public boolean onLongClick(View v) {
                        openFmOverlay();
                        return true;
                    }
                }, 1);
        LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        rLp.leftMargin = pad;
        dockRow.addView(tileRadio, rLp);

        tileBt = buildCarPlayDockTile(TileIconView.ICON_BLUETOOTH, "เพลง BT", ACCENT_BT, "bt".equals(activeSource), dockH,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        onBtTileClick();
                    }
                }, new View.OnLongClickListener() {
                    @Override
                    public boolean onLongClick(View v) {
                        openBtOverlay();
                        return true;
                    }
                }, 2);
        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        bLp.leftMargin = pad;
        dockRow.addView(tileBt, bLp);

        tileUsb = buildCarPlayDockTile(TileIconView.ICON_MUSIC, "คลังเพลง", 0xFFFFFFFF, "usb".equals(activeSource), dockH,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        openUsbMusic();
                    }
                }, null, 3);
        LinearLayout.LayoutParams uLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        uLp.leftMargin = pad;
        dockRow.addView(tileUsb, uLp);

        leftCol.addView(dockRow, dkLp);

        // 4. Right 5-Button Clean Console Rail
        View divider = new View(this);
        divider.setBackgroundColor(0x20FFFFFF);
        mainRow.addView(divider, new LinearLayout.LayoutParams(1, ViewGroup.LayoutParams.MATCH_PARENT));
        mainRow.addView(buildRightRail(), new LinearLayout.LayoutParams(
                railW, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private View makeCarPlayDivider(int barTopH) {
        View d = new View(this);
        d.setBackgroundColor(0x38FFFFFF);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(1, Math.round(barTopH * 0.44f));
        lp.leftMargin = Math.round(screenW * 0.016f);
        lp.rightMargin = Math.round(screenW * 0.016f);
        d.setLayoutParams(lp);
        return d;
    }

    private View makeCarPlayMediaBtn(int iconType, int iconColor, boolean primary,
                                     int accent, int iconSz, View.OnClickListener onClick) {
        FrameLayout f = new FrameLayout(this);
        f.setClickable(true);
        f.setFocusable(true);
        if (primary) {
            f.setBackgroundDrawable(UiStyle.makeActionBtn(accent, UiStyle.withAlpha(accent, 0xCC), 0x40FFFFFF, 16));
        } else {
            f.setBackgroundDrawable(UiStyle.makeActionBtn(0xFF1E2636, 0xFF2B374D, 0x22FFFFFF, 16));
        }
        f.setOnClickListener(onClick);
        f.addView(new TileIconView(this, iconType, iconColor),
                new FrameLayout.LayoutParams(iconSz, iconSz, Gravity.CENTER));
        return f;
    }

    private LinearLayout buildCarPlayDockTile(int iconType, String label, int iconColor,
                                              boolean active, int dockH,
                                              View.OnClickListener onClick,
                                              View.OnLongClickListener onLongClick, int slot) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER);
        card.setClickable(true);
        card.setFocusable(true);
        card.setOnClickListener(onClick);
        card.setOnLongClickListener(onLongClick != null ? onLongClick : new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                openSettings();
                return true;
            }
        });

        int iconSz = Math.round(dockH * 0.42f);
        TileIconView ic = new TileIconView(this, iconType, active ? currentAccentColor : iconColor);
        card.addView(ic, new LinearLayout.LayoutParams(iconSz, iconSz));

        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(0xFFFFFFFF);
        FontCache.applyBold(tv);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(14f, dockH * 0.20f));
        tv.setSingleLine(true);
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tLp.topMargin = 4;
        card.addView(tv, tLp);

        if (slot == 1) { tileRadioIcon = ic; tileRadioLabel = tv; }
        else if (slot == 2) { tileBtIcon = ic; tileBtLabel = tv; }
        else if (slot == 3) { tileUsbIcon = ic; tileUsbLabel = tv; }

        card.setBackgroundDrawable(UiStyle.makeDockTileBg(false, active, currentAccentColor, 16));
        return card;
    }

    private LinearLayout buildTopBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        int hPad = Math.round(screenW * 0.020f);
        bar.setPadding(hPad, 0, Math.round(hPad * 0.72f), 0);

        clockText = new TextView(this);
        clockText.setTextColor(UiStyle.COLOR_TEXT_MAIN);
        FontCache.applyBold(clockText);
        clockText.setTextSize(TypedValue.COMPLEX_UNIT_PX, topH * 0.50f);
        clockText.setSingleLine(true);
        bar.addView(clockText, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        dateText = new TextView(this);
        dateText.setTextColor(UiStyle.COLOR_TEXT_SUB);
        FontCache.applyMedium(dateText);
        dateText.setTextSize(TypedValue.COMPLEX_UNIT_PX, topH * 0.25f);
        dateText.setSingleLine(true);
        LinearLayout.LayoutParams dateLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        dateLp.leftMargin = Math.round(screenW * 0.015f);
        bar.addView(dateText, dateLp);

        int pillGap = Math.max(5, Math.round(screenW * 0.008f));

        speedPillText = makeStatusPill(0xFF34D399, ACCENT_MAP);
        speedPillText.setVisibility(View.GONE);
        LinearLayout.LayoutParams spLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        spLp.rightMargin = pillGap;
        bar.addView(speedPillText, spLp);

        weatherPillText = makeStatusPill(0xFF7DD3FC, ACCENT_SKY);
        weatherPillText.setVisibility(View.GONE);
        LinearLayout.LayoutParams wLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wLp.rightMargin = pillGap;
        bar.addView(weatherPillText, wLp);

        sourceBadgeText = makeStatusPill(0xFF7DD3FC, ACCENT_SKY);
        sourceBadgeText.setVisibility(View.GONE);
        sourceBadgeText.setClickable(true);
        sourceBadgeText.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openActiveSourceOverlay();
            }
        });
        LinearLayout.LayoutParams srcLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        srcLp.rightMargin = pillGap;
        bar.addView(sourceBadgeText, srcLp);

        volumeText = makeStatusPill(0xFFE2E8F0, 0xFF64748B);
        volumeText.setClickable(true);
        volumeText.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleMute();
            }
        });
        volumeText.setVisibility(View.GONE);
        bar.addView(volumeText, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        return bar;
    }

    private TextView makeStatusPill(int textColor, int tintColor) {
        TextView tv = new TextView(this);
        tv.setTextColor(textColor);
        FontCache.applyBold(tv);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(12f, topH * 0.215f));
        tv.setSingleLine(true);
        int hPad = Math.max(8, Math.round(topH * 0.16f));
        int vPad = Math.max(3, Math.round(topH * 0.055f));
        tv.setPadding(hPad, vPad, hPad, vPad);
        tv.setBackgroundDrawable(UiStyle.makeStatusPillBg(tintColor, Math.round(topH * 0.28f)));
        return tv;
    }

    private void buildVolumeOsd() {
        volumeOsdOverlay = new LinearLayout(this);
        volumeOsdOverlay.setOrientation(LinearLayout.VERTICAL);
        volumeOsdOverlay.setGravity(Gravity.CENTER_HORIZONTAL);
        volumeOsdOverlay.setVisibility(View.GONE);
        int padH = Math.round(screenW * 0.028f);
        int padV = Math.round(screenH * 0.022f);
        volumeOsdOverlay.setPadding(padH, padV, padH, padV);
        volumeOsdOverlay.setBackgroundDrawable(UiStyle.makeGradientCard(
                0xEE101828, 0xF20A0F1A, UiStyle.withAlpha(ACCENT_SKY, 0xA0),
                Math.round(screenH * 0.036f), 2));

        volumeOsdTitle = new TextView(this);
        volumeOsdTitle.setText("เสียง 0");
        volumeOsdTitle.setTextColor(UiStyle.COLOR_TEXT_MAIN);
        FontCache.applyBold(volumeOsdTitle);
        volumeOsdTitle.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(22f, screenH * 0.058f));
        volumeOsdTitle.setGravity(Gravity.CENTER);
        volumeOsdOverlay.addView(volumeOsdTitle, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout track = new LinearLayout(this);
        track.setOrientation(LinearLayout.HORIZONTAL);
        int trackH = Math.max(12, Math.round(screenH * 0.030f));
        track.setBackgroundDrawable(UiStyle.makeFlatCard(0xFF1E293B, 0x30FFFFFF, trackH / 2, 1));
        LinearLayout.LayoutParams trackLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, trackH);
        trackLp.topMargin = Math.max(6, Math.round(screenH * 0.016f));

        volumeOsdFill = new View(this);
        volumeOsdFill.setBackgroundDrawable(UiStyle.makeFlatCard(ACCENT_SKY, ACCENT_SKY, trackH / 2, 0));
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
            if (currentGridMode == Prefs.GRID_MODE_SPORT) {
                if (muted) {
                    volumeText.setText("ปิดเสียง");
                    volumeText.setTextColor(0xFFFCA5A5);
                } else if (vol >= 0) {
                    volumeText.setText("เสียง " + safeVol);
                    volumeText.setTextColor(0xFFFFFFFF);
                } else {
                    volumeText.setText("เสียง --");
                    volumeText.setTextColor(0xFF94A3B8);
                }
                if (muteIconView != null) {
                    muteIconView.setIconType(muted ? TileIconView.ICON_MUTE : TileIconView.ICON_VOL_UP);
                    muteIconView.setIconColor(muted ? 0xFFFCA5A5 : currentAccentColor);
                }
            } else if (currentGridMode == Prefs.GRID_MODE_CARPLAY) {
                if (muted) {
                    volumeText.setText("ปิดเสียง");
                    volumeText.setTextColor(0xFFFCA5A5);
                } else if (vol >= 0) {
                    volumeText.setText("เสียง " + safeVol);
                    volumeText.setTextColor(0xFFE2E8F0);
                } else {
                    volumeText.setText("เสียง --");
                    volumeText.setTextColor(0xFF94A3B8);
                }
            } else {
                if (muted) {
                    volumeText.setText("ปิดเสียง");
                    volumeText.setTextColor(0xFFFCA5A5);
                    volumeText.setBackgroundDrawable(UiStyle.makeStatusPillBg(0xFFEF4444, Math.round(topH * 0.28f)));
                    volumeText.setVisibility(View.VISIBLE);
                } else if (vol >= 0) {
                    volumeText.setText("เสียง " + safeVol);
                    volumeText.setTextColor(0xFFE2E8F0);
                    volumeText.setBackgroundDrawable(UiStyle.makeStatusPillBg(0xFF64748B, Math.round(topH * 0.28f)));
                    volumeText.setVisibility(View.VISIBLE);
                } else {
                    volumeText.setVisibility(View.GONE);
                }
            }
        }

        if (showOsd && volumeOsdOverlay != null && volumeOsdTitle != null) {
            if (muted) {
                volumeOsdTitle.setText("ปิดเสียง");
                volumeOsdTitle.setTextColor(0xFFF87171);
            } else {
                volumeOsdTitle.setText("เสียง " + safeVol + " / " + safeMax);
                volumeOsdTitle.setTextColor(UiStyle.COLOR_TEXT_MAIN);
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

    private void updateSpeedPill() {
        if (speedPillText == null) return;
        if (!Prefs.isShowGpsSpeed(this) || currentSpeedKmh < 0) {
            speedPillText.setVisibility(View.GONE);
            return;
        }
        speedPillText.setText(currentSpeedKmh + " km/h");
        boolean fast = currentSpeedKmh >= 110;
        if (currentGridMode == Prefs.GRID_MODE_SPORT || currentGridMode == Prefs.GRID_MODE_CARPLAY) {
            speedPillText.setTextColor(fast ? 0xFFFCA5A5 : currentAccentColor);
        } else {
            int tint = fast ? 0xFFEF4444 : ACCENT_MAP;
            speedPillText.setTextColor(fast ? 0xFFFCA5A5 : 0xFF6EE7B7);
            speedPillText.setBackgroundDrawable(UiStyle.makeStatusPillBg(tint, Math.round(topH * 0.28f)));
        }
        speedPillText.setVisibility(View.VISIBLE);
    }

    private void updateWeatherPill() {
        if (weatherPillText == null) return;
        if (!Prefs.isShowWeather(this)) {
            weatherPillText.setVisibility(View.GONE);
            return;
        }
        int temp = Prefs.getWeatherTempC(this);
        if (temp == Integer.MIN_VALUE) {
            if (currentGridMode == Prefs.GRID_MODE_SPORT) {
                weatherPillText.setText("--°C");
                weatherPillText.setVisibility(View.VISIBLE);
            } else {
                weatherPillText.setVisibility(View.GONE);
            }
            return;
        }
        weatherPillText.setText(temp + "°C");
        weatherPillText.setVisibility(View.VISIBLE);
    }

    private void maybeFetchWeather() {
        double lat = (gpsMonitor != null && gpsMonitor.hasValidCoords()) ? gpsMonitor.getLastLat() : Double.NaN;
        double lon = (gpsMonitor != null && gpsMonitor.hasValidCoords()) ? gpsMonitor.getLastLon() : Double.NaN;
        WeatherFetcher.fetchIfNeeded(this, wifiConnected, lat, lon, new WeatherFetcher.Listener() {
            @Override
            public void onWeatherUpdated(int tempC, String desc) {
                updateWeatherPill();
            }
        });
    }

    private void updateTopBarStyle() {
        if (topBarView == null) return;
        boolean hasPhoto = (currentBgMode != Prefs.BG_MODE_BLACK);
        topBarView.setBackgroundDrawable(UiStyle.makeGlassBar(Math.round(topH * 0.34f), hasPhoto));
    }

    private void rebuildShortcutGrid() {
        gridContainer.removeAllViews();
        mediaTitleText = null;
        mediaSourceIcon = null;
        tileRadio = null;
        tileBt = null;
        tileUsb = null;

        boolean hasPhoto = (currentBgMode != Prefs.BG_MODE_BLACK);
        int dockGap = Math.max(6, Math.round(gap * 0.78f));

        if (currentGridMode == Prefs.GRID_MODE_HERO_4) {
            heroMediaBarMode = true;
            // Keep open middle window clear so grandchildren's faces stay 100% uncovered!
            int dockH = Math.max(70, Math.round(screenH * 0.172f));
            int barH = Math.max(92, Math.round(screenH * 0.215f));

            View openWindow = new View(this);
            openWindow.setBackgroundColor(Color.TRANSPARENT);
            gridContainer.addView(openWindow, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1.0f));

            LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, barH);
            barLp.bottomMargin = dockGap;
            gridContainer.addView(buildHeroMediaControlBar(barH, hasPhoto), barLp);

            LinearLayout dock = new LinearLayout(this);
            dock.setOrientation(LinearLayout.HORIZONTAL);
            gridContainer.addView(dock, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dockH));

            addHeroTile(dock, buildDockTile(TileIconView.ICON_YOUTUBE, ACCENT_YOUTUBE,
                    "YouTube", dockH, hasPhoto, false, new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            openYoutube();
                        }
                    }, null), false, true, dockGap);

            tileRadio = buildDockTile(TileIconView.ICON_RADIO, ACCENT_RADIO,
                    "วิทยุ FM", dockH, hasPhoto, "radio".equals(activeSource), new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            onRadioTileClick();
                        }
                    }, new View.OnLongClickListener() {
                        @Override
                        public boolean onLongClick(View v) {
                            openFmOverlay();
                            return true;
                        }
                    });
            addHeroTile(dock, tileRadio, true, true, dockGap);

            tileBt = buildDockTile(TileIconView.ICON_BLUETOOTH, ACCENT_BT,
                    "เพลง BT", dockH, hasPhoto, "bt".equals(activeSource), new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            onBtTileClick();
                        }
                    }, new View.OnLongClickListener() {
                        @Override
                        public boolean onLongClick(View v) {
                            openBtOverlay();
                            return true;
                        }
                    });
            addHeroTile(dock, tileBt, true, true, dockGap);

            tileUsb = buildDockTile(TileIconView.ICON_MUSIC, ACCENT_USB,
                    "คลังเพลง", dockH, hasPhoto, "usb".equals(activeSource), new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            openUsbMusic();
                        }
                    }, null);
            addHeroTile(dock, tileUsb, true, false, dockGap);
            updateMediaBarDisplay();
            return;
        }
        heroMediaBarMode = false;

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
            addTileToRow(row1, buildTile(TileIconView.ICON_YOUTUBE, ACCENT_YOUTUBE,
                    "YouTube", "NewPipe / เว็บ", true, hasPhoto, false, new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            openYoutube();
                        }
                    }, null), false, true);

            tileRadio = buildTile(TileIconView.ICON_RADIO, ACCENT_RADIO,
                    "วิทยุ FM", "ค้าง=จูนคลื่น", true, hasPhoto, "radio".equals(activeSource), new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            onRadioTileClick();
                        }
                    }, new View.OnLongClickListener() {
                        @Override
                        public boolean onLongClick(View v) {
                            openFmOverlay();
                            return true;
                        }
                    });
            addTileToRow(row1, tileRadio, true, true);

            addTileToRow(row1, buildTile(TileIconView.ICON_MAP, ACCENT_MAP,
                    "แผนที่", "นำทาง", true, hasPhoto, false, new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            AppLoader.launchMap(MainActivity.this);
                        }
                    }, null), true, false);

            tileBt = buildTile(TileIconView.ICON_BLUETOOTH, ACCENT_BT,
                    "เพลง BT", "ค้าง=จัดการ BT", true, hasPhoto, "bt".equals(activeSource), new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            onBtTileClick();
                        }
                    }, new View.OnLongClickListener() {
                        @Override
                        public boolean onLongClick(View v) {
                            openBtOverlay();
                            return true;
                        }
                    });
            addTileToRow(row2, tileBt, false, true);

            tileUsb = buildTile(TileIconView.ICON_MUSIC, ACCENT_USB,
                    "คลังเพลง", "ในเครื่อง / USB", true, hasPhoto, "usb".equals(activeSource), new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            openUsbMusic();
                        }
                    }, null);
            addTileToRow(row2, tileUsb, true, true);

            addTileToRow(row2, buildTile(TileIconView.ICON_AUX, ACCENT_AUX,
                    "AUX", "ช่องต่อสาย", true, hasPhoto, false, new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            pendingUsbAutoResume = false;
                            if (usbPlayer != null) usbPlayer.pause();
                            if (!AppLoader.launchBoundOrCandidate(MainActivity.this,
                                    Prefs.KEY_PKG_AUX, Prefs.AUX_ONLY_CANDIDATES,
                                    "ยังไม่ได้ผูกแอป AUX กดค้างปุ่มพักจอ")) {
                                showAppDrawer();
                            }
                        }
                    }, null), true, false);
        } else {
            addTileToRow(row1, buildTile(TileIconView.ICON_YOUTUBE, ACCENT_YOUTUBE,
                    "YouTube", "NewPipe / เว็บ", false, hasPhoto, false, new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            openYoutube();
                        }
                    }, null), false, true);

            tileRadio = buildTile(TileIconView.ICON_RADIO, ACCENT_RADIO,
                    "วิทยุ FM", "กดซ้ำ=จูนคลื่น", false, hasPhoto, "radio".equals(activeSource), new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            onRadioTileClick();
                        }
                    }, new View.OnLongClickListener() {
                        @Override
                        public boolean onLongClick(View v) {
                            openFmOverlay();
                            return true;
                        }
                    });
            addTileToRow(row1, tileRadio, true, false);

            tileBt = buildTile(TileIconView.ICON_BLUETOOTH, ACCENT_BT,
                    "เพลง BT", "กดซ้ำ=ต่อเครื่อง", false, hasPhoto, "bt".equals(activeSource), new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            onBtTileClick();
                        }
                    }, new View.OnLongClickListener() {
                        @Override
                        public boolean onLongClick(View v) {
                            openBtOverlay();
                            return true;
                        }
                    });
            addTileToRow(row2, tileBt, false, true);

            tileUsb = buildTile(TileIconView.ICON_MUSIC, ACCENT_USB,
                    "คลังเพลง", "ในเครื่อง / USB", false, hasPhoto, "usb".equals(activeSource), new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            openUsbMusic();
                        }
                    }, null);
            addTileToRow(row2, tileUsb, true, false);

            int barH = Math.max(46, Math.round(screenH * 0.115f));
            LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, barH);
            barLp.topMargin = dockGap;
            gridContainer.addView(buildMediaControlBar(barH, hasPhoto), barLp);
            updateMediaBarDisplay();
        }
    }

    private void updateDockActiveStates() {
        if (currentGridMode == Prefs.GRID_MODE_SPORT) {
            int accent = currentAccentColor;
            int contrast = Prefs.getAccentContrastText(accent);
            applySportDockState(tileRadio, tileRadioIcon, tileRadioLabel, "radio".equals(activeSource), accent, contrast);
            applySportDockState(tileBt, tileBtIcon, tileBtLabel, "bt".equals(activeSource), accent, contrast);
            applySportDockState(tileUsb, tileUsbIcon, tileUsbLabel, "usb".equals(activeSource), accent, contrast);
            return;
        }
        if (currentGridMode == Prefs.GRID_MODE_CARPLAY) {
            int accent = currentAccentColor;
            applyCarPlayDockState(tileRadio, tileRadioIcon, "radio".equals(activeSource), 0xFFFFFFFF, accent);
            applyCarPlayDockState(tileBt, tileBtIcon, "bt".equals(activeSource), ACCENT_BT, accent);
            applyCarPlayDockState(tileUsb, tileUsbIcon, "usb".equals(activeSource), 0xFFFFFFFF, accent);
            return;
        }
        boolean hasPhoto = (currentBgMode != Prefs.BG_MODE_BLACK);
        int radius = (currentGridMode == Prefs.GRID_MODE_HERO_4)
                ? Math.round(screenH * 0.036f)
                : Math.round(screenH * 0.038f);
        if (tileRadio != null) {
            tileRadio.setBackgroundDrawable(UiStyle.makeDockTileBg(hasPhoto, "radio".equals(activeSource), ACCENT_RADIO, radius));
        }
        if (tileBt != null) {
            tileBt.setBackgroundDrawable(UiStyle.makeDockTileBg(hasPhoto, "bt".equals(activeSource), ACCENT_BT, radius));
        }
        if (tileUsb != null) {
            tileUsb.setBackgroundDrawable(UiStyle.makeDockTileBg(hasPhoto, "usb".equals(activeSource), ACCENT_USB, radius));
        }
    }

    private void applySportDockState(LinearLayout tile, TileIconView icon, TextView label,
                                     boolean active, int accent, int contrast) {
        if (tile == null) return;
        if (active) {
            tile.setBackgroundDrawable(SportDrawable.makeBevelButton(
                    accent, UiStyle.withAlpha(accent, 0xE6),
                    UiStyle.withAlpha(accent, 0xC8), accent,
                    accent, 0xFFFFFFFF, 14f, 6f, 14f, 6f, 1.5f, false, 0));
            if (icon != null) icon.setIconColor(contrast);
            if (label != null) label.setTextColor(contrast);
        } else {
            tile.setBackgroundDrawable(SportDrawable.makeBevelButton(
                    0xFF171E28, 0xFF0F141C, 0xFF253042, 0xFF18202B,
                    0xFF334155, accent, 14f, 6f, 14f, 6f, 1.5f, false, 0));
            if (icon != null) icon.setIconColor(0xFFFFFFFF);
            if (label != null) label.setTextColor(0xFFE2E8F0);
        }
    }

    private void applyCarPlayDockState(LinearLayout tile, TileIconView icon,
                                       boolean active, int baseIconColor, int accent) {
        if (tile == null) return;
        tile.setBackgroundDrawable(UiStyle.makeDockTileBg(false, active, accent, 16));
        if (icon != null) {
            icon.setIconColor(active ? accent : baseIconColor);
        }
    }

    private View buildHeroMediaControlBar(int barH, boolean hasPhoto) {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.VERTICAL);
        bar.setBackgroundDrawable(UiStyle.makeMediaBarBg(Math.round(barH * 0.20f), hasPhoto));
        int hPad = Math.max(10, Math.round(screenW * 0.015f));
        int vPad = Math.max(6, Math.round(barH * 0.075f));
        bar.setPadding(hPad, vPad, hPad, vPad);

        // Row 1: source icon + full-width song/frequency title
        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        titleRow.setClickable(true);
        titleRow.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openActiveSourceOverlay();
            }
        });

        int iconSz = Math.max(18, Math.round(barH * 0.21f));
        mediaSourceIcon = new TileIconView(this, TileIconView.ICON_MUSIC, ACCENT_SKY);
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(iconSz, iconSz);
        iconLp.rightMargin = Math.max(7, Math.round(screenW * 0.010f));
        titleRow.addView(mediaSourceIcon, iconLp);

        mediaTitleText = new TextView(this);
        mediaTitleText.setText(nowPlayingTitle);
        mediaTitleText.setTextColor(UiStyle.COLOR_TEXT_MAIN);
        FontCache.applyMedium(mediaTitleText);
        mediaTitleText.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(15f, barH * 0.165f));
        mediaTitleText.setSingleLine(true);
        mediaTitleText.setEllipsize(TextUtils.TruncateAt.END);
        titleRow.addView(mediaTitleText, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        bar.addView(titleRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.round(barH * 0.30f)));

        // Row 2: 4 GIANT wide tactile buttons filling the whole width
        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams btnRowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        btnRowLp.topMargin = Math.max(5, Math.round(barH * 0.06f));

        int btnGap = Math.max(6, Math.round(screenW * 0.010f));
        int btnRadius = Math.round(screenH * 0.032f);
        int ctrlIconSz = Math.max(24, Math.round(barH * 0.27f));

        View prevBtn = makeHeroMediaBtn(TileIconView.ICON_PREV, UiStyle.COLOR_TEXT_MAIN, false, ctrlIconSz, btnRadius,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        handleMediaButton(-1);
                    }
                });
        btnRow.addView(prevBtn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.0f));

        mediaPlayBtn = (FrameLayout) makeHeroMediaBtn(TileIconView.ICON_PLAY_PAUSE, Color.WHITE, true,
                ctrlIconSz + 2, btnRadius, new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        handleMediaButton(0);
                    }
                });
        LinearLayout.LayoutParams playLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.35f);
        playLp.leftMargin = btnGap;
        btnRow.addView(mediaPlayBtn, playLp);

        View nextBtn = makeHeroMediaBtn(TileIconView.ICON_NEXT, UiStyle.COLOR_TEXT_MAIN, false, ctrlIconSz, btnRadius,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        handleMediaButton(1);
                    }
                });
        LinearLayout.LayoutParams nextLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.0f);
        nextLp.leftMargin = btnGap;
        btnRow.addView(nextBtn, nextLp);

        muteBtnFrame = new FrameLayout(this);
        muteBtnFrame.setClickable(true);
        muteBtnFrame.setFocusable(true);
        muteBtnFrame.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                toggleMute();
            }
        });
        muteIconView = new TileIconView(this, TileIconView.ICON_MUTE, UiStyle.COLOR_TEXT_MAIN);
        int muteSz = Math.max(22, Math.round(barH * 0.25f));
        muteBtnFrame.addView(muteIconView, new FrameLayout.LayoutParams(muteSz, muteSz, Gravity.CENTER));
        LinearLayout.LayoutParams muteLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 0.85f);
        muteLp.leftMargin = btnGap;
        btnRow.addView(muteBtnFrame, muteLp);
        updateMuteButtonUi(currentMuted);

        bar.addView(btnRow, btnRowLp);
        return bar;
    }

    private View makeHeroMediaBtn(int iconType, int iconColor, boolean primary,
                                  int iconSz, int radius, View.OnClickListener onClick) {
        FrameLayout frame = new FrameLayout(this);
        frame.setClickable(true);
        frame.setFocusable(true);
        frame.setBackgroundDrawable(UiStyle.makeMediaCircleBtn(primary, false, radius));
        frame.setOnClickListener(onClick);
        TileIconView icon = new TileIconView(this, iconType, iconColor);
        frame.addView(icon, new FrameLayout.LayoutParams(iconSz, iconSz, Gravity.CENTER));
        return frame;
    }

    private View buildMediaControlBar(int barH, boolean hasPhoto) {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundDrawable(UiStyle.makeMediaBarBg(barH / 2, hasPhoto));
        int hPad = Math.max(12, Math.round(screenW * 0.016f));
        bar.setPadding(hPad, 0, Math.max(6, Math.round(barH * 0.12f)), 0);

        mediaSourceIcon = new TileIconView(this, TileIconView.ICON_MUSIC, ACCENT_SKY);
        int iconSz = Math.round(barH * 0.44f);
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(iconSz, iconSz);
        iconLp.rightMargin = Math.max(8, Math.round(screenW * 0.011f));
        bar.addView(mediaSourceIcon, iconLp);

        mediaTitleText = new TextView(this);
        mediaTitleText.setText(nowPlayingTitle);
        mediaTitleText.setTextColor(UiStyle.COLOR_TEXT_MAIN);
        FontCache.applyMedium(mediaTitleText);
        mediaTitleText.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(14f, barH * 0.29f));
        mediaTitleText.setSingleLine(true);
        mediaTitleText.setEllipsize(TextUtils.TruncateAt.END);
        mediaTitleText.setClickable(true);
        mediaTitleText.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openActiveSourceOverlay();
            }
        });
        bar.addView(mediaTitleText, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        int btnW = Math.max(44, Math.round(barH * 0.88f));
        int btnH = Math.round(barH * 0.76f);
        int btnGap = Math.max(5, Math.round(barH * 0.10f));
        int btnRadius = btnH / 2;

        View prevBtn = makeMediaBtn(TileIconView.ICON_PREV, UiStyle.COLOR_TEXT_MAIN, false, btnH, btnRadius,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        handleMediaButton(-1);
                    }
                });
        LinearLayout.LayoutParams prevLp = new LinearLayout.LayoutParams(btnW, btnH);
        prevLp.leftMargin = btnGap;
        bar.addView(prevBtn, prevLp);

        mediaPlayBtn = (FrameLayout) makeMediaBtn(TileIconView.ICON_PLAY_PAUSE, Color.WHITE, true, btnH, btnRadius,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        handleMediaButton(0);
                    }
                });
        LinearLayout.LayoutParams playLp = new LinearLayout.LayoutParams(btnW + 4, btnH);
        playLp.leftMargin = btnGap;
        bar.addView(mediaPlayBtn, playLp);

        View nextBtn = makeMediaBtn(TileIconView.ICON_NEXT, UiStyle.COLOR_TEXT_MAIN, false, btnH, btnRadius,
                new View.OnClickListener() {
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
        int muteIconSz = Math.round(btnH * 0.50f);
        muteIconView = new TileIconView(this, TileIconView.ICON_MUTE, UiStyle.COLOR_TEXT_MAIN);
        muteBtnFrame.addView(muteIconView, new FrameLayout.LayoutParams(muteIconSz, muteIconSz, Gravity.CENTER));
        LinearLayout.LayoutParams muteLp = new LinearLayout.LayoutParams(btnW, btnH);
        muteLp.leftMargin = btnGap;
        bar.addView(muteBtnFrame, muteLp);
        updateMuteButtonUi(currentMuted);

        return bar;
    }

    private void updateMediaBarDisplay() {
        if (mediaTitleText != null) {
            String text = nowPlayingTitle;
            if ("radio".equals(activeSource) && fytBridge != null) {
                String freq = fytBridge.getRadioFreqDisplay();
                String rds = fytBridge.getRadioRdsText();
                if (!freq.isEmpty()) {
                    text = rds.isEmpty() ? freq : (freq + " • " + rds);
                } else {
                    text = "วิทยุ FM (แตะเพื่อจูนคลื่น)";
                }
            }
            mediaTitleText.setText(text);
        }

        if (sportVisualizer != null) {
            boolean playing = ("usb".equals(activeSource) && usbPlayer != null && usbPlayer.isPlaying())
                    || ("radio".equals(activeSource))
                    || ("bt".equals(activeSource) && fytBridge != null && fytBridge.isBtConnected());
            sportVisualizer.setActive(playing);
        }

        if (mediaSourceIcon != null) {
            int color = ACCENT_SKY;
            int iconType = TileIconView.ICON_MUSIC;
            if ("radio".equals(activeSource)) {
                color = ACCENT_RADIO;
                iconType = TileIconView.ICON_RADIO;
            } else if ("bt".equals(activeSource)) {
                color = ACCENT_BT;
                iconType = TileIconView.ICON_BLUETOOTH;
            } else if ("usb".equals(activeSource)) {
                color = ACCENT_USB;
                iconType = TileIconView.ICON_MUSIC;
            }
            mediaSourceIcon.setIconType(iconType);
            mediaSourceIcon.setIconColor(color);
        }
    }

    private void updateMuteButtonUi(boolean muted) {
        if (currentGridMode == Prefs.GRID_MODE_SPORT || currentGridMode == Prefs.GRID_MODE_CARPLAY) {
            return;
        }
        if (muteBtnFrame == null || muteIconView == null) return;
        int radius = heroMediaBarMode
                ? Math.round(screenH * 0.032f)
                : Math.round(Math.max(46, Math.round(screenH * 0.115f)) * 0.76f) / 2;
        muteBtnFrame.setBackgroundDrawable(UiStyle.makeMediaCircleBtn(false, muted, radius));
        muteIconView.setIconColor(muted ? 0xFFFEE2E2 : UiStyle.COLOR_TEXT_MAIN);
    }

    private View makeMediaBtn(int iconType, int iconColor, boolean primary,
                              int h, int radius, View.OnClickListener onClick) {
        FrameLayout frame = new FrameLayout(this);
        frame.setClickable(true);
        frame.setFocusable(true);
        frame.setBackgroundDrawable(UiStyle.makeMediaCircleBtn(primary, false, radius));
        frame.setOnClickListener(onClick);

        int iconSz = Math.round(h * 0.50f);
        TileIconView icon = new TileIconView(this, iconType, iconColor);
        frame.addView(icon, new FrameLayout.LayoutParams(iconSz, iconSz, Gravity.CENTER));
        return frame;
    }

    private void addHeroTile(LinearLayout row, View tile, boolean leftMargin, boolean rightMargin, int g) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        if (leftMargin) lp.leftMargin = g / 2;
        if (rightMargin) lp.rightMargin = g / 2;
        row.addView(tile, lp);
    }

    private LinearLayout buildDockTile(int iconType, int accentColor, String title,
                                       int dockH, boolean hasPhoto, boolean active,
                                       View.OnClickListener onClick,
                                       View.OnLongClickListener onLongClick) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER);
        card.setClickable(true);
        card.setFocusable(true);
        int radius = Math.round(screenH * 0.034f);
        card.setBackgroundDrawable(UiStyle.makeDockTileBg(hasPhoto, active, accentColor, radius));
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

        int badgeSz = Math.round(dockH * 0.48f);
        int iconSize = Math.round(badgeSz * 0.62f);

        FrameLayout badge = new FrameLayout(this);
        badge.setBackgroundDrawable(UiStyle.makeIconBadge(accentColor, Math.round(badgeSz * 0.30f)));
        TileIconView icon = new TileIconView(this, iconType, accentColor);
        badge.addView(icon, new FrameLayout.LayoutParams(iconSize, iconSize, Gravity.CENTER));
        LinearLayout.LayoutParams badgeLp = new LinearLayout.LayoutParams(badgeSz, badgeSz);
        badgeLp.bottomMargin = Math.max(2, Math.round(dockH * 0.04f));
        card.addView(badge, badgeLp);

        TextView titleView = new TextView(this);
        titleView.setText(title);
        titleView.setTextColor(UiStyle.COLOR_TEXT_MAIN);
        FontCache.applyBold(titleView);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(14f, dockH * 0.195f));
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

    private LinearLayout buildTile(int iconType, int accentColor, String title, String subtitle,
                                   boolean compact, boolean hasPhoto, boolean active,
                                   View.OnClickListener onClick,
                                   View.OnLongClickListener onLongClick) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER);
        card.setClickable(true);
        card.setFocusable(true);
        int radius = Math.round(screenH * 0.038f);
        card.setBackgroundDrawable(UiStyle.makeDockTileBg(hasPhoto, active, accentColor, radius));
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
        int badgeSz = Math.round(tileH * (compact ? 0.42f : 0.44f));
        int iconSize = Math.round(badgeSz * 0.62f);

        FrameLayout badge = new FrameLayout(this);
        badge.setBackgroundDrawable(UiStyle.makeIconBadge(accentColor, Math.round(badgeSz * 0.30f)));
        TileIconView icon = new TileIconView(this, iconType, accentColor);
        badge.addView(icon, new FrameLayout.LayoutParams(iconSize, iconSize, Gravity.CENTER));
        LinearLayout.LayoutParams badgeLp = new LinearLayout.LayoutParams(badgeSz, badgeSz);
        badgeLp.bottomMargin = Math.round(tileH * 0.05f);
        card.addView(badge, badgeLp);

        TextView titleView = new TextView(this);
        titleView.setText(title);
        titleView.setTextColor(UiStyle.COLOR_TEXT_MAIN);
        FontCache.applyBold(titleView);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_PX, tileH * (compact ? 0.15f : 0.17f));
        titleView.setGravity(Gravity.CENTER);
        titleView.setSingleLine(true);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        int hPad = Math.max(6, Math.round(screenW * 0.01f));
        titleView.setPadding(hPad, 0, hPad, 0);
        card.addView(titleView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView subView = new TextView(this);
        subView.setText(subtitle);
        subView.setTextColor(UiStyle.COLOR_TEXT_SUB);
        FontCache.applyMedium(subView);
        subView.setTextSize(TypedValue.COMPLEX_UNIT_PX, tileH * (compact ? 0.088f : 0.098f));
        subView.setGravity(Gravity.CENTER);
        subView.setSingleLine(true);
        subView.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = Math.max(2, Math.round(tileH * 0.015f));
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
        updateDockActiveStates();

        boolean usbPlaying = (usbPlayer != null && usbPlayer.isPlaying());
        if (!usbPlaying && !"radio".equals(activeSource)) {
            boolean btConn = fytBridge.isBtConnected();
            String title = fytBridge.getBtTitle();
            String artist = fytBridge.getBtArtist();
            String phone = fytBridge.getBtPhoneName();
            if ("bt".equals(activeSource) && !btConn) {
                nowPlayingTitle = "เพลง Bluetooth (ยังไม่ได้เชื่อมต่อ)";
            } else if (!title.isEmpty() && (src == FytBridge.SRC_BT_MUSIC || "bt".equals(activeSource) || btConn)) {
                nowPlayingTitle = artist.isEmpty() ? title : (title + " - " + artist);
            } else if ("bt".equals(activeSource) && !phone.isEmpty()) {
                nowPlayingTitle = "เพลง BT • " + phone;
            }
        }
        updateMediaBarDisplay();
        refreshFmOverlayUi();
        refreshBtOverlayUi();
        updateSleepTelemetry();
    }

    private void openActiveSourceOverlay() {
        if ("radio".equals(activeSource)) {
            openFmOverlay();
        } else if ("bt".equals(activeSource)) {
            openBtOverlay();
        } else if ("usb".equals(activeSource)) {
            openUsbMusic();
        }
    }

    private void handleMediaButton(int dir) {
        if ("radio".equals(activeSource) && fytBridge != null && fytBridge.isRadioAvailable()) {
            if (dir < 0) fytBridge.radioSeekDown();
            else if (dir > 0) fytBridge.radioSeekUp();
            else toggleMute();
            return;
        }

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
        pendingUsbAutoResume = false;
        if (usbPlayer != null) usbPlayer.pause();
        AppLoader.launchYoutube(this);
    }

    private void onRadioTileClick() {
        pendingUsbAutoResume = false;
        if (usbPlayer != null) usbPlayer.pause();
        activeSource = "radio";
        updateSourceBadge();
        updateDockActiveStates();
        updateMediaBarDisplay();
        if (fytBridge != null && fytBridge.activateRadioSource()) {
            AppLoader.toast(this, "สลับเป็นวิทยุ FM แล้ว (กดค้างเพื่อจูนคลื่น)");
            return;
        }
        if (!AppLoader.launchBoundOrCandidate(this,
                Prefs.KEY_PKG_RADIO, Prefs.RADIO_CANDIDATES,
                "ยังไม่ได้ผูกแอปวิทยุ FM กดค้างปุ่มพักจอ")) {
            openFmOverlay();
        }
    }

    private void onBtTileClick() {
        pendingUsbAutoResume = false;
        if (usbPlayer != null) usbPlayer.pause();
        activeSource = "bt";
        boolean btConn = (fytBridge != null && fytBridge.isBtConnected());
        if (!btConn) {
            nowPlayingTitle = "เพลง Bluetooth (ยังไม่ได้เชื่อมต่อ)";
        } else if (fytBridge != null && !fytBridge.getBtTitle().isEmpty()) {
            String t = fytBridge.getBtTitle();
            String a = fytBridge.getBtArtist();
            nowPlayingTitle = a.isEmpty() ? t : (t + " - " + a);
        } else if (fytBridge != null && !fytBridge.getBtPhoneName().isEmpty()) {
            nowPlayingTitle = "เพลง BT • " + fytBridge.getBtPhoneName();
        } else {
            nowPlayingTitle = "เพลง Bluetooth (กด < ▶⏸ >)";
        }
        updateSourceBadge();
        updateDockActiveStates();
        updateMediaBarDisplay();

        if (fytBridge != null && fytBridge.activateBtMusicSource()) {
            AppLoader.toast(this, btConn ? "สลับเป็นเพลง Bluetooth แล้ว" : "สลับไปโหมดเพลง BT (ยังไม่มีมือถือต่อ)");
            return;
        }

        boolean launched = AppLoader.launchBluetoothMusic(this);
        if (launched && Prefs.isAutoReturnBt(this)) {
            handler.removeCallbacks(returnFromBtRunnable);
            handler.postDelayed(returnFromBtRunnable, 1200L);
        }
    }

    private void openUsbMusic() {
        pendingUsbAutoResume = false;
        if (!Prefs.isBuiltinUsbPlayer(this)) {
            activeSource = "usb";
            nowPlayingTitle = "เพลง USB (กด < ▶⏸ >)";
            updateSourceBadge();
            updateDockActiveStates();
            updateMediaBarDisplay();
            if (!AppLoader.launchBoundOrCandidate(this,
                    Prefs.KEY_PKG_USB_MUSIC, Prefs.MUSIC_CANDIDATES,
                    "ยังไม่ได้ผูกแอปเพลง USB กดค้างปุ่มพักจอ")) {
                showAppDrawer();
            }
            return;
        }

        if (!hasStoragePermission()) {
            String perm = (Build.VERSION.SDK_INT >= 33)
                    ? Manifest.permission.READ_MEDIA_AUDIO
                    : Manifest.permission.READ_EXTERNAL_STORAGE;
            requestPermissions(new String[]{perm}, REQ_STORAGE_PERM);
            return;
        }
        showUsbOverlay(usbTracksView.isEmpty());
    }

    private void updateSourceBadge() {
        if (sourceBadgeText == null) return;
        String label = "คลังเพลง";
        int legacyTint = ACCENT_USB;
        int legacyText = 0xFFFCD34D;
        if ("bt".equals(activeSource)) {
            String phone = (fytBridge != null) ? fytBridge.getBtPhoneName() : "";
            label = phone.isEmpty() ? "เพลง BT" : ("BT • " + phone);
            legacyTint = ACCENT_BT;
            legacyText = 0xFF93C5FD;
        } else if ("usb".equals(activeSource)) {
            UsbMusicPlayer.Track cur = (usbPlayer != null) ? usbPlayer.getCurrentTrack() : null;
            label = (cur == null) ? "คลังเพลง" : (cur.fromUsb ? "เพลง USB" : "ในเครื่อง");
            legacyTint = ACCENT_USB;
            legacyText = 0xFFFCD34D;
        } else if ("radio".equals(activeSource)) {
            label = (fytBridge != null) ? fytBridge.getRadioShortDisplay() : "วิทยุ FM";
            legacyTint = ACCENT_RADIO;
            legacyText = 0xFF67E8F9;
        } else {
            if (currentGridMode == Prefs.GRID_MODE_SPORT || currentGridMode == Prefs.GRID_MODE_CARPLAY) {
                sourceBadgeText.setText("พร้อมเล่น");
                sourceBadgeText.setVisibility(View.VISIBLE);
            } else {
                sourceBadgeText.setVisibility(View.GONE);
            }
            return;
        }

        if (currentGridMode == Prefs.GRID_MODE_SPORT) {
            sourceBadgeText.setText(label);
            sourceBadgeText.setTextColor(Prefs.getAccentContrastText(currentAccentColor));
            sourceBadgeText.setVisibility(View.VISIBLE);
        } else if (currentGridMode == Prefs.GRID_MODE_CARPLAY) {
            sourceBadgeText.setText(label);
            sourceBadgeText.setTextColor(0xFFFFFFFF);
            sourceBadgeText.setVisibility(View.VISIBLE);
        } else {
            int radius = Math.round(topH * 0.28f);
            sourceBadgeText.setText(label);
            sourceBadgeText.setTextColor(legacyText);
            sourceBadgeText.setBackgroundDrawable(UiStyle.makeStatusPillBg(legacyTint, radius));
            sourceBadgeText.setVisibility(View.VISIBLE);
        }
    }

    // -------------------------------------------------------------------------
    // Built-in FM Radio Overlay
    // -------------------------------------------------------------------------

    private void buildFmOverlay() {
        fmOverlay = new FrameLayout(this);
        fmOverlay.setBackgroundColor(UiStyle.COLOR_OVERLAY_BG);
        fmOverlay.setVisibility(View.GONE);
        fmOverlay.setClickable(true);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(gap * 2, gap, gap * 2, gap * 2);
        fmOverlay.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Header
        LinearLayout hdr = new LinearLayout(this);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);
        int hdrH = Math.max(52, Math.round(screenH * 0.125f));

        TextView title = new TextView(this);
        title.setText("วิทยุ FM");
        title.setTextColor(0xFF67E8F9);
        FontCache.applyBold(title);
        title.setTextSize(TypedValue.COMPLEX_UNIT_PX, hdrH * 0.40f);
        hdr.addView(title, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        int btnH = Math.round(hdrH * 0.78f);
        TextView stockBtn = makeOverlayBtn("เปิดแอปวิทยุเดิม", 0xFF1E293B, 0xFF334155, 0xFF475569, hdrH);
        stockBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                hideFmOverlay();
                AppLoader.launchBoundOrCandidate(MainActivity.this,
                        Prefs.KEY_PKG_RADIO, Prefs.RADIO_CANDIDATES, "ไม่พบแอปวิทยุเดิม");
            }
        });
        LinearLayout.LayoutParams stLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, btnH);
        stLp.rightMargin = gap;
        hdr.addView(stockBtn, stLp);

        TextView closeBtn = makeOverlayBtn("ปิด", 0xFFB91C1C, 0xFFDC2626, 0xFFFCA5A5, hdrH);
        closeBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                hideFmOverlay();
            }
        });
        hdr.addView(closeBtn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, btnH));
        col.addView(hdr, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, hdrH));

        // Hero frequency card
        LinearLayout heroCard = new LinearLayout(this);
        heroCard.setOrientation(LinearLayout.VERTICAL);
        heroCard.setGravity(Gravity.CENTER);
        heroCard.setBackgroundDrawable(UiStyle.makeGradientCard(
                0xFF122030, 0xFF0C1420, UiStyle.withAlpha(ACCENT_RADIO, 0x77),
                Math.round(screenH * 0.036f), 2));
        heroCard.setPadding(gap * 2, gap, gap * 2, gap);
        LinearLayout.LayoutParams heroLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1.15f);
        heroLp.topMargin = gap;

        fmFreqHeroText = new TextView(this);
        fmFreqHeroText.setText("FM --.- MHz");
        fmFreqHeroText.setTextColor(UiStyle.COLOR_TEXT_MAIN);
        FontCache.applyBold(fmFreqHeroText);
        fmFreqHeroText.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(36f, screenH * 0.135f));
        fmFreqHeroText.setGravity(Gravity.CENTER);
        heroCard.addView(fmFreqHeroText);

        fmRdsSubText = new TextView(this);
        fmRdsSubText.setText("กดค้างช่องด้านล่างเพื่อบันทึกคลื่นปัจจุบัน");
        fmRdsSubText.setTextColor(UiStyle.COLOR_TEXT_SUB);
        FontCache.applyMedium(fmRdsSubText);
        fmRdsSubText.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(14f, screenH * 0.032f));
        fmRdsSubText.setGravity(Gravity.CENTER);
        heroCard.addView(fmRdsSubText);

        // Controls row: << Seek  |  -0.1  |  +0.1  |  Seek >>
        LinearLayout ctrlRow = new LinearLayout(this);
        ctrlRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams ctrlLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(48, Math.round(screenH * 0.125f)));
        ctrlLp.topMargin = gap;

        addFmCtrlBtn(ctrlRow, "หาคลื่นก่อนหน้า", 0xFF1A2538, 0xFF283750, false, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (fytBridge != null) fytBridge.radioSeekDown();
            }
        });
        addFmCtrlBtn(ctrlRow, "-0.1", 0xFF0E7490, 0xFF0891B2, true, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (fytBridge != null) fytBridge.radioFreqDown();
            }
        });
        addFmCtrlBtn(ctrlRow, "+0.1", 0xFF0E7490, 0xFF0891B2, true, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (fytBridge != null) fytBridge.radioFreqUp();
            }
        });
        addFmCtrlBtn(ctrlRow, "หาคลื่นถัดไป", 0xFF1A2538, 0xFF283750, true, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (fytBridge != null) fytBridge.radioSeekUp();
            }
        });
        heroCard.addView(ctrlRow, ctrlLp);
        col.addView(heroCard, heroLp);

        // 6 Preset buttons (2x3)
        LinearLayout presetsWrap = new LinearLayout(this);
        presetsWrap.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams pwLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1.0f);
        pwLp.topMargin = gap;

        for (int r = 0; r < 2; r++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
            if (r == 1) rLp.topMargin = gap;
            for (int c = 0; c < 3; c++) {
                final int slot = r * 3 + c;
                TextView pv = new TextView(this);
                pv.setGravity(Gravity.CENTER);
                FontCache.applyBold(pv);
                pv.setTextColor(UiStyle.COLOR_TEXT_MAIN);
                pv.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(18f, screenH * 0.048f));
                pv.setClickable(true);
                pv.setFocusable(true);
                pv.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        int khz = Prefs.getFmPresetKhz(MainActivity.this, slot);
                        if (fytBridge != null) {
                            fytBridge.activateRadioSource();
                            fytBridge.radioTuneToKhz(khz);
                            AppLoader.toast(MainActivity.this,
                                    String.format(Locale.US, "กำลังจูนไป %.1f MHz...", khz / 1000f));
                        }
                    }
                });
                pv.setOnLongClickListener(new View.OnLongClickListener() {
                    @Override
                    public boolean onLongClick(View v) {
                        int cur = (fytBridge != null) ? fytBridge.getRadioFreqKhz() : 0;
                        if (cur >= 76000 && cur <= 108500) {
                            Prefs.setFmPresetKhz(MainActivity.this, slot, cur);
                            refreshFmOverlayUi();
                            AppLoader.toast(MainActivity.this,
                                    String.format(Locale.US, "บันทึกคลื่น %.1f MHz ลงช่อง %d แล้ว", cur / 1000f, slot + 1));
                        } else {
                            AppLoader.toast(MainActivity.this, "ยังไม่ได้รับเลขคลื่น FM จากบอร์ดรถ");
                        }
                        return true;
                    }
                });
                fmPresetViews[slot] = pv;
                LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
                if (c > 0) pLp.leftMargin = gap;
                row.addView(pv, pLp);
            }
            presetsWrap.addView(row, rLp);
        }
        col.addView(presetsWrap, pwLp);
    }

    private void addFmCtrlBtn(LinearLayout row, String label, int bg, int bgPressed,
                              boolean leftGap, View.OnClickListener onClick) {
        TextView btn = new TextView(this);
        btn.setText(label);
        btn.setTextColor(Color.WHITE);
        FontCache.applyBold(btn);
        btn.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(15f, screenH * 0.036f));
        btn.setGravity(Gravity.CENTER);
        btn.setClickable(true);
        btn.setFocusable(true);
        btn.setBackgroundDrawable(UiStyle.makeActionBtn(bg, bgPressed, 0x45FFFFFF, Math.round(screenH * 0.025f)));
        btn.setOnClickListener(onClick);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        if (leftGap) lp.leftMargin = gap;
        row.addView(btn, lp);
    }

    private void openFmOverlay() {
        hideAllOverlays();
        activeSource = "radio";
        if (usbPlayer != null) usbPlayer.pause();
        if (fytBridge != null) fytBridge.activateRadioSource();
        updateSourceBadge();
        updateDockActiveStates();
        updateMediaBarDisplay();
        refreshFmOverlayUi();
        fmOverlay.setVisibility(View.VISIBLE);
    }

    private void hideFmOverlay() {
        if (fmOverlay != null) fmOverlay.setVisibility(View.GONE);
    }

    private void refreshFmOverlayUi() {
        if (fmFreqHeroText == null) return;
        int curKhz = (fytBridge != null) ? fytBridge.getRadioFreqKhz() : 0;
        String disp = (fytBridge != null) ? fytBridge.getRadioFreqDisplay() : "";
        fmFreqHeroText.setText(disp.isEmpty() ? "FM --.- MHz" : disp);

        if (fmRdsSubText != null) {
            String rds = (fytBridge != null) ? fytBridge.getRadioRdsText() : "";
            boolean searching = (fytBridge != null) && fytBridge.isRadioSearching();
            if (searching) {
                fmRdsSubText.setText("กำลังค้นหาคลื่นวิทยุ...");
            } else if (!rds.isEmpty()) {
                fmRdsSubText.setText(rds + "  •  กดค้างช่องด้านล่างเพื่อบันทึก");
            } else {
                fmRdsSubText.setText("แตะช่องโปรดเพื่อเปลี่ยนคลื่น  •  กดค้างเพื่อบันทึกคลื่นนี้");
            }
        }

        int rad = Math.round(screenH * 0.028f);
        for (int i = 0; i < 6; i++) {
            TextView pv = fmPresetViews[i];
            if (pv == null) continue;
            int pKhz = Prefs.getFmPresetKhz(this, i);
            boolean active = (curKhz > 0 && Math.abs(curKhz - pKhz) <= 50);
            pv.setText(String.format(Locale.US, "CH%d  %.1f", i + 1, pKhz / 1000f));
            pv.setBackgroundDrawable(UiStyle.makeOverlayCard(active, ACCENT_RADIO, rad));
            pv.setTextColor(active ? 0xFF67E8F9 : UiStyle.COLOR_TEXT_MAIN);
        }
    }

    // -------------------------------------------------------------------------
    // Built-in Bluetooth Manager Overlay
    // -------------------------------------------------------------------------

    private void buildBtOverlay() {
        btOverlay = new FrameLayout(this);
        btOverlay.setBackgroundColor(UiStyle.COLOR_OVERLAY_BG);
        btOverlay.setVisibility(View.GONE);
        btOverlay.setClickable(true);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(gap * 2, gap, gap * 2, gap);
        btOverlay.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Header
        LinearLayout hdr = new LinearLayout(this);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);
        int hdrH = Math.max(52, Math.round(screenH * 0.125f));

        TextView title = new TextView(this);
        title.setText("เชื่อมต่อ Bluetooth");
        title.setTextColor(0xFF93C5FD);
        FontCache.applyBold(title);
        title.setTextSize(TypedValue.COMPLEX_UNIT_PX, hdrH * 0.38f);
        hdr.addView(title, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        int btnH = Math.round(hdrH * 0.78f);
        btScanBtn = makeOverlayBtn("สแกนหา", 0xFF1D4ED8, 0xFF2563EB, 0xFF93C5FD, hdrH);
        btScanBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (fytBridge == null) return;
                btScanning = !btScanning;
                handler.removeCallbacks(btAutoStopScanRunnable);
                if (btScanning) {
                    fytBridge.btStartDiscovery();
                    btScanBtn.setText("หยุดสแกน");
                    // Auto-stop after 15s so 2.4 GHz radio stops interfering with A2DP audio
                    handler.postDelayed(btAutoStopScanRunnable, 15000L);
                } else {
                    fytBridge.btStopDiscovery();
                    btScanBtn.setText("สแกนหา");
                }
            }
        });
        LinearLayout.LayoutParams scLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, btnH);
        scLp.rightMargin = gap;
        hdr.addView(btScanBtn, scLp);

        TextView oldBtn = makeOverlayBtn("หน้า BT เดิม", 0xFF1E293B, 0xFF334155, 0xFF475569, hdrH);
        oldBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                hideBtOverlay();
                AppLoader.launchBluetoothPairing(MainActivity.this);
            }
        });
        LinearLayout.LayoutParams obLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, btnH);
        obLp.rightMargin = gap;
        hdr.addView(oldBtn, obLp);

        TextView closeBtn = makeOverlayBtn("ปิด", 0xFFB91C1C, 0xFFDC2626, 0xFFFCA5A5, hdrH);
        closeBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                hideBtOverlay();
            }
        });
        hdr.addView(closeBtn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, btnH));
        col.addView(hdr, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, hdrH));

        // Status card
        LinearLayout statusCard = new LinearLayout(this);
        statusCard.setOrientation(LinearLayout.HORIZONTAL);
        statusCard.setGravity(Gravity.CENTER_VERTICAL);
        statusCard.setBackgroundDrawable(UiStyle.makeGradientCard(
                0xFF121F36, 0xFF0C1424, UiStyle.withAlpha(ACCENT_BT, 0x77),
                Math.round(screenH * 0.028f), 1));
        statusCard.setPadding(gap * 2, gap, gap * 2, gap);
        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardLp.topMargin = gap;

        LinearLayout infoCol = new LinearLayout(this);
        infoCol.setOrientation(LinearLayout.VERTICAL);

        btPhoneStatusText = new TextView(this);
        btPhoneStatusText.setText("ยังไม่ได้เชื่อมต่อมือถือ");
        btPhoneStatusText.setTextColor(UiStyle.COLOR_TEXT_MAIN);
        FontCache.applyBold(btPhoneStatusText);
        btPhoneStatusText.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(17f, screenH * 0.042f));
        infoCol.addView(btPhoneStatusText);

        btLocalInfoText = new TextView(this);
        btLocalInfoText.setText("ชื่อบลูทูธจอรถ: -  •  PIN: 0000");
        btLocalInfoText.setTextColor(UiStyle.COLOR_TEXT_SUB);
        FontCache.applyMedium(btLocalInfoText);
        btLocalInfoText.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(13f, screenH * 0.030f));
        infoCol.addView(btLocalInfoText);
        statusCard.addView(infoCol, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        btReconnectBtn = makeOverlayBtn("เชื่อมใหม่", 0xFF15803D, 0xFF16A34A, 0xFF86EFAC, hdrH);
        btReconnectBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (fytBridge == null) return;
                fytBridge.btReconnect();
                AppLoader.toast(MainActivity.this, "กำลังเชื่อมต่อมือถือล่าสุด...");
            }
        });
        LinearLayout.LayoutParams rcLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, btnH);
        rcLp.rightMargin = gap;
        statusCard.addView(btReconnectBtn, rcLp);

        btCutBtn = makeOverlayBtn("ตัด / สลับเครื่อง", 0xFF991B1B, 0xFFB91C1C, 0xFFFCA5A5, hdrH);
        btCutBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                hideBtOverlay();
                AppLoader.launchBluetoothPairing(MainActivity.this);
            }
        });
        statusCard.addView(btCutBtn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, btnH));
        col.addView(statusCard, cardLp);

        // Device list body
        FrameLayout body = new FrameLayout(this);
        LinearLayout.LayoutParams bodyLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        bodyLp.topMargin = gap;
        col.addView(body, bodyLp);

        btEmptyText = new TextView(this);
        btEmptyText.setText("ต่อมือถือเครื่องใหม่: เปิด Bluetooth บนมือถือแล้วเลือกชื่อจอรถด้านบน\nหรือกด 'ตัด / สลับเครื่อง' เพื่อจัดการในหน้า Bluetooth เดิม");
        btEmptyText.setTextColor(UiStyle.COLOR_TEXT_SUB);
        FontCache.applyMedium(btEmptyText);
        btEmptyText.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(16f, screenH * 0.040f));
        btEmptyText.setGravity(Gravity.CENTER);
        body.addView(btEmptyText, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        btListView = new ListView(this);
        btListView.setDivider(null);
        btListView.setDividerHeight(gap);
        btListView.setCacheColorHint(Color.TRANSPARENT);
        btAdapter = new BtDeviceAdapter();
        btListView.setAdapter(btAdapter);
        btListView.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                if (position < 0 || position >= btDevicesView.size() || fytBridge == null) return;
                FytBridge.BtDevice d = btDevicesView.get(position);
                fytBridge.btConnectDevice(d.mac);
                AppLoader.toast(MainActivity.this, "กำลังเชื่อมต่อ " + d.name + "...");
            }
        });
        body.addView(btListView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private void openBtOverlay() {
        hideAllOverlays();
        activeSource = "bt";
        if (usbPlayer != null) usbPlayer.pause();
        btScanning = false;
        if (btScanBtn != null) btScanBtn.setText("สแกนหา");
        if (fytBridge != null) {
            fytBridge.activateBtMusicSource();
            fytBridge.btQueryPairList();
        }
        updateSourceBadge();
        updateDockActiveStates();
        updateMediaBarDisplay();
        refreshBtOverlayUi();
        btOverlay.setVisibility(View.VISIBLE);
    }

    private void hideBtOverlay() {
        handler.removeCallbacks(btAutoStopScanRunnable);
        if (btScanning && fytBridge != null) {
            fytBridge.btStopDiscovery();
        }
        btScanning = false;
        if (btScanBtn != null) btScanBtn.setText("สแกนหา");
        if (btOverlay != null) btOverlay.setVisibility(View.GONE);
    }

    private void refreshBtOverlayUi() {
        if (btOverlay == null || btPhoneStatusText == null) return;
        String phone = (fytBridge != null) ? fytBridge.getBtPhoneName() : "";
        boolean conn = (fytBridge != null) && fytBridge.isBtConnected();
        boolean linking = (fytBridge != null) && fytBridge.isBtLinking();

        if (conn) {
            btPhoneStatusText.setText("● เชื่อมต่ออยู่: " + (phone.isEmpty() ? "อุปกรณ์ Bluetooth" : phone));
            btPhoneStatusText.setTextColor(0xFF6EE7B7);
        } else if (linking) {
            btPhoneStatusText.setText("● กำลังเชื่อมต่อ...");
            btPhoneStatusText.setTextColor(0xFFFCD34D);
        } else {
            btPhoneStatusText.setText("○ ตัดการเชื่อมต่อแล้ว (พร้อมรับเครื่องใหม่)");
            btPhoneStatusText.setTextColor(0xFFFCA5A5);
        }

        if (btLocalInfoText != null) {
            String local = (fytBridge != null) ? fytBridge.getBtLocalName() : "";
            String pin = (fytBridge != null) ? fytBridge.getBtPinCode() : "";
            btLocalInfoText.setText("ชื่อจอรถ: " + (local.isEmpty() ? "ไม่ทราบ" : local)
                    + "  •  รหัส PIN: " + (pin.isEmpty() ? "0000" : pin));
        }

        btDevicesView.clear();
        if (fytBridge != null) {
            btDevicesView.addAll(fytBridge.getBtDevicesSnapshot());
        }
        if (btAdapter != null) btAdapter.notifyDataSetChanged();
        boolean empty = btDevicesView.isEmpty();
        if (btEmptyText != null) btEmptyText.setVisibility(empty ? View.VISIBLE : View.GONE);
        if (btListView != null) btListView.setVisibility(empty ? View.GONE : View.VISIBLE);
    }

    private final class BtDeviceAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return btDevicesView.size();
        }

        @Override
        public Object getItem(int position) {
            return btDevicesView.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            LinearLayout row;
            TextView nameTv;
            TextView macTv;
            if (convertView instanceof LinearLayout && convertView.getTag() instanceof TextView[]) {
                row = (LinearLayout) convertView;
                TextView[] h = (TextView[]) row.getTag();
                nameTv = h[0];
                macTv = h[1];
            } else {
                row = new LinearLayout(MainActivity.this);
                row.setOrientation(LinearLayout.VERTICAL);
                int padH = Math.max(14, Math.round(screenW * 0.022f));
                int padV = Math.max(10, Math.round(screenH * 0.020f));
                row.setPadding(padH, padV, padH, padV);

                nameTv = new TextView(MainActivity.this);
                FontCache.applyBold(nameTv);
                nameTv.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(18f, screenH * 0.044f));
                nameTv.setSingleLine(true);
                nameTv.setEllipsize(TextUtils.TruncateAt.END);
                row.addView(nameTv);

                macTv = new TextView(MainActivity.this);
                FontCache.applyMedium(macTv);
                macTv.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(13f, screenH * 0.028f));
                macTv.setSingleLine(true);
                row.addView(macTv);
                row.setTag(new TextView[]{nameTv, macTv});
            }

            FytBridge.BtDevice d = btDevicesView.get(position);
            String curMac = (fytBridge != null) ? FytBridge.compactMac(fytBridge.getBtPhoneMac()) : null;
            boolean active = (curMac != null && curMac.equals(d.mac));
            row.setBackgroundDrawable(UiStyle.makeOverlayCard(active, ACCENT_BT, Math.round(screenH * 0.024f)));
            nameTv.setText(d.name + (active ? "  •  กำลังเชื่อมต่อ" : ""));
            nameTv.setTextColor(active ? 0xFF93C5FD : UiStyle.COLOR_TEXT_MAIN);
            macTv.setText((d.paired ? "จับคู่แล้ว • " : "พบใกล้เคียง • ") + d.mac);
            macTv.setTextColor(active ? 0xFFBFDBFE : UiStyle.COLOR_TEXT_MUTED);
            return row;
        }
    }

    // -------------------------------------------------------------------------
    // Built-in USB Music Overlay
    // -------------------------------------------------------------------------

    private void buildUsbOverlay() {
        usbOverlay = new FrameLayout(this);
        usbOverlay.setBackgroundColor(UiStyle.COLOR_OVERLAY_BG);
        usbOverlay.setVisibility(View.GONE);
        usbOverlay.setClickable(true);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(gap, gap, gap, gap);
        usbOverlay.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout hdr = new LinearLayout(this);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);
        int hdrH = Math.max(52, Math.round(screenH * 0.125f));

        usbHeaderTitle = new TextView(this);
        usbHeaderTitle.setText("คลังเพลง");
        usbHeaderTitle.setTextColor(0xFFFCD34D);
        FontCache.applyBold(usbHeaderTitle);
        usbHeaderTitle.setTextSize(TypedValue.COMPLEX_UNIT_PX, hdrH * 0.36f);
        usbHeaderTitle.setSingleLine(true);
        usbHeaderTitle.setEllipsize(TextUtils.TruncateAt.END);
        hdr.addView(usbHeaderTitle, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        int btnH = Math.round(hdrH * 0.78f);
        int bGap = Math.max(6, Math.round(gap * 0.8f));

        TextView playAllBtn = makeOverlayBtn("เล่นทั้งหมด", 0xFF15803D, 0xFF16A34A, 0xFF86EFAC, hdrH);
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

        usbShuffleBtn = makeOverlayBtn(
                usbPlayer.isShuffle() ? "สุ่ม: เปิด" : "สุ่ม: ปิด",
                0xFF1D4ED8, 0xFF2563EB, 0xFF93C5FD, hdrH);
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

        TextView scanBtn = makeOverlayBtn("สแกนใหม่", 0xFF1E293B, 0xFF334155, 0xFF64748B, hdrH);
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

        TextView closeBtn = makeOverlayBtn("ปิด", 0xFFB91C1C, 0xFFDC2626, 0xFFFCA5A5, hdrH);
        closeBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                hideUsbOverlay();
            }
        });
        hdr.addView(closeBtn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, btnH));
        col.addView(hdr, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, hdrH));

        // 3-tab source bar: ทั้งหมด / ในเครื่อง / USB
        LinearLayout sourceBar = new LinearLayout(this);
        sourceBar.setOrientation(LinearLayout.HORIZONTAL);
        int tabH = Math.max(40, Math.round(screenH * 0.095f));
        LinearLayout.LayoutParams srcBarLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, tabH);
        srcBarLp.topMargin = gap;

        usbTabAll = makeSourceTab("ทั้งหมด (0)", UsbMusicPlayer.SOURCE_ALL);
        sourceBar.addView(usbTabAll, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));

        usbTabInternal = makeSourceTab("ในเครื่อง (0)", UsbMusicPlayer.SOURCE_INTERNAL);
        LinearLayout.LayoutParams tiLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        tiLp.leftMargin = gap;
        sourceBar.addView(usbTabInternal, tiLp);

        usbTabUsb = makeSourceTab("USB (0)", UsbMusicPlayer.SOURCE_USB);
        LinearLayout.LayoutParams tuLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        tuLp.leftMargin = gap;
        sourceBar.addView(usbTabUsb, tuLp);

        col.addView(sourceBar, srcBarLp);
        updateUsbSourceTabs();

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

        FrameLayout body = new FrameLayout(this);
        LinearLayout.LayoutParams bodyLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        bodyLp.topMargin = gap;
        col.addView(body, bodyLp);

        usbEmptyText = new TextView(this);
        usbEmptyText.setText("กำลังค้นหาเพลงใน USB...");
        usbEmptyText.setTextColor(UiStyle.COLOR_TEXT_SUB);
        FontCache.applyMedium(usbEmptyText);
        usbEmptyText.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(18f, screenH * 0.044f));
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

    private TextView makeOverlayBtn(String text, int bg, int bgPressed, int stroke, int hdrH) {
        TextView btn = new TextView(this);
        btn.setText(text);
        btn.setTextColor(Color.WHITE);
        FontCache.applyBold(btn);
        btn.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(13f, hdrH * 0.26f));
        btn.setGravity(Gravity.CENTER);
        int hPad = Math.max(12, Math.round(screenW * 0.018f));
        btn.setPadding(hPad, 0, hPad, 0);
        btn.setClickable(true);
        btn.setFocusable(true);
        btn.setBackgroundDrawable(UiStyle.makeActionBtn(bg, bgPressed, stroke, Math.round(hdrH * 0.28f)));
        return btn;
    }

    private TextView makeSourceTab(String label, final int source) {
        TextView tab = new TextView(this);
        tab.setText(label);
        tab.setGravity(Gravity.CENTER);
        FontCache.applyBold(tab);
        tab.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(14f, screenH * 0.032f));
        tab.setSingleLine(true);
        tab.setClickable(true);
        tab.setFocusable(true);
        tab.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (usbPlayer != null) {
                    usbPlayer.setSelectedSource(source);
                }
            }
        });
        return tab;
    }

    private void updateUsbSourceTabs() {
        if (usbPlayer == null || usbTabAll == null || usbTabInternal == null || usbTabUsb == null) return;
        int cur = usbPlayer.getSelectedSource();
        int rad = Math.round(screenH * 0.025f);

        usbTabAll.setText("ทั้งหมด (" + usbPlayer.getAllTrackCount() + ")");
        usbTabAll.setTextColor(cur == UsbMusicPlayer.SOURCE_ALL ? 0xFFFCD34D : UiStyle.COLOR_TEXT_SUB);
        usbTabAll.setBackgroundDrawable(UiStyle.makeOverlayCard(cur == UsbMusicPlayer.SOURCE_ALL, ACCENT_USB, rad));

        usbTabInternal.setText("ในเครื่อง (" + usbPlayer.getInternalTrackCount() + ")");
        usbTabInternal.setTextColor(cur == UsbMusicPlayer.SOURCE_INTERNAL ? 0xFFFCD34D : UiStyle.COLOR_TEXT_SUB);
        usbTabInternal.setBackgroundDrawable(UiStyle.makeOverlayCard(cur == UsbMusicPlayer.SOURCE_INTERNAL, ACCENT_USB, rad));

        usbTabUsb.setText("USB (" + usbPlayer.getUsbTrackCount() + ")");
        usbTabUsb.setTextColor(cur == UsbMusicPlayer.SOURCE_USB ? 0xFFFCD34D : UiStyle.COLOR_TEXT_SUB);
        usbTabUsb.setBackgroundDrawable(UiStyle.makeOverlayCard(cur == UsbMusicPlayer.SOURCE_USB, ACCENT_USB, rad));
    }

    private void rebuildUsbFolderChips() {
        if (usbFolderScroll == null || usbFolderBar == null || usbPlayer == null) return;
        usbFolderBar.removeAllViews();
        List<String> flds = usbPlayer.getFolders();
        if (usbPlayer.getSourceTrackCount(usbPlayer.getSelectedSource()) == 0 || flds.size() <= 1) {
            usbFolderScroll.setVisibility(View.GONE);
            return;
        }
        String selected = usbPlayer.getSelectedFolder();
        int chipGap = Math.max(6, Math.round(gap * 0.8f));

        addFolderChip("ทุกโฟลเดอร์ (" + usbPlayer.getFolderTrackCount("") + ")", "", selected.isEmpty(), chipGap);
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
        chip.setTextColor(active ? Color.WHITE : UiStyle.COLOR_TEXT_SUB);
        FontCache.applyBold(chip);
        chip.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(13f, screenH * 0.030f));
        chip.setSingleLine(true);
        chip.setGravity(Gravity.CENTER);
        int hPad = Math.max(14, Math.round(screenW * 0.020f));
        int vPad = Math.max(7, Math.round(screenH * 0.013f));
        chip.setPadding(hPad, vPad, hPad, vPad);
        chip.setClickable(true);
        chip.setFocusable(true);
        int rad = Math.round(screenH * 0.028f);
        chip.setBackgroundDrawable(UiStyle.makeOverlayCard(active, ACCENT_USB, rad));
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
        hideAllOverlays();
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
                int padV = Math.max(10, Math.round(screenH * 0.018f));
                row.setPadding(padH, padV, padH, padV);

                titleTv = new TextView(MainActivity.this);
                FontCache.applyBold(titleTv);
                titleTv.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(17f, screenH * 0.042f));
                titleTv.setSingleLine(true);
                titleTv.setEllipsize(TextUtils.TruncateAt.END);
                row.addView(titleTv);

                subTv = new TextView(MainActivity.this);
                FontCache.applyMedium(subTv);
                subTv.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(13f, screenH * 0.028f));
                subTv.setSingleLine(true);
                subTv.setEllipsize(TextUtils.TruncateAt.END);
                row.addView(subTv);

                row.setTag(new TextView[]{titleTv, subTv});
            }

            UsbMusicPlayer.Track t = usbTracksView.get(position);
            boolean active = (position == usbPlayer.getCurrentIndex());
            row.setBackgroundDrawable(UiStyle.makeOverlayCard(active, ACCENT_USB, Math.round(screenH * 0.024f)));
            if (active) {
                titleTv.setTextColor(0xFFFCD34D);
                titleTv.setText((usbPlayer.isPlaying() ? "กำลังเล่น • " : "หยุดอยู่ • ") + t.title);
                subTv.setTextColor(0xFFFDE68A);
            } else {
                titleTv.setTextColor(UiStyle.COLOR_TEXT_MAIN);
                titleTv.setText(t.title);
                subTv.setTextColor(UiStyle.COLOR_TEXT_MUTED);
            }
            subTv.setText((t.fromUsb ? "USB • " : "ในเครื่อง • ") + t.folder);
            return row;
        }
    }

    // -------------------------------------------------------------------------
    // Giant Night Clock Sleep Overlay (Clock + Full Thai Date + Pitch-Black Toggle)
    // -------------------------------------------------------------------------

    private void buildSleepOverlay() {
        sleepOverlay = new FrameLayout(this);
        sleepOverlay.setBackgroundColor(Color.BLACK);
        sleepOverlay.setVisibility(View.GONE);
        sleepOverlay.setClickable(true);
        sleepOverlay.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                setSleepMode(false);
            }
        });

        sleepClockContainer = new LinearLayout(this);
        sleepClockContainer.setOrientation(LinearLayout.VERTICAL);
        sleepClockContainer.setGravity(Gravity.CENTER);
        int sPadH = Math.round(screenW * 0.03f);
        sleepClockContainer.setPadding(sPadH, 0, sPadH, 0);
        sleepOverlay.addView(sleepClockContainer, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));

        sleepClockText = new TextView(this);
        sleepClockText.setText("00:00");
        sleepClockText.setTextColor(0xFFD4DEE9);
        FontCache.applyBold(sleepClockText);
        sleepClockText.setIncludeFontPadding(false); // Safe for ASCII digits only
        sleepClockText.setSingleLine(true);
        sleepClockText.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(130f, screenH * 0.43f));
        sleepClockText.setGravity(Gravity.CENTER);
        sleepClockContainer.addView(sleepClockText, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        sleepDateText = new TextView(this);
        sleepDateText.setText("");
        sleepDateText.setTextColor(0xFF94A3B8);
        FontCache.applyMedium(sleepDateText);
        sleepDateText.setSingleLine(true);
        sleepDateText.setEllipsize(TextUtils.TruncateAt.END);
        sleepDateText.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(30f, screenH * 0.100f));
        sleepDateText.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams sdLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sdLp.topMargin = Math.round(screenH * 0.020f);
        sleepClockContainer.addView(sleepDateText, sdLp);

        sleepMetaText = new TextView(this);
        sleepMetaText.setText("");
        sleepMetaText.setTextColor(0xFF64748B);
        FontCache.applyMedium(sleepMetaText);
        sleepMetaText.setSingleLine(true);
        sleepMetaText.setEllipsize(TextUtils.TruncateAt.END);
        sleepMetaText.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(18f, screenH * 0.052f));
        sleepMetaText.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams smLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        smLp.topMargin = Math.round(screenH * 0.022f);
        sleepClockContainer.addView(sleepMetaText, smLp);

        sleepModeToggleBtn = new TextView(this);
        sleepModeToggleBtn.setText("จอดำสนิท");
        sleepModeToggleBtn.setTextColor(0xFF64748B);
        FontCache.applyMedium(sleepModeToggleBtn);
        sleepModeToggleBtn.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(13f, screenH * 0.028f));
        int hPad = Math.round(screenW * 0.028f);
        int vPad = Math.round(screenH * 0.014f);
        sleepModeToggleBtn.setPadding(hPad, vPad, hPad, vPad);
        sleepModeToggleBtn.setBackgroundDrawable(UiStyle.makeFlatCard(0xFF0A0F18, 0x25FFFFFF, 999, 1));
        sleepModeToggleBtn.setClickable(true);
        sleepModeToggleBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sleepPitchBlack = !sleepPitchBlack;
                applySleepVisuals();
            }
        });
        FrameLayout.LayoutParams tbLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        tbLp.bottomMargin = Math.round(screenH * 0.05f);
        sleepOverlay.addView(sleepModeToggleBtn, tbLp);
    }

    private void updateSleepTelemetry() {
        if (sleepMetaText == null) return;
        StringBuilder sb = new StringBuilder();
        if (Prefs.isShowGpsSpeed(this) && currentSpeedKmh >= 0) {
            sb.append(currentSpeedKmh).append(" km/h");
        }
        if ("radio".equals(activeSource) && fytBridge != null) {
            String f = fytBridge.getRadioFreqDisplay();
            if (!f.isEmpty()) {
                if (sb.length() > 0) sb.append("  •  ");
                sb.append(f);
            }
        } else if ("usb".equals(activeSource) && usbPlayer != null && usbPlayer.isPlaying()) {
            UsbMusicPlayer.Track cur = usbPlayer.getCurrentTrack();
            if (cur != null) {
                if (sb.length() > 0) sb.append("  •  ");
                sb.append(cur.title);
            }
        } else if ("bt".equals(activeSource) && fytBridge != null && !fytBridge.getBtPhoneName().isEmpty()) {
            if (sb.length() > 0) sb.append("  •  ");
            sb.append("BT • ").append(fytBridge.getBtPhoneName());
        }
        if (sb.length() == 0) {
            sleepMetaText.setText("แตะหน้าจอเพื่อตื่น");
        } else {
            sleepMetaText.setText(sb.toString());
        }
    }

    private void applySleepVisuals() {
        boolean showClock = !sleepPitchBlack;
        if (sleepClockContainer != null) {
            sleepClockContainer.setVisibility(showClock ? View.VISIBLE : View.GONE);
        }
        if (sleepModeToggleBtn != null) {
            sleepModeToggleBtn.setText(showClock ? "จอดำสนิท" : "แสดงนาฬิกา");
        }
        try {
            WindowManager.LayoutParams lp = getWindow().getAttributes();
            if (isSleeping) {
                lp.screenBrightness = showClock ? 0.05f : 0.01f;
                if (showClock) {
                    getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                } else {
                    getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                }
            }
            getWindow().setAttributes(lp);
        } catch (Throwable ignored) {
        }
    }

    // -------------------------------------------------------------------------
    // Right Control Rail
    // -------------------------------------------------------------------------

    private View buildRightRail() {
        LinearLayout rail = new LinearLayout(this);
        rail.setOrientation(LinearLayout.VERTICAL);
        rail.setBackgroundColor(UiStyle.COLOR_RAIL_BG);
        int pad = Math.max(6, Math.round(gap * 0.70f));
        rail.setPadding(pad, pad, pad, pad);

        wifiRailBtn = makeRailButtonShell(pad, false, ACCENT_SKY);
        wifiIconView = new TileIconView(this, TileIconView.ICON_WIFI, ACCENT_SKY);
        int iconSz = Math.round(Math.min(railW * 0.34f, screenH * 0.076f));
        wifiRailBtn.addView(wifiIconView, new LinearLayout.LayoutParams(iconSz, iconSz));
        wifiLabelText = makeRailLabel("Wi-Fi");
        wifiRailBtn.addView(wifiLabelText, makeRailLabelLp());
        wifiRailBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                AppLoader.openWifiSettings(MainActivity.this);
            }
        });
        rail.addView(wifiRailBtn, makeRailItemLp(pad, false));

        View.OnLongClickListener eqLongClick = new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                AppLoader.launchEq(MainActivity.this);
                return true;
            }
        };

        LinearLayout volUpBtn = makeRailButtonShell(pad, false, ACCENT_SKY);
        volUpBtn.addView(new TileIconView(this, TileIconView.ICON_VOL_UP, UiStyle.COLOR_TEXT_MAIN),
                new LinearLayout.LayoutParams(iconSz, iconSz));
        volUpBtn.addView(makeRailLabel("ดังขึ้น"), makeRailLabelLp());
        volUpBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                adjustVolume(true);
            }
        });
        volUpBtn.setOnLongClickListener(eqLongClick);
        rail.addView(volUpBtn, makeRailItemLp(pad, true));

        LinearLayout volDownBtn = makeRailButtonShell(pad, false, ACCENT_SKY);
        volDownBtn.addView(new TileIconView(this, TileIconView.ICON_VOL_DOWN, UiStyle.COLOR_TEXT_MAIN),
                new LinearLayout.LayoutParams(iconSz, iconSz));
        volDownBtn.addView(makeRailLabel("เบาลง"), makeRailLabelLp());
        volDownBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                adjustVolume(false);
            }
        });
        volDownBtn.setOnLongClickListener(eqLongClick);
        rail.addView(volDownBtn, makeRailItemLp(pad, true));

        LinearLayout appsBtn = makeRailButtonShell(pad, false, ACCENT_SKY);
        appsBtn.addView(new TileIconView(this, TileIconView.ICON_APPS, ACCENT_SKY),
                new LinearLayout.LayoutParams(iconSz, iconSz));
        appsBtn.addView(makeRailLabel("แอป"), makeRailLabelLp());
        appsBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showAppDrawer();
            }
        });
        rail.addView(appsBtn, makeRailItemLp(pad, true));

        LinearLayout sleepBtn = makeRailButtonShell(pad, false, 0xFFFCA5A5);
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

    private LinearLayout makeRailButtonShell(int pad, boolean highlighted, int accentColor) {
        LinearLayout btn = new LinearLayout(this);
        btn.setOrientation(LinearLayout.VERTICAL);
        btn.setGravity(Gravity.CENTER);
        btn.setClickable(true);
        btn.setFocusable(true);
        int radius = Math.round(screenH * 0.028f);
        btn.setBackgroundDrawable(UiStyle.makeRailBtnBg(highlighted, accentColor, radius));
        btn.setPadding(2, pad / 2, 2, pad / 2);
        return btn;
    }

    private TextView makeRailLabel(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(UiStyle.COLOR_TEXT_MAIN);
        FontCache.applyBold(tv);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(11.5f, railW * 0.132f));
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

        if (cardPhotoView != null) {
            cardPhotoView.setBitmap(currentBgMode == Prefs.BG_MODE_BLACK ? null : bgBitmap);
        }

        if (bgImageView != null && bgScrimView != null) {
            if (currentBgMode == Prefs.BG_MODE_BLACK) {
                bgImageView.setImageBitmap(null);
                bgImageView.setVisibility(View.GONE);
                bgScrimView.setVisibility(View.GONE);
            } else {
                bgImageView.setImageBitmap(bgBitmap);
                bgImageView.setVisibility(bgBitmap != null ? View.VISIBLE : View.GONE);
            }
        }

        if (oldBmp != null && oldBmp != bgBitmap && !oldBmp.isRecycled()) {
            oldBmp.recycle();
        }

        applyNightModeAndScrim();
    }

    private boolean isNightTimeNow() {
        Calendar cal = Calendar.getInstance();
        int mins = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE);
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
                    scrimColor = night ? 0x5C000000 : 0x10000000;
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
        appDrawerOverlay.setBackgroundColor(UiStyle.COLOR_OVERLAY_BG);
        appDrawerOverlay.setVisibility(View.GONE);
        appDrawerOverlay.setClickable(true);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(gap, gap, gap, gap);
        appDrawerOverlay.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout hdr = new LinearLayout(this);
        hdr.setOrientation(LinearLayout.HORIZONTAL);
        hdr.setGravity(Gravity.CENTER_VERTICAL);
        int hdrH = Math.max(54, Math.round(screenH * 0.130f));

        TextView title = new TextView(this);
        title.setText("แอปทั้งหมด");
        title.setTextColor(UiStyle.COLOR_TEXT_MAIN);
        FontCache.applyBold(title);
        title.setTextSize(TypedValue.COMPLEX_UNIT_PX, hdrH * 0.40f);
        hdr.addView(title, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView eqBtn = makeOverlayBtn("EQ", 0xFF0E7490, 0xFF0891B2, 0xFF67E8F9, hdrH);
        eqBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                hideAppDrawer();
                AppLoader.launchEq(MainActivity.this);
            }
        });
        LinearLayout.LayoutParams eqLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, Math.round(hdrH * 0.78f));
        eqLp.rightMargin = gap;
        hdr.addView(eqBtn, eqLp);

        TextView settingsBtn = makeOverlayBtn("ตั้งค่า", 0xFF1D4ED8, 0xFF2563EB, 0xFF93C5FD, hdrH);
        settingsBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                hideAppDrawer();
                openSettings();
            }
        });
        LinearLayout.LayoutParams setLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, Math.round(hdrH * 0.78f));
        setLp.rightMargin = gap;
        hdr.addView(settingsBtn, setLp);

        TextView closeBtn = makeOverlayBtn("ปิด", 0xFF1E293B, 0xFF334155, 0xFF64748B, hdrH);
        closeBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                hideAppDrawer();
            }
        });
        hdr.addView(closeBtn, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, Math.round(hdrH * 0.78f)));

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

    private void showAppDrawer() {
        hideAllOverlays();
        appDrawerGridContainer.removeAllViews();
        final List<AppLoader.AppItem> apps = AppLoader.loadInstalledApps(this, true);
        final int cols = 4;
        int cellH = Math.max(96, Math.round(screenH * 0.27f));
        int iconSz = Math.round(cellH * 0.46f);
        int radius = Math.round(screenH * 0.028f);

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
            tile.setBackgroundDrawable(UiStyle.makeOverlayCard(false, ACCENT_SKY, radius));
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
            tv.setTextColor(UiStyle.COLOR_TEXT_MAIN);
            FontCache.applyMedium(tv);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(13f, cellH * 0.135f));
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
        wifiConnected = connected;

        if (wifiIconView != null) {
            wifiIconView.setIconColor(currentGridMode == Prefs.GRID_MODE_SPORT || currentGridMode == Prefs.GRID_MODE_CARPLAY
                    ? currentAccentColor : ACCENT_SKY);
            wifiIconView.setWifiConnected(connected);
        }
        if (wifiLabelText != null) {
            wifiLabelText.setText("Wi-Fi");
            int activeColor = (currentGridMode == Prefs.GRID_MODE_SPORT || currentGridMode == Prefs.GRID_MODE_CARPLAY)
                    ? 0xFFFFFFFF : ACCENT_SKY;
            wifiLabelText.setTextColor(connected ? activeColor : UiStyle.COLOR_TEXT_MUTED);
        }
        if (wifiSubText != null) {
            wifiSubText.setText(connected ? "เชื่อมต่ออยู่" : "ไม่ได้ต่อ");
            wifiSubText.setTextColor(connected ? currentAccentColor : 0xFF94A3B8);
        }
        if (wifiRailBtn != null) {
            int railAccent = (currentGridMode == Prefs.GRID_MODE_CARPLAY) ? currentAccentColor : ACCENT_SKY;
            wifiRailBtn.setBackgroundDrawable(UiStyle.makeRailBtnBg(connected, railAccent, Math.round(screenH * 0.028f)));
        }
    }

    private void updateClock() {
        Calendar cal = Calendar.getInstance();
        int h = cal.get(Calendar.HOUR_OF_DAY);
        int m = cal.get(Calendar.MINUTE);
        String hh = (h < 10 ? "0" : "") + h;
        String mm = (m < 10 ? "0" : "") + m;
        String timeStr = hh + ":" + mm;

        int dow = cal.get(Calendar.DAY_OF_WEEK);
        int day = cal.get(Calendar.DAY_OF_MONTH);
        int mon = cal.get(Calendar.MONTH);
        String dayShort = (dow >= 1 && dow <= 7) ? THAI_DAYS_SHORT[dow] : "";
        String monShort = (mon >= 0 && mon <= 11) ? THAI_MONTHS_SHORT[mon] : "";
        String dayFull = (dow >= 1 && dow <= 7) ? THAI_DAYS_FULL[dow] : "";
        String monFull = (mon >= 0 && mon <= 11) ? THAI_MONTHS_FULL[mon] : "";

        if (clockText != null) {
            clockText.setText(timeStr);
        }
        if (dateText != null) {
            dateText.setText(dayShort + " " + day + " " + monShort);
        }
        if (sleepClockText != null) {
            sleepClockText.setText(timeStr);
        }
        if (sleepDateText != null) {
            sleepDateText.setText(dayFull + "ที่ " + day + " " + monFull);
        }

        boolean nowNight = currentAutoNight && isNightTimeNow();
        if (nowNight != currentNightActive) {
            applyNightModeAndScrim();
        }
        if (isSleeping) {
            updateSleepTelemetry();
        }
    }

    private void setSleepMode(boolean sleep) {
        isSleeping = sleep;
        if (sleep) {
            sleepPitchBlack = !Prefs.isNightClockSleep(this);
            updateClock();
            updateSleepTelemetry();
            sleepOverlay.setVisibility(View.VISIBLE);
            applySleepVisuals();
        } else {
            sleepOverlay.setVisibility(View.GONE);
            try {
                WindowManager.LayoutParams lp = getWindow().getAttributes();
                boolean night = currentAutoNight && isNightTimeNow();
                lp.screenBrightness = night ? 0.40f : WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE;
                getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                getWindow().setAttributes(lp);
            } catch (Throwable ignored) {
            }
        }
        applyImmersiveMode();
    }
}

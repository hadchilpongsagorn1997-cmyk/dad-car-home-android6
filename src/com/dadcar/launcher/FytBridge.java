package com.dadcar.launcher;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.Binder;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Parcel;
import android.os.RemoteException;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Native FYT/SYU Sofia 3GR Binder IPC bridge via zero-permission com.syu.ms.toolkit service.
 * v1.6: Adds MODULE_RADIO live FM frequency/RDS/seek/step-tuning and MODULE_BT device manager
 * (paired list, discovery, phone name, local name, PIN, connect/reconnect/disconnect).
 */
public final class FytBridge implements ServiceConnection {

    public interface Listener {
        void onFytStateChanged();
        void onFytVolumeChanged(int vol, int maxVol, boolean muted, boolean showOsd);
    }

    public static final class BtDevice {
        public final String mac;
        public final String name;
        public final boolean paired;

        public BtDevice(String mac, String name, boolean paired) {
            this.mac = mac;
            this.name = name;
            this.paired = paired;
        }
    }

    private static final String MS_PKG = "com.syu.ms";
    private static final String BT_PKG = "com.syu.bt";
    private static final String MUSIC_PKG = "com.syu.music";

    private static final String D_TOOLKIT = "com.syu.ipc.IRemoteToolkit";
    private static final String D_MODULE = "com.syu.ipc.IRemoteModule";
    private static final String D_CALLBACK = "com.syu.ipc.IModuleCallback";

    // FYT module IDs
    private static final int MODULE_MAIN = 0;
    private static final int MODULE_RADIO = 1;
    private static final int MODULE_BT = 2;
    private static final int MODULE_SOUND = 4;

    // Main module active source IDs (code 0)
    public static final int SRC_NONE = 0;
    public static final int SRC_RADIO = 1;
    public static final int SRC_BT_PHONE = 2;
    public static final int SRC_BT_MUSIC = 3;
    public static final int SRC_DVD = 4;
    public static final int SRC_AUX = 5;
    public static final int SRC_USB_MUSIC = 8;
    public static final int SRC_ANDROID_APP = 10;

    // Sound module command & update constants (FinalSound)
    private static final int SOUND_C_VOL = 0;
    private static final int SOUND_U_VOL = 2;
    private static final int SOUND_U_MUTE = 3;
    private static final int SOUND_VOL_UP = -1;
    private static final int SOUND_VOL_DOWN = -2;
    private static final int SOUND_VOL_MUTE_SWITCH = -5;
    private static final int[] SOUND_CODES = {SOUND_U_VOL, SOUND_U_MUTE};

    // Radio module constants (FinalRadio)
    private static final int RADIO_C_FREQ_UP = 3;
    private static final int RADIO_C_FREQ_DOWN = 4;
    private static final int RADIO_C_SEEK_UP = 5;
    private static final int RADIO_C_SEEK_DOWN = 6;
    private static final int RADIO_C_BAND = 11;
    private static final int RADIO_BAND_AM = -2;
    private static final int RADIO_BAND_FM = -3;

    private static final int RADIO_U_BAND = 0;
    private static final int RADIO_U_FREQ = 1;
    private static final int RADIO_U_RDS_CHANNEL_TEXT = 14;
    private static final int RADIO_U_EXTRA_FREQ_INFO = 16;
    private static final int RADIO_U_SEARCH_STATE = 22;
    private static final int RADIO_U_PS_TEXT = 26;
    private static final int[] RADIO_CODES = {
            RADIO_U_BAND, RADIO_U_FREQ, RADIO_U_RDS_CHANNEL_TEXT,
            RADIO_U_EXTRA_FREQ_INFO, RADIO_U_SEARCH_STATE, RADIO_U_PS_TEXT
    };

    // BT module update codes (FinalBt)
    private static final int BT_U_TITLE = 0;
    private static final int BT_U_ARTIST = 1;
    private static final int BT_U_PAIR_LIST = 5;
    private static final int BT_U_PHONE_MAC = 6;
    private static final int BT_U_PHONE_NAME = 7;
    private static final int BT_U_PHONE_STATE = 9;
    private static final int BT_U_STATE = 13;
    private static final int BT_U_LOCAL_NAME = 15;
    private static final int BT_U_PIN_CODE = 16;
    private static final int BT_U_SEARCH_LIST = 24;
    private static final int BT_U_A2DP = 34;
    private static final int[] BT_CODES = {
            BT_U_TITLE, BT_U_ARTIST, BT_U_PAIR_LIST, BT_U_PHONE_MAC,
            BT_U_PHONE_NAME, BT_U_PHONE_STATE, BT_U_STATE,
            BT_U_LOCAL_NAME, BT_U_PIN_CODE, BT_U_SEARCH_LIST, BT_U_A2DP
    };

    // BT module commands (FinalBt)
    private static final int BT_C_PREV = 0;
    private static final int BT_C_NEXT = 1;
    private static final int BT_C_PLAY_PAUSE = 2;
    private static final int BT_C_QUERY_PAIR = 5;
    private static final int BT_C_LINK_CUT = 13;
    private static final int BT_C_DISCOVER = 20;
    private static final int BT_C_CONNECT_DEVICE = 24;

    private final Context appCtx;
    private final Listener listener;
    private final Handler ui = new Handler(Looper.getMainLooper());

    private boolean fytPresent = false;
    private boolean bound = false;
    private boolean closed = false;

    private volatile IBinder toolkitBinder;
    private volatile IBinder modMain;
    private volatile IBinder modRadio;
    private volatile IBinder modBt;
    private volatile IBinder modSound;

    private volatile int fytSource = -1;

    // Radio live state
    private volatile int radioBand = 0; // 0/FM or -3=FM, -2/1=AM
    private volatile int radioFreqRaw = 0;
    private volatile int radioFreqKhz = 0;
    private volatile int radioStepKhz = 100;
    private volatile int radioMinKhz = 87500;
    private volatile int radioMaxKhz = 108000;
    private volatile int radioMult = 0; // 0 = unknown, 1 = kHz, 10 = dekahertz
    private volatile String radioRdsText = "";
    private volatile boolean radioSearching = false;
    private int stepTuneTargetKhz = 0;
    private int stepTuneRemaining = 0;

    // BT live state
    private volatile String btTitle = "";
    private volatile String btArtist = "";
    private volatile String btPhoneName = "";
    private volatile String btPhoneMac = "";
    private volatile int btPhoneState = -1;
    private volatile int btPlayState = -1;
    private volatile int btA2dpState = -1;
    private volatile String btLocalName = "";
    private volatile String btPinCode = "";
    private final List<BtDevice> pairedDevices = new ArrayList<BtDevice>();
    private final List<BtDevice> foundDevices = new ArrayList<BtDevice>();

    // Sound live state
    private volatile int mcuVol = -1;
    private volatile int mcuMaxVol = 36;
    private volatile boolean mcuMuted = false;
    private volatile boolean initialVolReceived = false;

    private final Runnable stepTuneRunnable = new Runnable() {
        @Override
        public void run() {
            if (closed || stepTuneTargetKhz <= 0 || stepTuneRemaining <= 0) {
                stepTuneTargetKhz = 0;
                stepTuneRemaining = 0;
                return;
            }
            IBinder mr = modRadio;
            int cur = radioFreqKhz;
            if (mr == null || cur <= 0 || !isRadioFm()) {
                stepTuneTargetKhz = 0;
                stepTuneRemaining = 0;
                return;
            }
            int tol = Math.max(50, radioStepKhz / 2);
            int diff = stepTuneTargetKhz - cur;
            if (Math.abs(diff) <= tol) {
                stepTuneTargetKhz = 0;
                stepTuneRemaining = 0;
                return;
            }
            sendCmd(mr, diff > 0 ? RADIO_C_FREQ_UP : RADIO_C_FREQ_DOWN, null, null);
            stepTuneRemaining--;
            if (stepTuneRemaining > 0) {
                ui.postDelayed(this, 55L);
            } else {
                stepTuneTargetKhz = 0;
            }
        }
    };

    private final IBinder.DeathRecipient deathRecipient = new IBinder.DeathRecipient() {
        @Override
        public void binderDied() {
            modMain = null;
            modRadio = null;
            modBt = null;
            modSound = null;
            toolkitBinder = null;
            ui.postDelayed(new Runnable() {
                @Override
                public void run() {
                    if (!closed) {
                        unbindInternal();
                        bindInternal();
                    }
                }
            }, 2500L);
        }
    };

    private final Binder mainCallback = new Binder() {
        @Override
        protected boolean onTransact(int code, Parcel data, Parcel reply, int flags) throws RemoteException {
            if (code == INTERFACE_TRANSACTION) {
                if (reply != null) reply.writeString(D_CALLBACK);
                return true;
            }
            if (code == 1) {
                try {
                    data.enforceInterface(D_CALLBACK);
                    int updateCode = data.readInt();
                    int[] ints = data.createIntArray();
                    if (updateCode == 0 && ints != null && ints.length > 0) {
                        fytSource = ints[0];
                        notifyListener();
                    }
                } catch (Throwable ignored) {
                }
                return true;
            }
            return super.onTransact(code, data, reply, flags);
        }
    };

    private final Binder radioCallback = new Binder() {
        @Override
        protected boolean onTransact(int code, Parcel data, Parcel reply, int flags) throws RemoteException {
            if (code == INTERFACE_TRANSACTION) {
                if (reply != null) reply.writeString(D_CALLBACK);
                return true;
            }
            if (code == 1) {
                try {
                    data.enforceInterface(D_CALLBACK);
                    int updateCode = data.readInt();
                    int[] ints = data.createIntArray();
                    data.createFloatArray();
                    String[] strs = data.createStringArray();
                    onRadioUpdate(updateCode, ints, strs);
                } catch (Throwable ignored) {
                }
                return true;
            }
            return super.onTransact(code, data, reply, flags);
        }
    };

    private final Binder btCallback = new Binder() {
        @Override
        protected boolean onTransact(int code, Parcel data, Parcel reply, int flags) throws RemoteException {
            if (code == INTERFACE_TRANSACTION) {
                if (reply != null) reply.writeString(D_CALLBACK);
                return true;
            }
            if (code == 1) {
                try {
                    data.enforceInterface(D_CALLBACK);
                    int updateCode = data.readInt();
                    int[] ints = data.createIntArray();
                    data.createFloatArray();
                    String[] strs = data.createStringArray();
                    onBtUpdate(updateCode, ints, strs);
                } catch (Throwable ignored) {
                }
                return true;
            }
            return super.onTransact(code, data, reply, flags);
        }
    };

    private final Binder soundCallback = new Binder() {
        @Override
        protected boolean onTransact(int code, Parcel data, Parcel reply, int flags) throws RemoteException {
            if (code == INTERFACE_TRANSACTION) {
                if (reply != null) reply.writeString(D_CALLBACK);
                return true;
            }
            if (code == 1) {
                try {
                    data.enforceInterface(D_CALLBACK);
                    int updateCode = data.readInt();
                    int[] ints = data.createIntArray();
                    if (ints != null && ints.length > 0) {
                        onSoundUpdate(updateCode, ints[0]);
                    }
                } catch (Throwable ignored) {
                }
                return true;
            }
            return super.onTransact(code, data, reply, flags);
        }
    };

    public FytBridge(Context ctx, Listener listener) {
        this.appCtx = ctx.getApplicationContext();
        this.listener = listener;
        this.fytPresent = AppLoader.isPackageInstalled(this.appCtx, MS_PKG);
    }

    public void start() {
        closed = false;
        if (!fytPresent) return;
        bindInternal();
    }

    private final Runnable btDisconnectFallback = new Runnable() {
        @Override
        public void run() {
            IBinder m = modBt;
            if (!closed && m != null && isBtConnected()) {
                // 2017 FYT Sofia 3GR fallback: 0-arg C_LINK_CUT toggle
                sendCmd(m, BT_C_LINK_CUT, null, null);
            }
        }
    };

    private final Runnable btReconnectFallback = new Runnable() {
        @Override
        public void run() {
            IBinder m = modBt;
            if (!closed && m != null && !isBtConnected() && !isBtLinking()) {
                // 2017 FYT Sofia 3GR fallback: 0-arg C_LINK_CUT toggle
                sendCmd(m, BT_C_LINK_CUT, null, null);
            }
        }
    };

    public void stop() {
        closed = true;
        cancelStepTune();
        ui.removeCallbacks(btDisconnectFallback);
        ui.removeCallbacks(btReconnectFallback);
        ui.removeCallbacksAndMessages(null);
        unbindInternal();
    }

    public boolean isFytPresent() {
        return fytPresent;
    }

    public boolean isConnected() {
        return modSound != null || modMain != null || modBt != null || modRadio != null;
    }

    public int getFytSource() {
        return fytSource;
    }

    public int getMcuVol() {
        return mcuVol;
    }

    public int getMcuMaxVol() {
        return mcuMaxVol;
    }

    public boolean isMcuMuted() {
        return mcuMuted;
    }

    // -------------------------------------------------------------------------
    // Radio Getters & Controls (MODULE_RADIO = 1)
    // -------------------------------------------------------------------------

    public boolean isRadioAvailable() {
        return modRadio != null;
    }

    public boolean isRadioFm() {
        return radioBand != RADIO_BAND_AM && !(radioFreqKhz > 0 && radioFreqKhz < 2000);
    }

    public int getRadioFreqKhz() {
        return radioFreqKhz;
    }

    public String getRadioRdsText() {
        return radioRdsText != null ? radioRdsText : "";
    }

    public boolean isRadioSearching() {
        return radioSearching;
    }

    public String getRadioFreqDisplay() {
        int khz = radioFreqKhz;
        if (khz <= 0) return "";
        if (khz < 2000) {
            return "AM " + khz + " kHz";
        }
        return String.format(Locale.US, "FM %.1f MHz", khz / 1000f);
    }

    public String getRadioShortDisplay() {
        int khz = radioFreqKhz;
        if (khz <= 0) return "วิทยุ FM";
        if (khz < 2000) {
            return "AM " + khz;
        }
        return String.format(Locale.US, "FM %.1f", khz / 1000f);
    }

    public boolean activateRadioSource() {
        IBinder m = modMain;
        if (m == null) return false;
        boolean ok = sendCmd(m, 0, new int[]{SRC_RADIO}, null);
        if (ok) {
            fytSource = SRC_RADIO;
            notifyListener();
        }
        return ok;
    }

    public boolean radioFreqUp() {
        cancelStepTune();
        IBinder m = modRadio;
        return m != null && sendCmd(m, RADIO_C_FREQ_UP, null, null);
    }

    public boolean radioFreqDown() {
        cancelStepTune();
        IBinder m = modRadio;
        return m != null && sendCmd(m, RADIO_C_FREQ_DOWN, null, null);
    }

    public boolean radioSeekUp() {
        cancelStepTune();
        IBinder m = modRadio;
        return m != null && sendCmd(m, RADIO_C_SEEK_UP, null, null);
    }

    public boolean radioSeekDown() {
        cancelStepTune();
        IBinder m = modRadio;
        return m != null && sendCmd(m, RADIO_C_SEEK_DOWN, null, null);
    }

    public boolean radioSwitchBand(boolean fm) {
        cancelStepTune();
        IBinder m = modRadio;
        return m != null && sendCmd(m, RADIO_C_BAND, new int[]{fm ? RADIO_BAND_FM : RADIO_BAND_AM}, null);
    }

    public boolean radioTuneToKhz(int targetKhz) {
        cancelStepTune();
        if (modRadio == null || targetKhz < 76000 || targetKhz > 108500) return false;
        if (!isRadioFm()) {
            radioSwitchBand(true);
        }
        if (radioFreqKhz <= 0) {
            return radioSeekUp();
        }
        stepTuneTargetKhz = targetKhz;
        stepTuneRemaining = 120;
        ui.post(stepTuneRunnable);
        return true;
    }

    private void cancelStepTune() {
        stepTuneTargetKhz = 0;
        stepTuneRemaining = 0;
        ui.removeCallbacks(stepTuneRunnable);
    }

    // -------------------------------------------------------------------------
    // Bluetooth Getters & Controls (MODULE_BT = 2)
    // -------------------------------------------------------------------------

    public String getBtTitle() {
        return btTitle != null ? btTitle : "";
    }

    public String getBtArtist() {
        return btArtist != null ? btArtist : "";
    }

    public String getBtPhoneName() {
        return btPhoneName != null ? btPhoneName : "";
    }

    public String getBtPhoneMac() {
        return btPhoneMac != null ? btPhoneMac : "";
    }

    public int getBtPhoneState() {
        return btPhoneState;
    }

    public String getBtLocalName() {
        return btLocalName != null ? btLocalName : "";
    }

    public String getBtPinCode() {
        return btPinCode != null ? btPinCode : "";
    }

    public boolean isBtConnected() {
        if (btPhoneState >= 0) {
            return btPhoneState >= 2 && btPhoneState <= 5;
        }
        return btA2dpState == 2;
    }

    public boolean isBtLinking() {
        return btPhoneState == 1;
    }

    public List<BtDevice> getBtDevicesSnapshot() {
        List<BtDevice> out = new ArrayList<BtDevice>();
        synchronized (pairedDevices) {
            out.addAll(pairedDevices);
        }
        synchronized (foundDevices) {
            for (int i = 0; i < foundDevices.size(); i++) {
                BtDevice d = foundDevices.get(i);
                if (!containsMac(out, d.mac)) {
                    out.add(d);
                }
            }
        }
        return out;
    }

    public boolean btQueryPairList() {
        IBinder m = modBt;
        if (m == null) return false;
        synchronized (pairedDevices) {
            pairedDevices.clear();
        }
        return sendCmd(m, BT_C_QUERY_PAIR, new int[]{0}, null);
    }

    public boolean btStartDiscovery() {
        IBinder m = modBt;
        if (m == null) return false;
        synchronized (foundDevices) {
            foundDevices.clear();
        }
        notifyListener();
        return sendCmd(m, BT_C_DISCOVER, new int[]{1}, null);
    }

    public boolean btStopDiscovery() {
        IBinder m = modBt;
        return m != null && sendCmd(m, BT_C_DISCOVER, new int[]{0}, null);
    }

    public boolean btConnectDevice(String mac) {
        IBinder m = modBt;
        String clean = compactMac(mac);
        if (m == null || clean == null) return false;
        return sendCmd(m, BT_C_CONNECT_DEVICE, null, new String[]{clean});
    }

    public boolean btReconnect() {
        IBinder m = modBt;
        if (m == null) return false;
        ui.removeCallbacks(btDisconnectFallback);
        ui.removeCallbacks(btReconnectFallback);
        boolean ok = sendCmd(m, BT_C_LINK_CUT, new int[]{0}, null);
        if (ok) {
            ui.postDelayed(btReconnectFallback, 700L);
        }
        return ok;
    }

    public boolean btDisconnect() {
        IBinder m = modBt;
        if (m == null) return false;
        ui.removeCallbacks(btReconnectFallback);
        ui.removeCallbacks(btDisconnectFallback);
        boolean ok = sendCmd(m, BT_C_LINK_CUT, new int[]{1}, null);
        if (ok) {
            ui.postDelayed(btDisconnectFallback, 700L);
        }
        return ok;
    }

    // -------------------------------------------------------------------------
    // Sound & Source Switching
    // -------------------------------------------------------------------------

    /** Adjusts the real hardware MCU amplifier volume via MODULE_SOUND (C_VOL=0, -1=UP, -2=DOWN). */
    public boolean adjustMcuVolume(boolean up) {
        IBinder m = modSound;
        if (m == null) return false;
        return sendCmd(m, SOUND_C_VOL, new int[]{up ? SOUND_VOL_UP : SOUND_VOL_DOWN}, null);
    }

    /** Toggles hardware MCU mute via MODULE_SOUND (C_VOL=0, -5=VOL_MUTE_SWITCH). */
    public boolean toggleMcuMute() {
        IBinder m = modSound;
        if (m == null) return false;
        return sendCmd(m, SOUND_C_VOL, new int[]{SOUND_VOL_MUTE_SWITCH}, null);
    }

    /** Switches MCU active audio source straight to Bluetooth Music (3) without leaving home screen. */
    public boolean activateBtMusicSource() {
        IBinder m = modMain;
        if (m == null) return false;
        boolean ok = sendCmd(m, 0, new int[]{SRC_BT_MUSIC}, null);
        if (ok) {
            fytSource = SRC_BT_MUSIC;
            notifyListener();
        }
        return ok;
    }

    /** Switches MCU active audio source to Android third-party audio (10) for built-in USB player. */
    public boolean activateAndroidAudioSource() {
        IBinder m = modMain;
        if (m == null) return false;
        boolean ok = sendCmd(m, 0, new int[]{SRC_ANDROID_APP}, null);
        if (ok) {
            fytSource = SRC_ANDROID_APP;
            notifyListener();
        }
        return ok;
    }

    public boolean controlBtMusic(int dir) {
        boolean sent = false;
        IBinder m = modBt;
        if (m != null) {
            int cmdCode = (dir < 0) ? BT_C_PREV : (dir > 0 ? BT_C_NEXT : BT_C_PLAY_PAUSE);
            sent = sendCmd(m, cmdCode, null, null);
        }
        if (!sent) {
            sent = startBtWidgetService(dir);
        }
        return sent;
    }

    public boolean startBtWidgetService(int dir) {
        try {
            String action = (dir > 0) ? "com.syu.bt.byav.widgetNext"
                    : (dir < 0 ? "com.syu.bt.byav.widgetPrev" : "com.syu.bt.byav.widgetPlayPause");
            String cls = (dir > 0) ? "com.syu.broadcast.BtavNextService"
                    : (dir < 0 ? "com.syu.broadcast.BtavPrevService" : "com.syu.broadcast.BtavPlayPauseService");
            Intent i = new Intent(action);
            i.setClassName(BT_PKG, cls);
            return appCtx.startService(i) != null;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public boolean controlUsbMusic(int dir) {
        try {
            String action = (dir > 0) ? "com.syu.music.next"
                    : (dir < 0 ? "com.syu.music.prev" : "com.syu.music.playpause");
            String pkg = Prefs.getEffectivePackage(appCtx, Prefs.KEY_PKG_USB_MUSIC, Prefs.MUSIC_CANDIDATES);
            if (pkg.isEmpty()) pkg = MUSIC_PKG;
            Intent i = new Intent(action);
            i.setPackage(pkg);
            return appCtx.startService(i) != null;
        } catch (Throwable ignored) {
            return false;
        }
    }

    // -------------------------------------------------------------------------
    // Service Binding & Raw Binder Transactions
    // -------------------------------------------------------------------------

    private void bindInternal() {
        if (bound) return;
        boolean ok = false;
        try {
            Intent i = new Intent("com.syu.ms.toolkit");
            i.setPackage(MS_PKG);
            ok = appCtx.bindService(i, this, Context.BIND_AUTO_CREATE);
        } catch (Throwable ignored) {
        }
        if (!ok) {
            try {
                Intent e = new Intent();
                e.setComponent(new ComponentName(MS_PKG, "app.ToolkitService"));
                ok = appCtx.bindService(e, this, Context.BIND_AUTO_CREATE);
            } catch (Throwable ignored) {
            }
        }
        bound = ok;
    }

    private void unbindInternal() {
        IBinder mm = modMain;
        IBinder mr = modRadio;
        IBinder mb = modBt;
        IBinder ms = modSound;
        IBinder tk = toolkitBinder;
        modMain = null;
        modRadio = null;
        modBt = null;
        modSound = null;
        toolkitBinder = null;

        if (mm != null) {
            sendRegister(mm, mainCallback, 4, 0, false);
        }
        if (mr != null) {
            for (int i = 0; i < RADIO_CODES.length; i++) {
                sendRegister(mr, radioCallback, 4, RADIO_CODES[i], false);
            }
        }
        if (mb != null) {
            for (int i = 0; i < BT_CODES.length; i++) {
                sendRegister(mb, btCallback, 4, BT_CODES[i], false);
            }
        }
        if (ms != null) {
            for (int i = 0; i < SOUND_CODES.length; i++) {
                sendRegister(ms, soundCallback, 4, SOUND_CODES[i], false);
            }
        }
        if (tk != null) {
            try {
                tk.unlinkToDeath(deathRecipient, 0);
            } catch (Throwable ignored) {
            }
        }
        if (bound) {
            try {
                appCtx.unbindService(this);
            } catch (Throwable ignored) {
            }
            bound = false;
        }
    }

    @Override
    public void onServiceConnected(ComponentName name, IBinder service) {
        if (closed || service == null) return;
        toolkitBinder = service;
        initialVolReceived = false;
        try {
            service.linkToDeath(deathRecipient, 0);
        } catch (Throwable ignored) {
        }

        modMain = getRemoteModule(service, MODULE_MAIN);
        modRadio = getRemoteModule(service, MODULE_RADIO);
        modBt = getRemoteModule(service, MODULE_BT);
        modSound = getRemoteModule(service, MODULE_SOUND);

        if (modMain != null) {
            sendRegister(modMain, mainCallback, 3, 0, true);
        }
        if (modRadio != null) {
            for (int i = 0; i < RADIO_CODES.length; i++) {
                sendRegister(modRadio, radioCallback, 3, RADIO_CODES[i], true);
            }
        }
        if (modBt != null) {
            for (int i = 0; i < BT_CODES.length; i++) {
                sendRegister(modBt, btCallback, 3, BT_CODES[i], true);
            }
        }
        if (modSound != null) {
            for (int i = 0; i < SOUND_CODES.length; i++) {
                sendRegister(modSound, soundCallback, 3, SOUND_CODES[i], true);
            }
        }
        notifyListener();
    }

    @Override
    public void onServiceDisconnected(ComponentName name) {
        modMain = null;
        modRadio = null;
        modBt = null;
        modSound = null;
        toolkitBinder = null;
        notifyListener();
    }

    private static IBinder getRemoteModule(IBinder toolkit, int moduleId) {
        Parcel d = Parcel.obtain();
        Parcel r = Parcel.obtain();
        try {
            d.writeInterfaceToken(D_TOOLKIT);
            d.writeInt(moduleId);
            toolkit.transact(1, d, r, 0);
            r.readException();
            return r.readStrongBinder();
        } catch (Throwable ignored) {
            return null;
        } finally {
            d.recycle();
            r.recycle();
        }
    }

    private static boolean sendCmd(IBinder module, int cmdCode, int[] ints, String[] strs) {
        Parcel d = Parcel.obtain();
        try {
            d.writeInterfaceToken(D_MODULE);
            d.writeInt(cmdCode);
            d.writeIntArray(ints);
            d.writeFloatArray(null);
            d.writeStringArray(strs);
            module.transact(1, d, null, IBinder.FLAG_ONEWAY);
            return true;
        } catch (Throwable ignored) {
            return false;
        } finally {
            d.recycle();
        }
    }

    private static void sendRegister(IBinder module, IBinder cb, int tx, int code, boolean getNow) {
        Parcel d = Parcel.obtain();
        try {
            d.writeInterfaceToken(D_MODULE);
            d.writeStrongBinder(cb);
            d.writeInt(code);
            if (tx == 3) {
                d.writeInt(getNow ? 1 : 0);
            }
            module.transact(tx, d, null, IBinder.FLAG_ONEWAY);
        } catch (Throwable ignored) {
        } finally {
            d.recycle();
        }
    }

    // -------------------------------------------------------------------------
    // Update Decoders
    // -------------------------------------------------------------------------

    private void onRadioUpdate(int code, int[] ints, String[] strs) {
        int v = (ints != null && ints.length > 0) ? ints[0] : Integer.MIN_VALUE;
        String s = (strs != null && strs.length > 0 && strs[0] != null) ? strs[0].trim() : null;

        switch (code) {
            case RADIO_U_BAND:
                if (v != Integer.MIN_VALUE) {
                    radioBand = v;
                }
                break;
            case RADIO_U_EXTRA_FREQ_INFO:
                if (ints != null && ints.length >= 3) {
                    int minRaw = ints[0];
                    int maxRaw = ints[1];
                    int stepRaw = ints[2];
                    int mult;
                    if (maxRaw >= 50000) {
                        mult = 1;
                    } else if (maxRaw >= 2000) {
                        mult = 10;
                    } else {
                        mult = 1;
                    }
                    radioMult = mult;
                    radioMinKhz = minRaw * mult;
                    radioMaxKhz = maxRaw * mult;
                    if (stepRaw > 0) {
                        radioStepKhz = stepRaw * mult;
                    }
                    if (radioFreqRaw > 0) {
                        radioFreqKhz = normalizeRadioFreq(radioFreqRaw);
                    }
                }
                break;
            case RADIO_U_FREQ:
                if (v > 0) {
                    radioFreqRaw = v;
                    radioFreqKhz = normalizeRadioFreq(v);
                }
                break;
            case RADIO_U_RDS_CHANNEL_TEXT:
            case RADIO_U_PS_TEXT:
                if (s != null) {
                    radioRdsText = s;
                }
                break;
            case RADIO_U_SEARCH_STATE:
                if (v != Integer.MIN_VALUE) {
                    radioSearching = (v != 0);
                }
                break;
            default:
                return;
        }
        notifyListener();
    }

    private int normalizeRadioFreq(int raw) {
        if (radioMult > 0 && raw < 50000 && radioMaxKhz >= 50000) {
            return raw * radioMult;
        }
        if (raw >= 50000) return raw;
        if (raw >= 6000 && raw <= 12000) return raw * 10;
        return raw;
    }

    private void onBtUpdate(int code, int[] ints, String[] strs) {
        String s = (strs != null && strs.length > 0 && strs[0] != null) ? strs[0].trim() : null;
        int v = (ints != null && ints.length > 0) ? ints[0] : Integer.MIN_VALUE;

        switch (code) {
            case BT_U_TITLE:
                if (s != null) btTitle = s;
                break;
            case BT_U_ARTIST:
                if (s != null) btArtist = s;
                break;
            case BT_U_PHONE_MAC:
                if (s != null) btPhoneMac = s;
                break;
            case BT_U_PHONE_NAME:
                if (s != null) btPhoneName = s;
                break;
            case BT_U_PHONE_STATE:
                if (v != Integer.MIN_VALUE) {
                    btPhoneState = v;
                    if (v == 0) {
                        btPhoneName = "";
                        btPhoneMac = "";
                        btTitle = "";
                        btArtist = "";
                        btPlayState = 0;
                        btA2dpState = 0;
                    }
                }
                break;
            case BT_U_LOCAL_NAME:
                if (s != null) btLocalName = s;
                break;
            case BT_U_PIN_CODE:
                if (s != null) btPinCode = s;
                break;
            case BT_U_PAIR_LIST:
                recordBtDevice(pairedDevices, strs, true);
                break;
            case BT_U_SEARCH_LIST:
                recordBtDevice(foundDevices, strs, false);
                break;
            case BT_U_STATE:
                if (v != Integer.MIN_VALUE) btPlayState = v;
                break;
            case BT_U_A2DP:
                if (v != Integer.MIN_VALUE) {
                    btA2dpState = v;
                    if (v == 0) {
                        btTitle = "";
                        btArtist = "";
                        btPlayState = 0;
                    }
                }
                break;
            default:
                return;
        }
        notifyListener();
    }

    private static void recordBtDevice(List<BtDevice> list, String[] strs, boolean paired) {
        if (strs == null || strs.length < 2) return;
        String mac = compactMac(strs[0]);
        String name = (strs[1] != null) ? strs[1].trim() : "";
        if (mac == null || name.isEmpty()) return;
        synchronized (list) {
            for (int i = 0; i < list.size(); i++) {
                if (mac.equals(list.get(i).mac)) {
                    list.set(i, new BtDevice(mac, name, paired));
                    return;
                }
            }
            list.add(new BtDevice(mac, name, paired));
        }
    }

    private static boolean containsMac(List<BtDevice> list, String mac) {
        if (mac == null) return false;
        for (int i = 0; i < list.size(); i++) {
            if (mac.equals(list.get(i).mac)) return true;
        }
        return false;
    }

    public static String compactMac(String raw) {
        if (raw == null) return null;
        String cleaned = raw.trim().replace(":", "").replace("-", "").toUpperCase(Locale.US);
        if (cleaned.length() != 12) return null;
        for (int i = 0; i < 12; i++) {
            char c = cleaned.charAt(i);
            boolean hex = (c >= '0' && c <= '9') || (c >= 'A' && c <= 'F');
            if (!hex) return null;
        }
        return cleaned;
    }

    private void onSoundUpdate(int code, int val) {
        boolean showOsd = initialVolReceived;
        if (code == SOUND_U_VOL) {
            if (val >= 0 && val <= 100) {
                if (val > mcuMaxVol) {
                    mcuMaxVol = val;
                }
                boolean changed = (val != mcuVol);
                mcuVol = val;
                initialVolReceived = true;
                notifyVolume(mcuVol, mcuMaxVol, mcuMuted, showOsd && changed);
            }
        } else if (code == SOUND_U_MUTE) {
            boolean muted = (val != 0);
            boolean changed = (muted != mcuMuted);
            mcuMuted = muted;
            notifyVolume(mcuVol, mcuMaxVol, mcuMuted, showOsd && changed);
        }
    }

    private void notifyListener() {
        if (closed || listener == null) return;
        ui.post(new Runnable() {
            @Override
            public void run() {
                if (!closed && listener != null) {
                    listener.onFytStateChanged();
                }
            }
        });
    }

    private void notifyVolume(final int vol, final int maxVol, final boolean muted, final boolean showOsd) {
        if (closed || listener == null) return;
        ui.post(new Runnable() {
            @Override
            public void run() {
                if (!closed && listener != null) {
                    listener.onFytVolumeChanged(vol, maxVol, muted, showOsd);
                }
            }
        });
    }
}

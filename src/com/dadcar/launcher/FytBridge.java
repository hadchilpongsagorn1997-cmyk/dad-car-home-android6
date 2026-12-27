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

/**
 * Native FYT/SYU Sofia 3GR Binder IPC bridge via zero-permission com.syu.ms.toolkit service.
 * Drives REAL MCU amplifier volume + live U_VOL/U_MUTE readback, Bluetooth Music playback & metadata,
 * active source switching (BT / Android), and stock com.syu.music USB fallback controls.
 */
public final class FytBridge implements ServiceConnection {

    public interface Listener {
        void onFytStateChanged();
        void onFytVolumeChanged(int vol, int maxVol, boolean muted, boolean showOsd);
    }

    private static final String MS_PKG = "com.syu.ms";
    private static final String BT_PKG = "com.syu.bt";
    private static final String MUSIC_PKG = "com.syu.music";

    private static final String D_TOOLKIT = "com.syu.ipc.IRemoteToolkit";
    private static final String D_MODULE = "com.syu.ipc.IRemoteModule";
    private static final String D_CALLBACK = "com.syu.ipc.IModuleCallback";

    // FYT module IDs
    private static final int MODULE_MAIN = 0;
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

    // BT module update codes
    private static final int BT_U_TITLE = 0;
    private static final int BT_U_ARTIST = 1;
    private static final int BT_U_STATE = 13;
    private static final int BT_U_A2DP = 34;
    private static final int[] BT_CODES = {BT_U_TITLE, BT_U_ARTIST, BT_U_STATE, BT_U_A2DP};

    // BT module commands (cmdCode, no args)
    private static final int BT_C_PREV = 0;
    private static final int BT_C_NEXT = 1;
    private static final int BT_C_PLAY_PAUSE = 2;

    private final Context appCtx;
    private final Listener listener;
    private final Handler ui = new Handler(Looper.getMainLooper());

    private boolean fytPresent = false;
    private boolean bound = false;
    private boolean closed = false;

    private volatile IBinder toolkitBinder;
    private volatile IBinder modMain;
    private volatile IBinder modBt;
    private volatile IBinder modSound;

    private volatile int fytSource = -1;
    private volatile String btTitle = "";
    private volatile String btArtist = "";
    private volatile int btPlayState = -1;
    private volatile int btA2dpState = -1;

    private volatile int mcuVol = -1;
    private volatile int mcuMaxVol = 36;
    private volatile boolean mcuMuted = false;
    private volatile boolean initialVolReceived = false;

    private final IBinder.DeathRecipient deathRecipient = new IBinder.DeathRecipient() {
        @Override
        public void binderDied() {
            modMain = null;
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

    public void stop() {
        closed = true;
        ui.removeCallbacksAndMessages(null);
        unbindInternal();
    }

    public boolean isFytPresent() {
        return fytPresent;
    }

    public boolean isConnected() {
        return modSound != null || modMain != null || modBt != null;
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

    public String getBtTitle() {
        return btTitle != null ? btTitle : "";
    }

    public String getBtArtist() {
        return btArtist != null ? btArtist : "";
    }

    public boolean isBtConnected() {
        return btA2dpState == 2 || (btTitle != null && !btTitle.isEmpty() && btA2dpState != 0);
    }

    /** Adjusts the real hardware MCU amplifier volume via MODULE_SOUND (C_VOL=0, -1=UP, -2=DOWN). */
    public boolean adjustMcuVolume(boolean up) {
        IBinder m = modSound;
        if (m == null) return false;
        return sendCmd(m, SOUND_C_VOL, new int[]{up ? SOUND_VOL_UP : SOUND_VOL_DOWN});
    }

    /** Toggles hardware MCU mute via MODULE_SOUND (C_VOL=0, -5=VOL_MUTE_SWITCH). */
    public boolean toggleMcuMute() {
        IBinder m = modSound;
        if (m == null) return false;
        return sendCmd(m, SOUND_C_VOL, new int[]{SOUND_VOL_MUTE_SWITCH});
    }

    /** Switches MCU active audio source straight to Bluetooth Music (3) without leaving home screen. */
    public boolean activateBtMusicSource() {
        IBinder m = modMain;
        if (m == null) return false;
        boolean ok = sendCmd(m, 0, new int[]{SRC_BT_MUSIC});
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
        boolean ok = sendCmd(m, 0, new int[]{SRC_ANDROID_APP});
        if (ok) {
            fytSource = SRC_ANDROID_APP;
            notifyListener();
        }
        return ok;
    }

    /**
     * Controls Bluetooth music playback: dir < 0 = prev, dir > 0 = next, dir == 0 = play/pause.
     * Uses MODULE_BT IPC command first, falling back to com.syu.bt widget services.
     */
    public boolean controlBtMusic(int dir) {
        boolean sent = false;
        IBinder m = modBt;
        if (m != null) {
            int cmdCode = (dir < 0) ? BT_C_PREV : (dir > 0 ? BT_C_NEXT : BT_C_PLAY_PAUSE);
            sent = sendCmd(m, cmdCode, null);
        }
        if (!sent) {
            sent = startBtWidgetService(dir);
        }
        return sent;
    }

    /** Starts com.syu.bt's built-in widget service for prev / play-pause / next. */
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

    /** Controls stock com.syu.music USB player via its official service actions. */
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
        IBinder mb = modBt;
        IBinder ms = modSound;
        IBinder tk = toolkitBinder;
        modMain = null;
        modBt = null;
        modSound = null;
        toolkitBinder = null;

        if (mm != null) {
            sendRegister(mm, mainCallback, 4, 0, false);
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
        modBt = getRemoteModule(service, MODULE_BT);
        modSound = getRemoteModule(service, MODULE_SOUND);

        if (modMain != null) {
            sendRegister(modMain, mainCallback, 3, 0, true);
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

    private static boolean sendCmd(IBinder module, int cmdCode, int[] ints) {
        Parcel d = Parcel.obtain();
        try {
            d.writeInterfaceToken(D_MODULE);
            d.writeInt(cmdCode);
            d.writeIntArray(ints);
            d.writeFloatArray(null);
            d.writeStringArray(null);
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

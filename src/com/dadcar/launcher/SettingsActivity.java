package com.dadcar.launcher;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.StatFs;
import android.text.InputType;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/**
 * Simple, high-contrast Thai Settings page for binding stock head-unit apps
 * (Bluetooth, AUX, USB Music, Radio, Maps, Browser for YouTube) and inspecting RAM/ROM.
 */
public class SettingsActivity extends Activity {

    private static final int COLOR_BG = 0xFF0A0D12;
    private static final int COLOR_ROW = 0xFF181D26;
    private static final int COLOR_ROW_PRESSED = 0xFF283548;
    private static final int COLOR_BORDER = 0xFF334155;
    private static final int COLOR_TEXT = 0xFFFFFFFF;
    private static final int COLOR_SUB = 0xFFB6C2D4;

    private int screenW = 800;
    private int screenH = 480;
    private float baseScale;
    private LinearLayout listContainer;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        DisplayMetrics dm = getResources().getDisplayMetrics();
        screenW = Math.max(dm.widthPixels, 480);
        screenH = Math.max(dm.heightPixels, 320);
        baseScale = Math.min(screenW / 800f, screenH / 480f);
        if (baseScale < 0.7f) baseScale = 0.7f;

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(COLOR_BG);
        int pad = px(14);
        root.setPadding(pad, pad, pad, pad);

        // Top Header
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        int hdrH = px(58);

        TextView title = new TextView(this);
        title.setText("ตั้งค่าหน้าโฮมรถ");
        title.setTextColor(COLOR_TEXT);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextSize(TypedValue.COMPLEX_UNIT_PX, px(26));
        header.addView(title, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView backBtn = new TextView(this);
        backBtn.setText("กลับหน้าหลัก");
        backBtn.setTextColor(Color.WHITE);
        backBtn.setTypeface(Typeface.DEFAULT_BOLD);
        backBtn.setTextSize(TypedValue.COMPLEX_UNIT_PX, px(20));
        backBtn.setGravity(Gravity.CENTER);
        backBtn.setPadding(px(22), 0, px(22), 0);
        backBtn.setClickable(true);
        backBtn.setFocusable(true);
        backBtn.setBackgroundDrawable(makeBtnBg(0xFF1D4ED8, 0xFF2563EB, 0xFF93C5FD, px(12), 2));
        backBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        header.addView(backBtn, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, px(48)));

        root.addView(header, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, hdrH));

        // Scrollable Settings List
        ScrollView scroll = new ScrollView(this);
        listContainer = new LinearLayout(this);
        listContainer.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(listContainer, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout.LayoutParams scrollLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        scrollLp.topMargin = px(10);
        root.addView(scroll, scrollLp);

        setContentView(root);
        rebuildRows();
    }

    private int px(int base800) {
        return Math.max(1, Math.round(base800 * baseScale));
    }

    private void rebuildRows() {
        listContainer.removeAllViews();

        int mode = Prefs.getGridMode(this);
        String modeLabel = (mode == Prefs.GRID_MODE_6)
                ? "6 ปุ่มใหญ่ (3×2): แผนที่ / YouTube / Bluetooth / AUX / เพลง USB / วิทยุ"
                : "4 ปุ่มยักษ์ (2×2): แผนที่ / YouTube / Bluetooth / AUX-เพลง";

        addSectionHeader("รูปแบบหน้าหลัก");
        addRow("โหมดปุ่มหน้าแรก (แตะเพื่อสลับ 4 / 6 ปุ่ม)", modeLabel, 0xFF38BDF8,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        int next = (Prefs.getGridMode(SettingsActivity.this) == Prefs.GRID_MODE_6)
                                ? Prefs.GRID_MODE_4 : Prefs.GRID_MODE_6;
                        Prefs.setGridMode(SettingsActivity.this, next);
                        AppLoader.toast(SettingsActivity.this,
                                next == Prefs.GRID_MODE_6 ? "เปลี่ยนเป็น 6 ปุ่มใหญ่แล้ว" : "เปลี่ยนเป็น 4 ปุ่มยักษ์แล้ว");
                        rebuildRows();
                    }
                });

        addSectionHeader("ผูกแอปให้แต่ละปุ่ม (เลือกจากแอปที่มีในจอ)");
        addBindRow("ปุ่มแผนที่", Prefs.KEY_PKG_MAP, Prefs.MAP_CANDIDATES, 0xFF22C55E, false);
        addBindRow("เบราว์เซอร์สำหรับ YouTube", Prefs.KEY_PKG_BROWSER, Prefs.BROWSER_CANDIDATES, 0xFFEF4444, false);
        addRow("ลิงก์ YouTube ที่จะเปิด", Prefs.getYoutubeUrl(this), 0xFFEF4444,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        showYoutubeUrlDialog();
                    }
                });
        addBindRow("ปุ่ม Bluetooth เดิม", Prefs.KEY_PKG_BT, Prefs.BT_CANDIDATES, 0xFF3B82F6, true);
        addBindRow(mode == Prefs.GRID_MODE_6 ? "ปุ่ม AUX" : "ปุ่ม AUX / เพลง",
                Prefs.KEY_PKG_AUX,
                mode == Prefs.GRID_MODE_6 ? Prefs.AUX_ONLY_CANDIDATES : Prefs.AUX_CANDIDATES,
                0xFFF59E0B, false);
        addBindRow("ปุ่มเพลง USB (โหมด 6 ปุ่ม)", Prefs.KEY_PKG_USB_MUSIC, Prefs.MUSIC_CANDIDATES, 0xFFA855F7, false);
        addBindRow("ปุ่มวิทยุ FM (โหมด 6 ปุ่ม)", Prefs.KEY_PKG_RADIO, Prefs.RADIO_CANDIDATES, 0xFF06B6D4, false);

        addSectionHeader("ระบบและข้อมูลเครื่อง");
        addRow("ตั้ง / สลับหน้าโฮมหลัก (Default Home)",
                "สลับไปมาระหว่างหน้าโฮมนี้กับหน้าโฮมเดิมของจอได้ตลอด", 0xFF38BDF8,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        AppLoader.openHomeSettings(SettingsActivity.this);
                    }
                });
        addRow("เปิดตั้งค่าระบบ Android",
                "เข้าไปดู Wi-Fi, เสียง, แอป, หรือตั้งค่าจออื่นๆ", 0xFF94A3B8,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        AppLoader.openSystemSettings(SettingsActivity.this);
                    }
                });
        addRow("ดูข้อมูลเครื่อง (RAM / พื้นที่ว่าง / ความละเอียด)",
                "เช็กสเปกจริงของจอรถคันนี้", 0xFF22C55E,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        showDeviceInfoDialog();
                    }
                });
    }

    private void addSectionHeader(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(0xFF93C5FD);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_PX, px(16));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = px(12);
        lp.bottomMargin = px(6);
        listContainer.addView(tv, lp);
    }

    private void addBindRow(final String title, final String prefKey,
                            final String[] candidates, int accentColor, final boolean allowSystemBt) {
        String bound = Prefs.getBoundPackage(this, prefKey);
        String desc;
        if ("SYSTEM_BT_SETTINGS".equals(bound)) {
            desc = "ตั้งค่าเป็น: หน้าตั้งค่า Bluetooth ของระบบ";
        } else if (!bound.isEmpty()) {
            String lbl = AppLoader.getAppLabel(this, bound);
            desc = "เลือกเอง: " + lbl + " (" + bound + ")";
        } else {
            String auto = Prefs.getEffectivePackage(this, prefKey, candidates);
            if (!auto.isEmpty()) {
                desc = "อัตโนมัติ: " + AppLoader.getAppLabel(this, auto) + " (" + auto + ")";
            } else {
                desc = "อัตโนมัติ: ยังไม่พบแอป (แตะเพื่อเลือกเอง)";
            }
        }

        addRow(title, desc, accentColor, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showAppPickerDialog(title, prefKey, allowSystemBt);
            }
        });
    }

    private void addRow(String title, String subtitle, int accentColor, View.OnClickListener onClick) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setClickable(true);
        row.setFocusable(true);
        row.setBackgroundDrawable(makeBtnBg(COLOR_ROW, COLOR_ROW_PRESSED, COLOR_BORDER, px(12), 2));
        row.setPadding(px(16), px(12), px(16), px(12));
        row.setOnClickListener(onClick);

        TextView t = new TextView(this);
        t.setText(title);
        t.setTextColor(accentColor);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, px(20));
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        row.addView(t);

        TextView s = new TextView(this);
        s.setText(subtitle);
        s.setTextColor(COLOR_SUB);
        s.setTextSize(TypedValue.COMPLEX_UNIT_PX, px(15));
        s.setSingleLine(true);
        s.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sLp.topMargin = px(3);
        row.addView(s, sLp);

        LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rLp.bottomMargin = px(8);
        listContainer.addView(row, rLp);
    }

    private void showAppPickerDialog(String title, final String prefKey, final boolean allowSystemBt) {
        final List<AppLoader.AppItem> apps = AppLoader.loadInstalledApps(this, false);
        final int extra = allowSystemBt ? 2 : 1;
        final String[] labels = new String[apps.size() + extra];
        final String[] values = new String[apps.size() + extra];

        labels[0] = "อัตโนมัติ (ล้างค่าที่เลือกไว้)";
        values[0] = "";
        int offset = 1;
        if (allowSystemBt) {
            labels[1] = "เปิดหน้าตั้งค่า Bluetooth ของระบบ";
            values[1] = "SYSTEM_BT_SETTINGS";
            offset = 2;
        }
        for (int i = 0; i < apps.size(); i++) {
            AppLoader.AppItem item = apps.get(i);
            labels[i + offset] = item.label + " (" + item.packageName + ")";
            values[i + offset] = item.packageName;
        }

        new AlertDialog.Builder(this)
                .setTitle("เลือกแอปสำหรับ " + title)
                .setItems(labels, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        Prefs.setBoundPackage(SettingsActivity.this, prefKey, values[which]);
                        rebuildRows();
                    }
                })
                .setNegativeButton("ยกเลิก", null)
                .show();
    }

    private void showYoutubeUrlDialog() {
        final EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        input.setText(Prefs.getYoutubeUrl(this));
        input.setTextSize(TypedValue.COMPLEX_UNIT_PX, px(18));
        input.setPadding(px(16), px(12), px(16), px(12));

        new AlertDialog.Builder(this)
                .setTitle("ลิงก์ YouTube ที่จะเปิด")
                .setMessage("ค่าเริ่มต้นคือ https://m.youtube.com")
                .setView(input)
                .setPositiveButton("บันทึก", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        Prefs.setYoutubeUrl(SettingsActivity.this, input.getText().toString());
                        rebuildRows();
                    }
                })
                .setNegativeButton("ยกเลิก", null)
                .show();
    }

    private void showDeviceInfoDialog() {
        StringBuilder sb = new StringBuilder();
        try {
            DisplayMetrics dm = getResources().getDisplayMetrics();
            sb.append("ความละเอียดจอ: ").append(dm.widthPixels).append(" x ").append(dm.heightPixels).append(" px\n");
            sb.append("DPI / Density: ").append(dm.densityDpi).append(" (x").append(dm.density).append(")\n");
            float wDp = dm.widthPixels / Math.max(0.1f, dm.density);
            float hDp = dm.heightPixels / Math.max(0.1f, dm.density);
            sb.append("ขนาดเชิง dp: ").append(Math.round(wDp)).append(" x ").append(Math.round(hDp)).append(" dp\n");
        } catch (Throwable ignored) {
        }

        sb.append("Android: ").append(Build.VERSION.RELEASE)
                .append(" (API ").append(Build.VERSION.SDK_INT).append(")\n");
        sb.append("รุ่นเครื่อง: ").append(Build.MANUFACTURER).append(" ").append(Build.MODEL).append("\n");

        try {
            String[] abis = Build.SUPPORTED_ABIS;
            if (abis != null && abis.length > 0) {
                sb.append("CPU ABI: ");
                for (int i = 0; i < abis.length; i++) {
                    if (i > 0) sb.append(", ");
                    sb.append(abis[i]);
                }
                sb.append("\n");
            }
        } catch (Throwable ignored) {
        }

        try {
            ActivityManager am = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
            if (am != null) {
                ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
                am.getMemoryInfo(mi);
                long totalMb = mi.totalMem / (1024L * 1024L);
                long availMb = mi.availMem / (1024L * 1024L);
                sb.append("RAM ทั้งหมด: ").append(totalMb).append(" MB\n");
                sb.append("RAM ว่าง: ").append(availMb).append(" MB\n");
            }
        } catch (Throwable ignored) {
        }

        try {
            StatFs sf = new StatFs(Environment.getDataDirectory().getPath());
            long availMb = sf.getAvailableBytes() / (1024L * 1024L);
            long totalMb = sf.getTotalBytes() / (1024L * 1024L);
            sb.append("พื้นที่เก็บข้อมูล: ว่าง ").append(availMb).append(" / ").append(totalMb).append(" MB\n");
        } catch (Throwable ignored) {
        }

        new AlertDialog.Builder(this)
                .setTitle("ข้อมูลจอรถ")
                .setMessage(sb.toString().trim())
                .setPositiveButton("ปิด", null)
                .show();
    }

    private static StateListDrawable makeBtnBg(int normalColor, int pressedColor,
                                               int strokeColor, int radiusPx, int strokePx) {
        GradientDrawable normal = new GradientDrawable();
        normal.setColor(normalColor);
        normal.setCornerRadius(radiusPx);
        normal.setStroke(strokePx, strokeColor);

        GradientDrawable pressed = new GradientDrawable();
        pressed.setColor(pressedColor);
        pressed.setCornerRadius(radiusPx);
        pressed.setStroke(strokePx, strokeColor);

        StateListDrawable sld = new StateListDrawable();
        sld.addState(new int[]{android.R.attr.state_pressed}, pressed);
        sld.addState(new int[]{}, normal);
        return sld;
    }
}

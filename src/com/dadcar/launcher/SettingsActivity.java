package com.dadcar.launcher;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.net.Uri;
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

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.List;

/**
 * Simple, high-contrast Thai Settings page (v1.2) for layout/wallpaper selection,
 * Bluetooth music auto-return toggle, app bindings, and inspecting RAM/ROM.
 */
public class SettingsActivity extends Activity {

    private static final int REQ_PICK_BG = 101;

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

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        int hdrH = px(58);

        TextView title = new TextView(this);
        title.setText("ตั้งค่าหน้าโฮมรถ (v1.5)");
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
        String modeLabel;
        if (mode == Prefs.GRID_MODE_6) {
            modeLabel = "6 ปุ่มใหญ่ (3×2): เพิ่มปุ่มแผนที่ และ AUX";
        } else if (mode == Prefs.GRID_MODE_4) {
            modeLabel = "4 ปุ่มยักษ์เต็มจอ (2×2): YouTube / วิทยุ / BT / USB";
        } else {
            modeLabel = "โชว์รูปหลานเต็มหน้า + แถบเพลง + 4 ปุ่มล่าง (แนะนำ)";
        }

        addSectionHeader("รูปแบบและพื้นหลังหน้าจอ");
        addRow("รูปแบบปุ่มหน้าหลัก", modeLabel, 0xFF38BDF8,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        showLayoutModeDialog();
                    }
                });

        int bgMode = Prefs.getBgMode(this);
        String bgLabel;
        if (bgMode == Prefs.BG_MODE_BLACK) {
            bgLabel = "พื้นหลังสีดำล้วน (#000000)";
        } else if (bgMode == Prefs.BG_MODE_CUSTOM) {
            bgLabel = "รูปที่เลือกเองจากเครื่อง / แฟลชไดรฟ์";
        } else {
            bgLabel = "รูปหลาน (ค่าเริ่มต้น)";
        }
        addRow("เปลี่ยนรูปพื้นหลัง", bgLabel, 0xFFF472B6,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        showBackgroundPickerDialog();
                    }
                });

        int dim = Prefs.getBgDim(this);
        String dimLabel;
        if (dim == Prefs.BG_DIM_DARK) {
            dimLabel = "มืดมาก (เหมาะกับขับกลางคืน)";
        } else if (dim == Prefs.BG_DIM_MEDIUM) {
            dimLabel = "มืดนิดหน่อย (สบายตา)";
        } else {
            dimLabel = "สว่างใส (ปกติ)";
        }
        addRow("ความเข้ม/มืดของพื้นหลัง (ขับกลางคืน)", dimLabel, 0xFFFBBF24,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        int next = (Prefs.getBgDim(SettingsActivity.this) + 1) % 3;
                        Prefs.setBgDim(SettingsActivity.this, next);
                        rebuildRows();
                    }
                });

        boolean autoNight = Prefs.isAutoNight(this);
        addRow("โหมดมืดกลางคืนอัตโนมัติ (18:30 - 05:30)",
                autoNight ? "เปิดอยู่: หรี่รูปและลดแสงจออัตโนมัติตอนเย็นถึงเช้ามืด"
                        : "ปิดอยู่: ใช้ความสว่างปกติตลอดเวลา",
                0xFFA78BFA,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        Prefs.setAutoNight(SettingsActivity.this, !Prefs.isAutoNight(SettingsActivity.this));
                        rebuildRows();
                    }
                });

        boolean autoRet = Prefs.isAutoReturnBt(this);
        addRow("เด้งกลับหน้ารูปหลานหลังกด 'เพลง BT' (โหมดสำรอง)",
                autoRet ? "บนจอ FYT จะสลับเสียงทันทีไม่เด้งหน้าฟ้า (เปิดสำรองไว้เผื่อเชื่อม MCU ไม่ติด)"
                        : "ปิดอยู่: กดแล้วค้างอยู่ที่หน้าเพลงบลูทูธหากเชื่อม MCU ไม่ติด",
                0xFF60A5FA,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        Prefs.setAutoReturnBt(SettingsActivity.this, !Prefs.isAutoReturnBt(SettingsActivity.this));
                        rebuildRows();
                    }
                });

        boolean builtinUsb = Prefs.isBuiltinUsbPlayer(this);
        addRow("ตัวเล่นเพลง USB",
                builtinUsb ? "ใช้ตัวเล่นในแอปนี้ (เปิดรายชื่อเพลง ไม่เด้งหน้าฟ้า)"
                        : "เปิดแอปเครื่องเล่นเพลงเดิมของจอ",
                0xFFFBBF24,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        Prefs.setBuiltinUsbPlayer(SettingsActivity.this, !Prefs.isBuiltinUsbPlayer(SettingsActivity.this));
                        rebuildRows();
                    }
                });

        addSectionHeader("ผูกแอปให้แต่ละปุ่ม (เลือกจากแอปที่มีในจอ)");
        addBindRow("ปุ่ม YouTube (แนะนำ NewPipe)", Prefs.KEY_PKG_BROWSER, Prefs.YOUTUBE_APP_CANDIDATES, 0xFFEF4444, false);
        addRow("ลิงก์ YouTube (กรณีเปิดผ่านเบราว์เซอร์)", Prefs.getYoutubeUrl(this), 0xFFEF4444,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        showYoutubeUrlDialog();
                    }
                });
        addBindRow("ปุ่มวิทยุ FM", Prefs.KEY_PKG_RADIO, Prefs.RADIO_CANDIDATES, 0xFF06B6D4, false);
        addBindRow("ปุ่มเพลง BT (แอปบลูทูธเดิม)", Prefs.KEY_PKG_BT, Prefs.BT_CANDIDATES, 0xFF3B82F6, true);
        addBindRow("ปุ่มเพลง USB", Prefs.KEY_PKG_USB_MUSIC, Prefs.MUSIC_CANDIDATES, 0xFFF59E0B, false);
        addBindRow("ปุ่มแผนที่ (โหมด 6 ปุ่ม)", Prefs.KEY_PKG_MAP, Prefs.MAP_CANDIDATES, 0xFF22C55E, false);
        addBindRow("ปุ่ม AUX (โหมด 6 ปุ่ม)", Prefs.KEY_PKG_AUX, Prefs.AUX_ONLY_CANDIDATES, 0xFFA855F7, false);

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

    private void showLayoutModeDialog() {
        final String[] options = {
                "โชว์รูปหลานเต็มหน้า + แถบเพลง + 4 ปุ่มล่าง (แนะนำ)",
                "4 ปุ่มยักษ์เต็มจอ (2×2): YouTube / วิทยุ / BT / USB",
                "6 ปุ่มใหญ่ (3×2): เพิ่มปุ่มแผนที่ และ AUX"
        };
        final int[] modes = {
                Prefs.GRID_MODE_HERO_4,
                Prefs.GRID_MODE_4,
                Prefs.GRID_MODE_6
        };
        new AlertDialog.Builder(this)
                .setTitle("เลือกรูปแบบปุ่มหน้าหลัก")
                .setItems(options, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        Prefs.setGridMode(SettingsActivity.this, modes[which]);
                        rebuildRows();
                    }
                })
                .setNegativeButton("ยกเลิก", null)
                .show();
    }

    private void showBackgroundPickerDialog() {
        final String[] options = {
                "ใช้รูปหลาน (ค่าเริ่มต้น)",
                "เลือกรูปอื่นจากเครื่อง / แฟลชไดรฟ์",
                "พื้นหลังสีดำล้วน (#000000)"
        };
        new AlertDialog.Builder(this)
                .setTitle("เลือกพื้นหลังหน้าจอ")
                .setItems(options, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        if (which == 0) {
                            Prefs.setBgMode(SettingsActivity.this, Prefs.BG_MODE_KIDS);
                            AppLoader.toast(SettingsActivity.this, "ใช้รูปหลานเป็นพื้นหลังแล้ว");
                            rebuildRows();
                        } else if (which == 1) {
                            openImagePicker();
                        } else {
                            Prefs.setBgMode(SettingsActivity.this, Prefs.BG_MODE_BLACK);
                            AppLoader.toast(SettingsActivity.this, "เปลี่ยนเป็นพื้นสีดำแล้ว");
                            rebuildRows();
                        }
                    }
                })
                .setNegativeButton("ยกเลิก", null)
                .show();
    }

    private void openImagePicker() {
        try {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("image/*");
            startActivityForResult(intent, REQ_PICK_BG);
            return;
        } catch (Throwable ignored) {
        }
        try {
            Intent fallback = new Intent(Intent.ACTION_GET_CONTENT);
            fallback.setType("image/*");
            startActivityForResult(fallback, REQ_PICK_BG);
        } catch (Throwable ignored) {
            AppLoader.toast(this, "ไม่พบตัวเลือกรูปภาพในเครื่อง");
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_PICK_BG && resultCode == RESULT_OK && data != null && data.getData() != null) {
            final Uri uri = data.getData();
            new Thread(new Runnable() {
                @Override
                public void run() {
                    final boolean ok = importWallpaperFromUri(uri);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (ok) {
                                Prefs.setBgMode(SettingsActivity.this, Prefs.BG_MODE_CUSTOM);
                                AppLoader.toast(SettingsActivity.this, "เปลี่ยนรูปพื้นหลังแล้ว");
                                rebuildRows();
                            } else {
                                AppLoader.toast(SettingsActivity.this, "อ่านไฟล์รูปไม่สำเร็จ กรุณาลองรูปอื่น");
                            }
                        }
                    });
                }
            }).start();
        }
    }

    private boolean importWallpaperFromUri(Uri uri) {
        InputStream isBounds = null;
        InputStream isDecode = null;
        FileOutputStream fos = null;
        Bitmap decoded = null;
        Bitmap scaled = null;
        try {
            isBounds = getContentResolver().openInputStream(uri);
            if (isBounds == null) return false;
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeStream(isBounds, null, bounds);
            isBounds.close();
            isBounds = null;

            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return false;

            int inSampleSize = 1;
            int maxW = 800;
            int maxH = 480;
            while ((bounds.outHeight / (inSampleSize * 2)) >= maxH
                    && (bounds.outWidth / (inSampleSize * 2)) >= maxW) {
                inSampleSize *= 2;
            }

            isDecode = getContentResolver().openInputStream(uri);
            if (isDecode == null) return false;
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = inSampleSize;
            opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
            decoded = BitmapFactory.decodeStream(isDecode, null, opts);
            isDecode.close();
            isDecode = null;
            if (decoded == null) return false;

            int w = decoded.getWidth();
            int h = decoded.getHeight();
            Bitmap outBmp = decoded;
            if (w > maxW || h > maxH) {
                float scale = Math.max(maxW / (float) w, maxH / (float) h);
                int nw = Math.max(1, Math.round(w * scale));
                int nh = Math.max(1, Math.round(h * scale));
                scaled = Bitmap.createScaledBitmap(decoded, nw, nh, true);
                outBmp = scaled;
            }

            File outFile = Prefs.getCustomBgFile(this);
            File tmpFile = new File(outFile.getParentFile(), "custom_bg.tmp");
            fos = new FileOutputStream(tmpFile);
            boolean compressed = outBmp.compress(Bitmap.CompressFormat.JPEG, 88, fos);
            fos.flush();
            fos.close();
            fos = null;
            if (!compressed) return false;

            if (outFile.exists()) {
                outFile.delete();
            }
            return tmpFile.renameTo(outFile);
        } catch (Throwable ignored) {
            return false;
        } finally {
            try { if (isBounds != null) isBounds.close(); } catch (Throwable ignored) {}
            try { if (isDecode != null) isDecode.close(); } catch (Throwable ignored) {}
            try { if (fos != null) fos.close(); } catch (Throwable ignored) {}
            if (scaled != null && scaled != decoded && !scaled.isRecycled()) scaled.recycle();
            if (decoded != null && !decoded.isRecycled()) decoded.recycle();
        }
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

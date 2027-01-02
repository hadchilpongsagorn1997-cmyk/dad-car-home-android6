package com.dadcar.launcher;

import android.Manifest;
import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.StatFs;
import android.provider.MediaStore;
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
 * Thai Settings page (v1.6.0) styled with bundled Prompt font & frosted-obsidian cards.
 * - GitHub Releases OTA updater ("เช็กอัปเดตผ่าน Wi-Fi").
 * - Toggles for USB auto-resume, Giant Night Clock, GPS speed, Weather, Auto Night.
 * - API 23-safe EXIF auto-rotation + CENTER_CROP 800x480 wallpaper importer.
 * - EQ shortcut & binding row.
 */
public class SettingsActivity extends Activity {

    private static final int REQ_PICK_BG = 101;
    private static final int REQ_LOC_PERM = 102;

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
        root.setBackgroundColor(UiStyle.COLOR_OVERLAY_BG);
        int pad = px(14);
        root.setPadding(pad, pad, pad, pad);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        int hdrH = px(58);

        TextView title = new TextView(this);
        title.setText("ตั้งค่าหน้าโฮมรถ (v1.7.0)");
        title.setTextColor(UiStyle.COLOR_TEXT_MAIN);
        FontCache.applyBold(title);
        title.setTextSize(TypedValue.COMPLEX_UNIT_PX, px(24));
        header.addView(title, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView backBtn = new TextView(this);
        backBtn.setText("กลับหน้าหลัก");
        backBtn.setTextColor(Color.WHITE);
        FontCache.applyBold(backBtn);
        backBtn.setTextSize(TypedValue.COMPLEX_UNIT_PX, px(18));
        backBtn.setGravity(Gravity.CENTER);
        backBtn.setPadding(px(22), 0, px(22), 0);
        backBtn.setClickable(true);
        backBtn.setFocusable(true);
        backBtn.setBackgroundDrawable(UiStyle.makeActionBtn(0xFF0284C7, 0xFF0369A1, 0xFF7DD3FC, px(14)));
        backBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        header.addView(backBtn, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, px(46)));

        root.addView(header, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, hdrH));

        ScrollView scroll = new ScrollView(this);
        listContainer = new LinearLayout(this);
        listContainer.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(listContainer, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout.LayoutParams scrollLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        scrollLp.topMargin = px(8);
        root.addView(scroll, scrollLp);

        setContentView(root);
        rebuildRows();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_LOC_PERM) {
            boolean granted = (grantResults != null && grantResults.length > 0
                    && grantResults[0] == PackageManager.PERMISSION_GRANTED);
            if (!granted) {
                AppLoader.toast(this, "ไม่ได้อนุญาต GPS จึงยังไม่แสดงความเร็วรถ");
            }
            rebuildRows();
        }
    }

    private int px(int base800) {
        return Math.max(1, Math.round(base800 * baseScale));
    }

    private void rebuildRows() {
        listContainer.removeAllViews();

        addSectionHeader("อัปเดตแอป (OTA)");
        String curVer = OtaUpdater.getLocalVersionName(this);
        addRow("เช็กอัปเดตผ่าน Wi-Fi (GitHub OTA)",
                "เวอร์ชั่นปัจจุบัน: v" + curVer + " — แตะเพื่อดาวน์โหลดและติดตั้งตัวใหม่ผ่านเน็ตได้เลย",
                0xFF38BDF8,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        OtaUpdater.checkForUpdate(SettingsActivity.this);
                    }
                });

        int mode = Prefs.getGridMode(this);
        String modeLabel;
        if (mode == Prefs.GRID_MODE_CARPLAY) {
            modeLabel = "CarPlay เรียบหรู: การ์ดดำมุมโค้ง + แถบบน + แถบขวา 5 ปุ่ม";
        } else if (mode == Prefs.GRID_MODE_HERO_4) {
            modeLabel = "รูปหลานเต็มหน้า (แบบเดิม) + แถบเพลง 2 ชั้น + 4 ปุ่มล่าง";
        } else if (mode == Prefs.GRID_MODE_6) {
            modeLabel = "6 ปุ่มใหญ่ (3×2): เพิ่มปุ่มแผนที่ และ AUX";
        } else if (mode == Prefs.GRID_MODE_4) {
            modeLabel = "4 ปุ่มยักษ์เต็มจอ (2×2): YouTube / วิทยุ / BT / คลังเพลง";
        } else {
            modeLabel = "Sport HUD (แนะนำ): กรอบเฉียงสปอร์ต + แถบขวา 4 ปุ่มยักษ์";
        }

        addSectionHeader("รูปแบบและฟีเจอร์หน้าจอ");
        addRow("ธีมและรูปแบบหน้าจอหลัก", modeLabel, 0xFF38BDF8,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        showLayoutModeDialog();
                    }
                });

        int accentIdx = Prefs.getAccentIndex(this);
        int accentCol = Prefs.getAccentColor(this);
        addRow("สีธีมหน้าจอ (Accent Color)",
                Prefs.getAccentName(accentIdx) + " — ใช้กับธีม Sport HUD และ CarPlay",
                accentCol,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        showAccentColorDialog();
                    }
                });

        int bgMode = Prefs.getBgMode(this);
        String bgLabel;
        if (bgMode == Prefs.BG_MODE_BLACK) {
            bgLabel = "พื้นหลังสีดำล้วน (#000000)";
        } else if (bgMode == Prefs.BG_MODE_CUSTOM) {
            bgLabel = "รูปที่เลือกเองจากเครื่อง / แฟลชไดรฟ์ (หมุนภาพ + ครอบเต็มจออัตโนมัติ)";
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
        addRow("ความเข้ม/มืดของพื้นหลัง", dimLabel, 0xFFFBBF24,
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

        boolean nightClock = Prefs.isNightClockSleep(this);
        addRow("หน้าพักจอแบบนาฬิกายักษ์ + วันที่",
                nightClock ? "เปิดอยู่: กดพักจอแล้วขึ้นนาฬิกาตัวใหญ่ + วันที่ (มีปุ่มสลับจอดำสนิท)"
                        : "ปิดอยู่: กดพักจอแล้วดับเป็นจอดำสนิททันที",
                0xFF7DD3FC,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        Prefs.setNightClockSleep(SettingsActivity.this, !Prefs.isNightClockSleep(SettingsActivity.this));
                        rebuildRows();
                    }
                });

        boolean usbAuto = Prefs.isUsbAutoResume(this);
        addRow("เล่นเพลงต่ออัตโนมัติตอนเปิดรถ (ในเครื่อง / USB)",
                usbAuto ? "เปิดอยู่: จำเพลงและนาทีที่ฟังค้างไว้ สตาร์ทรถแล้วเล่นต่อเอง"
                        : "ปิดอยู่: เปิดมาเงียบๆ กดเลือกเพลงเอง",
                0xFFFBBF24,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        Prefs.setUsbAutoResume(SettingsActivity.this, !Prefs.isUsbAutoResume(SettingsActivity.this));
                        rebuildRows();
                    }
                });

        boolean showGps = Prefs.isShowGpsSpeed(this);
        addRow("แสดงความเร็วรถ (GPS km/h)",
                showGps ? "เปิดอยู่: โชว์เลขความเร็วบนแถบบนเมื่อจับสัญญาณ GPS ได้"
                        : "ปิดอยู่: ซ่อนตัวเลขความเร็ว",
                0xFF34D399,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        boolean next = !Prefs.isShowGpsSpeed(SettingsActivity.this);
                        Prefs.setShowGpsSpeed(SettingsActivity.this, next);
                        if (next && checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                                != PackageManager.PERMISSION_GRANTED) {
                            requestPermissions(new String[]{
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                            }, REQ_LOC_PERM);
                        }
                        rebuildRows();
                    }
                });

        boolean showWeather = Prefs.isShowWeather(this);
        addRow("แสดงอุณหภูมิอากาศ (ตอนต่อ Wi-Fi)",
                showWeather ? "เปิดอยู่: อัปเดตอุณหภูมิทุก 30 นาทีเมื่อต่อเน็ต"
                        : "ปิดอยู่: ซ่อนอุณหภูมิอากาศ",
                0xFF67E8F9,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        Prefs.setShowWeather(SettingsActivity.this, !Prefs.isShowWeather(SettingsActivity.this));
                        rebuildRows();
                    }
                });

        addRow("ปรับแต่งเสียง / EQ ของจอรถ",
                "เปิดหน้าปรับเบส/เสียงแหลมของแอมป์เดิม (หรือกดค้างปุ่มดังขึ้น/เบาลง)",
                0xFF22D3EE,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        AppLoader.launchEq(SettingsActivity.this);
                    }
                });

        boolean autoRet = Prefs.isAutoReturnBt(this);
        addRow("เด้งกลับหน้ารูปหลานหลังกด 'เพลง BT' (โหมดสำรอง)",
                autoRet ? "เปิดสำรองไว้เผื่อเชื่อม MCU ไม่ติด"
                        : "ปิดอยู่: กดแล้วค้างอยู่ที่หน้าเพลงบลูทูธเดิม",
                0xFF60A5FA,
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        Prefs.setAutoReturnBt(SettingsActivity.this, !Prefs.isAutoReturnBt(SettingsActivity.this));
                        rebuildRows();
                    }
                });

        boolean builtinUsb = Prefs.isBuiltinUsbPlayer(this);
        addRow("ตัวเล่นคลังเพลง (ในเครื่อง / USB)",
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
        addBindRow("ปุ่มวิทยุ FM (สำรอง)", Prefs.KEY_PKG_RADIO, Prefs.RADIO_CANDIDATES, 0xFF06B6D4, false);
        addBindRow("ปุ่มเพลง BT (แอปบลูทูธเดิม)", Prefs.KEY_PKG_BT, Prefs.BT_CANDIDATES, 0xFF3B82F6, true);
        addBindRow("ปุ่มเพลง USB (สำรอง)", Prefs.KEY_PKG_USB_MUSIC, Prefs.MUSIC_CANDIDATES, 0xFFF59E0B, false);
        addBindRow("แอปปรับเสียง EQ", Prefs.KEY_PKG_EQ, Prefs.EQ_CANDIDATES, 0xFF22D3EE, false);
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
                "Sport HUD (กรอบเฉียงสปอร์ต + แถบขวา 4 ปุ่มยักษ์)",
                "CarPlay เรียบหรู (การ์ดดำมุมโค้ง + แถบบน + 5 ปุ่มขวา)",
                "รูปหลานเต็มหน้า (แบบเดิม) + แถบเพลง + 4 ปุ่มล่าง",
                "4 ปุ่มยักษ์เต็มจอ (2×2): YouTube / วิทยุ / BT / คลังเพลง",
                "6 ปุ่มใหญ่ (3×2): เพิ่มปุ่มแผนที่ และ AUX"
        };
        final int[] modes = {
                Prefs.GRID_MODE_SPORT,
                Prefs.GRID_MODE_CARPLAY,
                Prefs.GRID_MODE_HERO_4,
                Prefs.GRID_MODE_4,
                Prefs.GRID_MODE_6
        };
        new AlertDialog.Builder(this)
                .setTitle("เลือกธีมและรูปแบบหน้าจอหลัก")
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

    private void showAccentColorDialog() {
        new AlertDialog.Builder(this)
                .setTitle("เลือกสีธีมหน้าจอ")
                .setItems(Prefs.ACCENT_NAMES, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        Prefs.setAccentIndex(SettingsActivity.this, which);
                        AppLoader.toast(SettingsActivity.this,
                                "เปลี่ยนสีธีมเป็น " + Prefs.getAccentName(which));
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
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivityForResult(intent, REQ_PICK_BG);
            return;
        } catch (Throwable ignored) {
        }
        try {
            Intent fallback = new Intent(Intent.ACTION_GET_CONTENT);
            fallback.setType("image/*");
            fallback.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivityForResult(fallback, REQ_PICK_BG);
            return;
        } catch (Throwable ignored) {
        }
        try {
            Intent pick = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
            pick.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivityForResult(pick, REQ_PICK_BG);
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
                                AppLoader.toast(SettingsActivity.this, "เปลี่ยนรูปพื้นหลังแล้ว (หมุนและครอบพอดีจอ)");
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
        InputStream isCopy = null;
        FileOutputStream fos = null;
        File tmpExif = new File(getCacheDir(), "tmp_exif.jpg");
        Bitmap decoded = null;
        Bitmap rotated = null;
        Bitmap cropped = null;
        try {
            // Copy to temp file so API 23 ExifInterface(String path) can read orientation safely
            isCopy = getContentResolver().openInputStream(uri);
            if (isCopy == null) return false;
            fos = new FileOutputStream(tmpExif);
            byte[] buf = new byte[8192];
            int n;
            while ((n = isCopy.read(buf)) != -1) {
                fos.write(buf, 0, n);
            }
            fos.flush();
            fos.close();
            fos = null;
            isCopy.close();
            isCopy = null;

            int orientation = ExifInterface.ORIENTATION_NORMAL;
            try {
                ExifInterface exif = new ExifInterface(tmpExif.getAbsolutePath());
                orientation = exif.getAttributeInt(
                        ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
            } catch (Throwable ignored) {
            }

            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(tmpExif.getAbsolutePath(), bounds);
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return false;

            int targetW = 800;
            int targetH = 480;
            int inSampleSize = 1;
            while ((bounds.outHeight / (inSampleSize * 2)) >= targetH
                    && (bounds.outWidth / (inSampleSize * 2)) >= targetW) {
                inSampleSize *= 2;
            }

            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = inSampleSize;
            opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
            decoded = BitmapFactory.decodeFile(tmpExif.getAbsolutePath(), opts);
            if (decoded == null) return false;

            Matrix matrix = exifMatrix(orientation);
            Bitmap work = decoded;
            if (!matrix.isIdentity()) {
                rotated = Bitmap.createBitmap(decoded, 0, 0,
                        decoded.getWidth(), decoded.getHeight(), matrix, true);
                work = rotated;
            }

            // Exact CENTER_CROP to 800x480 with bilinear filtering
            int w = work.getWidth();
            int h = work.getHeight();
            float scale = Math.max(targetW / (float) w, targetH / (float) h);
            int scaledW = Math.max(targetW, Math.round(w * scale));
            int scaledH = Math.max(targetH, Math.round(h * scale));
            Bitmap scaled = Bitmap.createScaledBitmap(work, scaledW, scaledH, true);
            int cropX = Math.max(0, (scaled.getWidth() - targetW) / 2);
            int cropY = Math.max(0, (scaled.getHeight() - targetH) / 2);
            cropped = Bitmap.createBitmap(scaled, cropX, cropY, targetW, targetH);
            if (scaled != work && scaled != cropped && !scaled.isRecycled()) {
                scaled.recycle();
            }

            File outFile = Prefs.getCustomBgFile(this);
            File tmpFile = new File(outFile.getParentFile(), "custom_bg.tmp");
            fos = new FileOutputStream(tmpFile);
            boolean compressed = cropped.compress(Bitmap.CompressFormat.JPEG, 90, fos);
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
            try { if (isCopy != null) isCopy.close(); } catch (Throwable ignored) {}
            try { if (fos != null) fos.close(); } catch (Throwable ignored) {}
            try { if (tmpExif.exists()) tmpExif.delete(); } catch (Throwable ignored) {}
            if (cropped != null && cropped != rotated && cropped != decoded && !cropped.isRecycled()) cropped.recycle();
            if (rotated != null && rotated != decoded && !rotated.isRecycled()) rotated.recycle();
            if (decoded != null && !decoded.isRecycled()) decoded.recycle();
        }
    }

    private static Matrix exifMatrix(int orientation) {
        Matrix m = new Matrix();
        switch (orientation) {
            case ExifInterface.ORIENTATION_FLIP_HORIZONTAL:
                m.setScale(-1f, 1f);
                break;
            case ExifInterface.ORIENTATION_ROTATE_180:
                m.setRotate(180f);
                break;
            case ExifInterface.ORIENTATION_FLIP_VERTICAL:
                m.setRotate(180f);
                m.postScale(-1f, 1f);
                break;
            case ExifInterface.ORIENTATION_TRANSPOSE:
                m.setRotate(90f);
                m.postScale(-1f, 1f);
                break;
            case ExifInterface.ORIENTATION_ROTATE_90:
                m.setRotate(90f);
                break;
            case ExifInterface.ORIENTATION_TRANSVERSE:
                m.setRotate(-90f);
                m.postScale(-1f, 1f);
                break;
            case ExifInterface.ORIENTATION_ROTATE_270:
                m.setRotate(-90f);
                break;
            default:
                break;
        }
        return m;
    }

    private void addSectionHeader(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(0xFF7DD3FC);
        FontCache.applyBold(tv);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_PX, px(15));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = px(14);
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
        row.setBackgroundDrawable(UiStyle.makeOverlayCard(false, accentColor, px(14)));
        row.setPadding(px(16), px(12), px(16), px(12));
        row.setOnClickListener(onClick);

        TextView t = new TextView(this);
        t.setText(title);
        t.setTextColor(accentColor);
        FontCache.applyBold(t);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, px(18));
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        row.addView(t);

        TextView s = new TextView(this);
        s.setText(subtitle);
        s.setTextColor(UiStyle.COLOR_TEXT_SUB);
        FontCache.applyMedium(s);
        s.setTextSize(TypedValue.COMPLEX_UNIT_PX, px(14));
        s.setSingleLine(true);
        s.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sLp.topMargin = px(2);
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
        FontCache.applyMedium(input);
        input.setTextSize(TypedValue.COMPLEX_UNIT_PX, px(17));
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

        sb.append("เวอร์ชั่นแอป: v").append(OtaUpdater.getLocalVersionName(this))
                .append(" (code ").append(OtaUpdater.getLocalVersionCode(this)).append(")\n");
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
}

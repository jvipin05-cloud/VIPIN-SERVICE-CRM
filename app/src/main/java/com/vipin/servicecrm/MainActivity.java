package com.vipin.servicecrm;

import android.app.Activity;
import android.app.AlarmManager;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.app.PendingIntent;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.pdf.PdfDocument;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputFilter;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Locale;
import java.util.TreeSet;

public class MainActivity extends Activity {

    private static final String PREF = "vipin_service_crm";
    private static final String RECORDS = "records";
    private static final String PASSWORD = "password";
    private static final String REMINDERS = "reminders";
    private static final String LEDGER_ACCOUNTS = "ledger_accounts";
    private static final String LEDGER_TRANSACTIONS = "ledger_transactions";
    private static final String EXPORT_URI = "crm_export_uri";
    private static final int REQ_PHOTO = 701, REQ_EXPORT = 702, REQ_PDF = 703, REQ_REPORT_PDF = 704, REQ_LEDGER_CSV = 705, REQ_LEDGER_PDF = 706, REQ_CAMERA_PHOTO = 707, REQ_SAVE_PHOTO = 708, REQ_SAVE_PDF = 709;

    private final String[] FIELDS = {
        "DATE", "AMC BILL NUMBER", "COLLECTION BILL NUMBER", "PRODUCT NAME",
        "AMC", "COLLECTION", "CUSTOMER NAME", "MOBILE NUMBER", "ADDRESS",
        "SPARE PARTS", "TOTAL AMOUNT", "SPARE AMOUNT", "WARRANTY AMOUNT",
        "NET AMOUNT", "PAYMENT MODE", "REMARKS"
    };
    private final String[] PAYMENTS = {"CASH", "UPI", "PS UPI", "RKS UPI"};
    private final String[] MONEY_FIELDS = {
        "AMC", "COLLECTION", "TOTAL AMOUNT", "SPARE AMOUNT", "WARRANTY AMOUNT", "NET AMOUNT"
    };

    private final int navy = Color.rgb(8, 22, 55);
    private final int pale = Color.rgb(239, 245, 255);
    private final int ink = Color.rgb(28, 45, 75);
    private final int gold = Color.rgb(48, 145, 245);

    private LinearLayout root, recordsLayout;
    private ScrollView pageScroll;
    private EditText[] inputs = new EditText[16];
    private LinearLayout[] fieldGroups = new LinearLayout[16];
    private Spinner paymentSpinner, monthSpinner, yearSpinner;
    private EditText searchBox;
    private TextView statusText;
    private JSONArray records = new JSONArray();
    private JSONArray reminders = new JSONArray();
    private JSONArray ledgerAccounts = new JSONArray();
    private JSONArray ledgerTransactions = new JSONArray();
    private boolean currentReportExpanded = false;
    private String activeLedgerCustomerId = "";
    private int editing = -1, photoSlot = 0;
    private String[] photoUris = new String[3];
    private String pdfUri = "";
    private String currentPage = "LOGIN";
    private boolean entryFromRecords = false;
    private String entryMode = "ALL";
    private String selectedReportMonth = "ALL MONTHS";
    private String selectedReportYear = "ALL YEARS";

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.WHITE);
        getWindow().setNavigationBarColor(Color.WHITE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR |
                    (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O ? View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR : 0));
        }
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                | WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        loadRecords();
        loadReminders();
        loadLedger();
        reschedulePendingReminders();
        showLogin();
    }

    private int dp(float n) {
        return (int) (n * getResources().getDisplayMetrics().density + .5f);
    }

    private GradientDrawable shape(int color, int radius, int stroke) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        if (stroke != 0) d.setStroke(dp(1), stroke);
        return d;
    }

    private GradientDrawable gradient(int start, int end, int radius) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{start, end});
        d.setCornerRadius(dp(radius));
        return d;
    }

    private LinearLayout vertical() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private LinearLayout horizontal() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return t;
    }
    private void addLogo(LinearLayout parent, int sizeDp) {
        // Resolve dynamically so the app still compiles if the optional logo is absent.
        int id = getResources().getIdentifier("vipin_service_crm_icon_512", "drawable", getPackageName());
        if (id == 0) return;
        ImageView logo = new ImageView(this);
        logo.setImageResource(id);
        logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp));
        p.gravity = Gravity.CENTER_HORIZONTAL;
        p.bottomMargin = dp(10);
        parent.addView(logo, p);
        animateIn(logo);
    }

    private void animateIn(View view) {
        if (view == null) return;
        view.setAlpha(0f);
        view.setTranslationY(dp(14));
        view.setScaleX(.98f);
        view.setScaleY(.98f);
        view.animate().alpha(1f).translationY(0f).scaleX(1f).scaleY(1f)
                .setDuration(350).start();
    }

    private void animatePress(View view) {
        view.animate().cancel();
        view.setScaleX(.97f);
        view.setScaleY(.97f);
        view.animate().scaleX(1f).scaleY(1f).setDuration(160).start();
    }

    private void pageBase(String title) {
        root = vertical();
        root.setPadding(dp(16), dp(16), dp(16), dp(30));
        root.setBackgroundColor(pale);

        pageScroll = new ScrollView(this);
        pageScroll.setFillViewport(false);
        pageScroll.setClipToPadding(false);
        pageScroll.setVerticalScrollBarEnabled(true);
        pageScroll.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        pageScroll.setFocusable(true);
        pageScroll.setFocusableInTouchMode(true);
        pageScroll.setDescendantFocusability(ViewGroup.FOCUS_AFTER_DESCENDANTS);
        // Extra scroll space lets the last inputs and SAVE button clear the keyboard.
        pageScroll.setPadding(0, dp(4), 0, dp(180));
        pageScroll.addView(root, new ScrollView.LayoutParams(-1, -2));
        setContentView(pageScroll);

        TextView header = text(title, 21, Color.WHITE, true);
        header.setGravity(Gravity.CENTER);
        header.setPadding(dp(12), dp(15), dp(12), dp(15));
        header.setBackground(gradient(Color.rgb(0, 72, 170), Color.rgb(12, 35, 90), 18));
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(-1, -2);
        hp.topMargin = dp(8);
        hp.bottomMargin = dp(16);
        root.addView(header, hp);
        animateIn(header);
    }

    private EditText edit(String hint) {
        EditText e = new EditText(this);
        e.setSingleLine(true);
        e.setTextSize(15);
        e.setHint(hint);
        e.setTextColor(ink);
        e.setHintTextColor(Color.GRAY);
        e.setPadding(dp(12), dp(9), dp(12), dp(9));
        e.setBackground(shape(Color.WHITE, 10, Color.rgb(213, 220, 231)));
        e.setSelectAllOnFocus(false);
        return e;
    }

    private void addButton(LinearLayout parent, String label, int color, Runnable action) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextColor(color == gold ? navy : Color.WHITE);
        b.setTextSize(14);
        b.setAllCaps(false);
        b.setBackground(shape(color, 12, 0));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(48));
        p.topMargin = dp(7);
        p.bottomMargin = dp(4);
        parent.addView(b, p);
        animateIn(b);
        b.setOnClickListener(v -> {
            animatePress(b);
            action.run();
        });
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    // OFFLINE STORAGE
    private void loadRecords() {
        String raw = getSharedPreferences(PREF, MODE_PRIVATE).getString(RECORDS, "[]");
        try {
            records = new JSONArray(raw);
        } catch (Exception e) {
            records = new JSONArray();
        }
        // One-time compatible migration: preserve every old AMOUNT value.
        boolean changed = false;
        for (int i = 0; i < records.length(); i++) {
            JSONObject record = records.optJSONObject(i);
            if (record == null) continue;
            // Preserve legacy single BILL NUMBER without discarding it.
            if (!record.has("AMC BILL NUMBER") && record.has("BILL NUMBER")) {
                try { record.put("AMC BILL NUMBER", record.optString("BILL NUMBER")); changed = true; }
                catch (Exception ignored) { }
            }
            if (!record.has("TOTAL AMOUNT") && record.has("AMOUNT")) {
                try { record.put("TOTAL AMOUNT", record.opt("AMOUNT")); changed = true; }
                catch (Exception ignored) { }
            }
            if (record.has("AMOUNT")) {
                record.remove("AMOUNT");
                changed = true;
            }
        }
        if (changed) persist();
    }

    private void persist() {
        getSharedPreferences(PREF, MODE_PRIVATE).edit().putString(RECORDS, records.toString()).apply();
    }

    // REMINDER STORAGE - reminders remain saved until the user deletes them.
    private void loadReminders() {
        String raw = getSharedPreferences(PREF, MODE_PRIVATE).getString(REMINDERS, "[]");
        try { reminders = new JSONArray(raw); }
        catch (Exception e) { reminders = new JSONArray(); }
    }

    private void saveReminders() {
    getSharedPreferences(PREF, MODE_PRIVATE).edit()
            .putString(REMINDERS, reminders.toString())
            .commit();
    }

    private int findReminderIndex(String id) {
        for (int i = 0; i < reminders.length(); i++) {
            JSONObject item = reminders.optJSONObject(i);
            if (item != null && id.equals(item.optString("ID"))) return i;
        }
        return -1;
    }

    private int reminderRequestCode(long id) {
        return (int) (id & 0x7fffffff);
    }

    private PendingIntent reminderPendingIntent(JSONObject item, int flags) {
        long id = item.optLong("ID", 0L);
        Intent alarmIntent = new Intent(this, ReminderReceiver.class);
        alarmIntent.putExtra("reminder_id", id);
        alarmIntent.putExtra("type", item.optString("TYPE"));
        alarmIntent.putExtra("customer", item.optString("CUSTOMER"));
        alarmIntent.putExtra("mobile", item.optString("MOBILE"));
        alarmIntent.putExtra("details", item.optString("DETAILS"));
        return PendingIntent.getBroadcast(this, reminderRequestCode(id), alarmIntent,
                flags | PendingIntent.FLAG_IMMUTABLE);
    }

    private void scheduleSavedReminder(JSONObject item) {
    if (item == null
            || item.optBoolean("DONE", false)
            || item.optBoolean("FIRED", false)) {
        return;
    }

    long when = item.optLong("TIME", 0L);
    if (when <= 0L) return;

    // Deliver overdue reminders when the app is reopened after a missed alarm.
    if (when <= System.currentTimeMillis()) {
        Intent overdueIntent = new Intent(this, ReminderReceiver.class);
        overdueIntent.putExtra("reminder_id", item.optLong("ID", -1L));
        overdueIntent.putExtra("type", item.optString("TYPE"));
        overdueIntent.putExtra("customer", item.optString("CUSTOMER"));
        overdueIntent.putExtra("mobile", item.optString("MOBILE"));
        overdueIntent.putExtra("details", item.optString("DETAILS"));
        sendBroadcast(overdueIntent);
        return;
    }

    AlarmManager alarm = (AlarmManager)
            getSystemService(Context.ALARM_SERVICE);

    if (alarm == null) return;

    PendingIntent pending = reminderPendingIntent(
            item, PendingIntent.FLAG_UPDATE_CURRENT);

    try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                && alarm.canScheduleExactAlarms()) {

            alarm.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP, when, pending);

        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {

            alarm.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP, when, pending);

        } else {
            alarm.set(AlarmManager.RTC_WAKEUP, when, pending);
        }

    } catch (SecurityException e) {
        e.printStackTrace();
    }
    }

    private void reschedulePendingReminders() {
        if (reminders == null) return;
        for (int i = 0; i < reminders.length(); i++) {
            scheduleSavedReminder(reminders.optJSONObject(i));
        }
    }

    private void cancelReminderAlarm(JSONObject item) {
        if (item == null) return;
        long id = item.optLong("ID", 0L);
        Intent alarmIntent = new Intent(this, ReminderReceiver.class);
        PendingIntent pending = PendingIntent.getBroadcast(this, reminderRequestCode(id), alarmIntent,
                PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
        if (pending != null) {
            AlarmManager alarm = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
            if (alarm != null) alarm.cancel(pending);
            pending.cancel();
        }
    }

    private String getPassword() {
        return getSharedPreferences(PREF, MODE_PRIVATE).getString(PASSWORD, "1234");
    }

    // LOGIN
    private void showLogin() {
        currentPage = "LOGIN";
        pageBase("VIPIN SERVICE CRM");
        addLogo(root, 145);
        TextView welcome = text("OFFLINE SERVICE RECORD MANAGER", 14, navy, true);
        welcome.setGravity(Gravity.CENTER);
        root.addView(welcome);
        TextView label = text("ENTER PASSWORD", 13, ink, true);
        label.setPadding(0, dp(18), 0, dp(4));
        root.addView(label);
        EditText pass = edit("PASSWORD");
        pass.setInputType(129);
        root.addView(pass);
        addButton(root, "LOGIN", navy, () -> {
            if (pass.getText().toString().equals(getPassword())) showHome();
            else toast("गलत पासवर्ड");
        });
        addButton(root, "CHANGE PASSWORD", gold, this::changePassword);
        TextView note = text("पहली बार का पासवर्ड: 1234", 12, Color.GRAY, false);
        note.setGravity(Gravity.CENTER);
        note.setPadding(0, dp(10), 0, 0);
        root.addView(note);
    }

    private void changePassword() {
        LinearLayout box = vertical();
        box.setPadding(dp(8), dp(8), dp(8), dp(8));
        EditText oldP = edit("CURRENT PASSWORD");
        EditText newP = edit("NEW PASSWORD");
        EditText confirm = edit("CONFIRM NEW PASSWORD");
        oldP.setInputType(129);
        newP.setInputType(129);
        confirm.setInputType(129);
        box.addView(oldP);
        box.addView(newP);
        box.addView(confirm);
        new AlertDialog.Builder(this).setTitle("CHANGE PASSWORD").setView(box)
                .setNegativeButton("CANCEL", null)
                .setPositiveButton("SAVE", (d, w) -> {
                    if (!oldP.getText().toString().equals(getPassword())) {
                        toast("Current password गलत है");
                    } else if (newP.length() < 4 || !newP.getText().toString()
                            .equals(confirm.getText().toString())) {
                        toast("नया पासवर्ड जाँचें (कम से कम 4 अक्षर)");
                    } else {
                        getSharedPreferences(PREF, MODE_PRIVATE).edit()
                                .putString(PASSWORD, newP.getText().toString()).apply();
                        toast("पासवर्ड बदल गया");
                    }
                }).show();
    }
// HOME
    private void homeButton(String label, String icon, int c1, int c2, Runnable action) {
        LinearLayout button = horizontal();
        button.setPadding(dp(15), dp(11), dp(15), dp(11));
        button.setBackground(gradient(c1, c2, 18));
        TextView symbol = text(icon, 25, c1, true);
        symbol.setGravity(Gravity.CENTER);
        symbol.setBackground(shape(Color.WHITE, 50, 0));
        button.addView(symbol, new LinearLayout.LayoutParams(dp(50), dp(50)));
        TextView title = text(label, 15, Color.WHITE, true);
        title.setPadding(dp(14), 0, 0, 0);
        button.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        button.addView(text("›", 30, Color.WHITE, true));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(76));
        p.topMargin = dp(7);
        p.bottomMargin = dp(7);
        root.addView(button, p);
        animateIn(button);
        button.setOnClickListener(v -> {
            animatePress(button);
            action.run();
        });
    }

    private TextView roundHeaderIcon(String symbol, int size) {
        TextView v = text(symbol, size, navy, true);
        v.setGravity(Gravity.CENTER);
        v.setBackground(shape(Color.WHITE, 40, Color.rgb(215, 230, 245)));
        return v;
    }

    private void dashboardTile(LinearLayout row, String label, String symbol, Runnable action) {
        LinearLayout tile = vertical();
        tile.setGravity(Gravity.CENTER);
        tile.setPadding(dp(4), dp(6), dp(4), dp(6));
        tile.setBackground(gradient(Color.rgb(10, 43, 83), Color.rgb(5, 25, 58), 17));
        TextView icon = text(symbol, 28, Color.rgb(45, 198, 245), true);
        icon.setGravity(Gravity.CENTER);
        tile.addView(icon, new LinearLayout.LayoutParams(-1, dp(38)));
        TextView title = text(label, 12, Color.WHITE, true);
        title.setGravity(Gravity.CENTER);
        title.setMaxLines(2);
        tile.addView(title, new LinearLayout.LayoutParams(-1, dp(38)));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(84), 1);
        p.setMargins(dp(3), dp(3), dp(3), dp(3));
        row.addView(tile, p);
        tile.setOnClickListener(v -> { animatePress(tile); action.run(); });
    }

    private void dashboardMetric(LinearLayout row, String label, double value) {
        LinearLayout card = vertical();
        card.setGravity(Gravity.CENTER);
        card.setBackground(shape(Color.rgb(231, 241, 255), 12, Color.rgb(195, 216, 241)));
        card.setPadding(dp(4), dp(7), dp(4), dp(7));
        TextView title = text(label, 10, navy, true);
        title.setGravity(Gravity.CENTER);
        title.setMinHeight(dp(28));
        TextView amount = text(money(value), 16, navy, true);
        amount.setGravity(Gravity.CENTER);
        card.addView(title);
        card.addView(amount);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(78), 1);
        p.setMargins(dp(3), dp(3), dp(3), dp(3));
        row.addView(card, p);
    }

    private void showHome() {
        currentPage = "HOME";
        editing = -1;
        entryFromRecords = false;
        root = vertical();
        int statusInset = 0;
        int statusId = getResources().getIdentifier("status_bar_height", "dimen", "android");
        if (statusId > 0) statusInset = getResources().getDimensionPixelSize(statusId);
        int navInset = 0;
        int navId = getResources().getIdentifier("navigation_bar_height", "dimen", "android");
        if (navId > 0) navInset = getResources().getDimensionPixelSize(navId);
        // Keep dashboard content below the phone status bar and above navigation controls.
        root.setPadding(dp(10), statusInset + dp(4), dp(10), Math.max(dp(8), navInset / 3));
        root.setBackgroundColor(Color.rgb(249, 251, 255));
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(root);
        setContentView(scroll);
        pageScroll = scroll;

        LinearLayout banner = horizontal();
        banner.setPadding(dp(10), dp(7), dp(10), dp(7));
        banner.setBackground(gradient(Color.rgb(24, 61, 105), Color.rgb(5, 24, 58), 18));
        TextView menu = roundHeaderIcon("☰", 21);
        banner.addView(menu, new LinearLayout.LayoutParams(dp(42), dp(42)));
        menu.setOnClickListener(v -> new AlertDialog.Builder(this).setTitle("VIPIN SERVICE CRM")
                .setItems(new String[]{"NEW ENTRY", "PENDING CALL", "SEARCH RECORDS", "MONTHLY REPORT", "REMINDER CALL", "PERSONAL LEDGER"},
                        (d, w) -> { if (w == 0) showEntry(); else if (w == 1) showReminderList(); else if (w == 2) showRecords(); else if (w == 3) showReports(); else if (w == 4) showReminderForm(); else showLedgerCustomers(); }).show());
        View divider = new View(this);
        divider.setBackgroundColor(Color.rgb(90, 160, 205));
        LinearLayout.LayoutParams dpv = new LinearLayout.LayoutParams(dp(1), dp(38));
        dpv.setMargins(dp(9), 0, dp(9), 0);
        banner.addView(divider, dpv);
        LinearLayout brand = vertical();
        brand.addView(text("VIPIN", 20, Color.WHITE, true));
        brand.addView(text("SERVICE CRM", 16, Color.rgb(45, 220, 245), true));
        brand.addView(text("OFFLINE MANAGEMENT SERVICE CENTER", 9, Color.WHITE, true));
        banner.addView(brand, new LinearLayout.LayoutParams(0, -2, 1));
        TextView editPass = roundHeaderIcon("✎", 21);
        banner.addView(editPass, new LinearLayout.LayoutParams(dp(42), dp(42)));
        editPass.setOnClickListener(v -> changePassword());
        TextView more = roundHeaderIcon("⋮", 23);
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(dp(42), dp(42));
        mp.leftMargin = dp(5);
        banner.addView(more, mp);
        more.setOnClickListener(v -> new AlertDialog.Builder(this).setTitle("MORE")
                .setItems(new String[]{"CHANGE PASSWORD", "LOGOUT"}, (d, w) -> { if (w == 0) changePassword(); else showLogin(); }).show());
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, -2);
        bp.bottomMargin = dp(9);
        root.addView(banner, bp);

        LinearLayout newEntryPanel = vertical();
        newEntryPanel.setPadding(dp(9), dp(7), dp(9), dp(8));
        newEntryPanel.setBackground(gradient(Color.rgb(0, 25, 82), Color.rgb(3, 48, 115), 18));
        TextView newTitle = text("⊕   NEW ENTRY", 23, Color.WHITE, true);
        newTitle.setGravity(Gravity.CENTER);
        newEntryPanel.addView(newTitle);
        LinearLayout entryChoices = horizontal();
        Button amc = smallButton("⚒   AMC ENTRY");
        Button collection = smallButton("🪙   COLLECTION ENTRY");
        amc.setTextSize(13); collection.setTextSize(13);
        amc.setBackground(gradient(Color.rgb(92, 220, 250), Color.rgb(170, 245, 255), 13));
        collection.setBackground(gradient(Color.rgb(194, 250, 145), Color.rgb(224, 255, 190), 13));
        entryChoices.addView(amc, new LinearLayout.LayoutParams(0, dp(46), 1));
        entryChoices.addView(collection, new LinearLayout.LayoutParams(0, dp(46), 1));
        newEntryPanel.addView(entryChoices);
        LinearLayout.LayoutParams nep = new LinearLayout.LayoutParams(-1, -2);
        nep.bottomMargin = dp(5);
        root.addView(newEntryPanel, nep);
        amc.setOnClickListener(v -> showEntry("AMC"));
        collection.setOnClickListener(v -> showEntry("COLLECTION"));

        String[][] labels = {{"PENDING CALL", "SEARCH", "REMINDER CALL"}, {"EXPORT EXCEL", "DOWNLOAD PDF", "MONTHLY REPORT"}, {"CHANGE PASSWORD", "LOGOUT"}};
        String[][] icons = {{"☎", "⌕", "♧"}, {"▦", "⇩", "▣"}, {"▤", "⇥"}};
        Runnable[][] actions = {{this::showReminderList, this::showRecords, this::showReminderForm}, {this::exportCSV, this::exportMonthlyPDF, this::showReports}, {this::changePassword, this::showLogin}};
        for (int r = 0; r < labels.length; r++) {
            LinearLayout line = horizontal();
            for (int c = 0; c < labels[r].length; c++) dashboardTile(line, labels[r][c], icons[r][c], actions[r][c]);
            root.addView(line);
        }

        LinearLayout reportHeader = horizontal();
        reportHeader.setPadding(dp(9), dp(6), dp(9), dp(6));
        reportHeader.setBackground(gradient(Color.rgb(0, 40, 120), Color.rgb(5, 25, 75), 15));
        TextView reportTitle = text("▥   CURRENT REPORT", 19, Color.WHITE, true);
        reportTitle.setGravity(Gravity.CENTER_VERTICAL);
        reportHeader.addView(reportTitle, new LinearLayout.LayoutParams(0, -2, 1));
        TextView arrow = text(currentReportExpanded ? "⌃" : "⌄", 27, Color.WHITE, true);
        reportHeader.addView(arrow);
        LinearLayout.LayoutParams rhp = new LinearLayout.LayoutParams(-1, -2);
        rhp.setMargins(0, dp(5), 0, dp(3));
        root.addView(reportHeader, rhp);

        LinearLayout reportContent = vertical();
        reportContent.setPadding(dp(3), dp(3), dp(3), dp(3));
        reportContent.setBackground(shape(Color.WHITE, 15, Color.rgb(20, 205, 235)));
        double[] totals = calculateTotals("ALL", "ALL");
        String[] metricLabels = {"AMC AMOUNT", "COLLECTION AMOUNT", "TOTAL AMOUNT", "SPARE AMOUNT", "NET AMOUNT", "WARRANTY AMOUNT"};
        String[] metricIcons = {"🤝", "💰", "🪙", "⚙", "▦", "🛡"};
        for (int r = 0; r < 2; r++) {
            LinearLayout line = horizontal();
            for (int c = 0; c < 3; c++) {
                int i = r * 3 + c;
                LinearLayout tile = vertical();
                tile.setGravity(Gravity.CENTER);
                tile.setPadding(dp(2), dp(3), dp(2), dp(3));
                tile.setBackground(shape(Color.rgb(239, 247, 255), 12, Color.rgb(120, 175, 225)));
                TextView cap = text(metricIcons[i] + "  " + metricLabels[i], 11, navy, true);
                cap.setGravity(Gravity.CENTER);
                TextView val = text(money(totals[i]), 13, navy, true);
                val.setGravity(Gravity.CENTER);
                tile.addView(cap); tile.addView(val);
                LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, dp(54), 1);
                tp.setMargins(dp(2), dp(2), dp(2), dp(2));
                line.addView(tile, tp);
            }
            reportContent.addView(line);
        }
        TextView net = text("NET TOTAL AMOUNT     " + money(totals[5] + totals[4]), 13, navy, true);
        net.setGravity(Gravity.CENTER);
        net.setPadding(dp(6), dp(5), dp(6), dp(5));
        net.setBackground(shape(Color.rgb(255, 238, 170), 10, Color.rgb(235, 190, 55)));
        reportContent.addView(net);
        root.addView(reportContent);
        reportContent.setVisibility(currentReportExpanded ? View.VISIBLE : View.GONE);
        reportHeader.setOnClickListener(v -> {
            currentReportExpanded = !currentReportExpanded;
            reportContent.setVisibility(currentReportExpanded ? View.VISIBLE : View.GONE);
            arrow.setText(currentReportExpanded ? "⌃" : "⌄");
        });

        LinearLayout bottomActions = horizontal();
        dashboardTile(bottomActions, "PERSONAL LEDGER", "▣", this::showLedgerCustomers);
        dashboardTile(bottomActions, "MONTH / YEAR WISE ACCOUNT", "▦", this::showRecords);
        LinearLayout.LayoutParams lap = new LinearLayout.LayoutParams(-1, -2);
        lap.topMargin = dp(3);
        root.addView(bottomActions, lap);
    }

    // PERSONAL CUSTOMER LEDGER - stored separately from service records
    private void loadLedger() {
        SharedPreferences p = getSharedPreferences(PREF, MODE_PRIVATE);
        try { ledgerAccounts = new JSONArray(p.getString(LEDGER_ACCOUNTS, "[]")); } catch (Exception e) { ledgerAccounts = new JSONArray(); }
        try { ledgerTransactions = new JSONArray(p.getString(LEDGER_TRANSACTIONS, "[]")); } catch (Exception e) { ledgerTransactions = new JSONArray(); }
    }

    private void saveLedger() {
        getSharedPreferences(PREF, MODE_PRIVATE).edit().putString(LEDGER_ACCOUNTS, ledgerAccounts.toString())
                .putString(LEDGER_TRANSACTIONS, ledgerTransactions.toString()).apply();
    }

    private JSONObject ledgerAccount(String id) {
        for (int i = 0; i < ledgerAccounts.length(); i++) {
            JSONObject a = ledgerAccounts.optJSONObject(i);
            if (a != null && id.equals(a.optString("ID"))) return a;
        }
        return null;
    }

    // Always calculate balances in DATE order, not insertion order. This keeps
    // back-dated entries and edited transactions financially consistent.
    private ArrayList<JSONObject> getLedgerTransactionsSorted(String customerId) {
        ArrayList<JSONObject> list = new ArrayList<>();
        for (int i = 0; i < ledgerTransactions.length(); i++) {
            JSONObject t = ledgerTransactions.optJSONObject(i);
            if (t != null && customerId.equals(t.optString("CUSTOMER_ID"))) list.add(t);
        }
        Collections.sort(list, (left, right) -> {
            int byDate = normalizeDate(left.optString("DATE")).compareTo(normalizeDate(right.optString("DATE")));
            if (byDate != 0) return byDate;
            return left.optString("ID").compareTo(right.optString("ID"));
        });
        return list;
    }

    private double[] applyLedgerTransaction(double receivable, double payable, JSONObject t) {
        if (t == null) return new double[]{receivable, payable};
        double amount = number(t.optString("AMOUNT"));
        String type = t.optString("TYPE");
        // Receivable: customer owes the company. Payable: company owes the customer.
        if ("ADD RECEIVABLE".equals(type)) {
            receivable += amount;
        } else if ("PAYMENT RECEIVED".equals(type)) {
            receivable -= amount;
        } else if ("ADVANCE RECEIVED".equals(type) || "ADD PAYABLE".equals(type)) {
            // An advance held by the company is a liability until it is adjusted/refunded.
            payable += amount;
        } else if ("PAYMENT PAID".equals(type)
                || "PAYMENT / REFUND PAID".equals(type)
                || "ADVANCE ADJUSTED".equals(type)) {
            payable -= amount;
        }
        return new double[]{receivable, payable};
    }

    private double[] ledgerBalance(String customerId, int beforeIndex) {
        JSONObject account = ledgerAccount(customerId);
        double receivable = account == null ? 0 : number(account.optString("OPENING_RECEIVABLE", "0"));
        double payable = account == null ? 0 : number(account.optString("OPENING_PAYABLE", "0"));
        ArrayList<JSONObject> sorted = getLedgerTransactionsSorted(customerId);
        int limit = Math.min(beforeIndex, sorted.size());
        for (int i = 0; i < limit; i++) {
            double[] next = applyLedgerTransaction(receivable, payable, sorted.get(i));
            receivable = next[0];
            payable = next[1];
        }
        return new double[]{receivable, payable};
    }

    private void importCrmCustomersToLedger() {
        int added = 0;
        for (int i = 0; i < records.length(); i++) {
            JSONObject r = records.optJSONObject(i);
            if (r == null) continue;
            String name = r.optString("CUSTOMER NAME").trim().toUpperCase(Locale.ROOT);
            String mobile = r.optString("MOBILE NUMBER").trim();
            if (name.isEmpty()) continue;
            boolean exists = false;
            for (int j = 0; j < ledgerAccounts.length(); j++) {
                JSONObject a = ledgerAccounts.optJSONObject(j);
                if (a == null) continue;
                String oldMobile = a.optString("MOBILE").trim();
                String oldName = a.optString("NAME").trim().toUpperCase(Locale.ROOT);
                if ((!mobile.isEmpty() && mobile.equals(oldMobile)) || name.equals(oldName)) {
                    exists = true;
                    break;
                }
            }
            if (exists) continue;
            try {
                JSONObject a = new JSONObject();
                a.put("ID", "CRM-" + System.currentTimeMillis() + "-" + i);
                a.put("NAME", name);
                a.put("MOBILE", mobile);
                a.put("OPENING_RECEIVABLE", "0");
                a.put("OPENING_PAYABLE", "0");
                a.put("SOURCE", "CRM");
                ledgerAccounts.put(a);
                added++;
            } catch (Exception ignored) { }
        }
        saveLedger();
        toast(added + " CRM CUSTOMER(S) LEDGER में जोड़े गए");
        showLedgerCustomers();
    }

    private void showLedgerCustomers() {
        loadLedger();
        currentPage = "LEDGER";
        pageBase("PERSONAL CUSTOMER LEDGER");
        addButton(root, "+ ADD CUSTOMER / OPENING BALANCE", navy, this::showLedgerCustomerForm);
        addButton(root, "IMPORT CUSTOMERS FROM CRM RECORDS", Color.rgb(0, 105, 150), this::importCrmCustomersToLedger);
        for (int i = 0; i < ledgerAccounts.length(); i++) {
            JSONObject a = ledgerAccounts.optJSONObject(i);
            if (a == null) continue;
            String id = a.optString("ID");
            double[] b = ledgerBalance(id, ledgerTransactions.length());
            LinearLayout card = vertical();
            card.setPadding(dp(12), dp(11), dp(12), dp(11));
            card.setBackground(shape(Color.WHITE, 13, Color.rgb(190, 210, 235)));
            card.addView(text(a.optString("NAME"), 16, navy, true));
            card.addView(text("MOBILE: " + a.optString("MOBILE"), 12, ink, false));
            card.addView(text("RECEIVABLE: " + money(b[0]) + "     PAYABLE: " + money(b[1]), 13, ink, true));
            addButton(card, "OPEN CUSTOMER LEDGER", Color.rgb(0, 105, 155), () -> showLedgerDetail(id));
            root.addView(card);
        }
        if (ledgerAccounts.length() == 0) root.addView(text("अभी कोई ग्राहक Ledger नहीं है। पहले ग्राहक जोड़ें।", 14, ink, false));
        addButton(root, "BACK TO HOME", gold, this::showHome);
    }

    private void showLedgerCustomerForm() {
        currentPage = "LEDGER_FORM";
        pageBase("ADD LEDGER CUSTOMER");
        LinearLayout panel = vertical();
        panel.setPadding(dp(14), dp(14), dp(14), dp(14));
        panel.setBackground(shape(Color.WHITE, 18, Color.rgb(95, 165, 225)));
        EditText name = edit("CUSTOMER NAME"); name.setFilters(new InputFilter[]{new InputFilter.AllCaps()});
        EditText mobile = edit("MOBILE NUMBER"); mobile.setInputType(3);
        EditText recv = edit("OPENING RECEIVABLE (CUSTOMER SE DUE)"); recv.setInputType(8194);
        EditText pay = edit("OPENING PAYABLE (CUSTOMER KO DUE)"); pay.setInputType(8194);
        addLedgerFormField(panel, "👤  CUSTOMER NAME", name);
        addLedgerFormField(panel, "☎  MOBILE NUMBER", mobile);
        addLedgerFormField(panel, "↗  OPENING RECEIVABLE", recv);
        addLedgerFormField(panel, "↙  OPENING PAYABLE", pay);
        root.addView(panel);
        addButton(root, "💾  SAVE CUSTOMER", Color.rgb(0, 135, 85), () -> {
            if (name.getText().toString().trim().isEmpty()) { name.setError("CUSTOMER NAME REQUIRED"); return; }
            if (!validNonNegativeMoney(recv.getText().toString())
                    || !validNonNegativeMoney(pay.getText().toString())) {
                toast("Opening balance में केवल 0 या उससे बड़ी सही रकम भरें");
                return;
            }
            try {
                JSONObject a = new JSONObject();
                a.put("ID", String.valueOf(System.currentTimeMillis()));
                a.put("NAME", name.getText().toString().trim().toUpperCase(Locale.ROOT));
                a.put("MOBILE", mobile.getText().toString().trim());
                a.put("OPENING_RECEIVABLE", recv.getText().toString().trim().isEmpty() ? "0" : recv.getText().toString().trim());
                a.put("OPENING_PAYABLE", pay.getText().toString().trim().isEmpty() ? "0" : pay.getText().toString().trim());
                ledgerAccounts.put(a); saveLedger(); toast("CUSTOMER LEDGER CREATED"); showLedgerDetail(a.optString("ID"));
            } catch (Exception e) { toast("SAVE ERROR: " + e.getMessage()); }
        });
        addButton(root, "←  BACK", gold, this::showLedgerCustomers);
    }

    private void addLedgerFormField(LinearLayout parent, String label, EditText field) {
        TextView title = text(label, 12, navy, true);
        title.setPadding(dp(2), dp(8), dp(2), dp(4));
        parent.addView(title);
        field.setTextSize(15);
        field.setPadding(dp(13), dp(11), dp(13), dp(11));
        field.setBackground(shape(Color.rgb(250, 253, 255), 12, Color.rgb(175, 195, 220)));
        parent.addView(field, new LinearLayout.LayoutParams(-1, dp(52)));
    }

    private void showLedgerDetail(String customerId) {
        activeLedgerCustomerId = customerId;
        JSONObject a = ledgerAccount(customerId);
        if (a == null) { showLedgerCustomers(); return; }
        currentPage = "LEDGER_DETAIL";
        pageBase("📖  CUSTOMER LEDGER");

        // Customer selector, like the supplied reference screen.
        root.addView(text("CUSTOMER NAME", 12, navy, true));
        Spinner customerSpinner = new Spinner(this);
        ArrayList<String> customerNames = new ArrayList<>();
        int selectedCustomer = 0;
        for (int i = 0; i < ledgerAccounts.length(); i++) {
            JSONObject item = ledgerAccounts.optJSONObject(i);
            if (item == null) continue;
            customerNames.add(item.optString("NAME") + "  |  " + item.optString("MOBILE"));
            if (customerId.equals(item.optString("ID"))) selectedCustomer = customerNames.size() - 1;
        }
        customerSpinner.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, customerNames));
        customerSpinner.setSelection(selectedCustomer);
        root.addView(customerSpinner);
        customerSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            boolean first = true;
            @Override public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (first) { first = false; return; }
                int seen = -1;
                for (int j = 0; j < ledgerAccounts.length(); j++) {
                    JSONObject item = ledgerAccounts.optJSONObject(j);
                    if (item != null && ++seen == position) { showLedgerDetail(item.optString("ID")); return; }
                }
            }
            @Override public void onNothingSelected(AdapterView<?> parent) { }
        });

        double openingR = number(a.optString("OPENING_RECEIVABLE", "0"));
        double openingP = number(a.optString("OPENING_PAYABLE", "0"));
        double[] balance = ledgerBalance(customerId, ledgerTransactions.length());
        LinearLayout summary = horizontal();
        String[] labels = {"OPENING BALANCE", "RECEIVABLE\n(CUSTOMER OWES)", "PAYABLE\n(WE OWE CUSTOMER)", "RUNNING BALANCE"};
        double[] amounts = {openingR - openingP, balance[0], balance[1], balance[0] - balance[1]};
        int[] backgrounds = {Color.rgb(225,242,255), Color.rgb(225,250,220), Color.rgb(255,232,232), Color.rgb(225,242,255)};
        for (int i = 0; i < 4; i++) {
            LinearLayout box = vertical(); box.setGravity(Gravity.CENTER); box.setPadding(dp(3), dp(8), dp(3), dp(8));
            box.setBackground(shape(backgrounds[i], 10, Color.rgb(95,160,210)));
            TextView label = text(labels[i], 9, navy, true); label.setGravity(Gravity.CENTER);
            TextView amount = text(money(amounts[i]), 12, (i == 2 ? Color.rgb(180,35,35) : navy), true); amount.setGravity(Gravity.CENTER);
            box.addView(label); box.addView(amount);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(76), 1); lp.setMargins(dp(2), dp(4), dp(2), dp(5)); summary.addView(box, lp);
        }
        root.addView(summary);

        // Ledger statement table: debit/credit and net running balance.
        String[] headers = {"DATE", "PARTICULARS", "DEBIT (₹)", "CREDIT (₹)", "BALANCE (₹)"};
        int[] widths = {92, 155, 100, 100, 110};
        LinearLayout table = vertical();
        LinearLayout head = horizontal();
        for (int i = 0; i < headers.length; i++) {
            TextView cell = text(headers[i], 10, Color.WHITE, true); cell.setGravity(Gravity.CENTER); cell.setPadding(dp(3), dp(9), dp(3), dp(9));
            cell.setBackground(shape(navy, 2, Color.WHITE));
            head.addView(cell, new LinearLayout.LayoutParams(dp(widths[i]), -2));
        }
        table.addView(head);
        double runR = openingR, runP = openingP;
        addLedgerStatementRow(table, "OPENING", "Opening Balance", 0, 0, runR-runP, widths, true);
        ArrayList<JSONObject> txns = getLedgerTransactionsSorted(customerId);
        for (JSONObject t : txns) {
            double before = runR - runP;
            double[] next = applyLedgerTransaction(runR, runP, t);
            runR = next[0]; runP = next[1];
            double after = runR - runP;
            double delta = after - before;
            double debit = Math.max(0, delta);
            double credit = Math.max(0, -delta);
            String particulars = t.optString("REMARKS").trim();
            if (particulars.isEmpty()) particulars = t.optString("TYPE");
            addLedgerStatementRow(table, displayDate(t.optString("DATE")), particulars, debit, credit, after, widths, false);
        }
        HorizontalScrollView horizontal = new HorizontalScrollView(this);
        horizontal.setHorizontalScrollBarEnabled(true); horizontal.addView(table);
        root.addView(horizontal);

        LinearLayout actions = horizontal();
        String[] actionLabels = {"＋\nADD ENTRY", "✎\nEDIT", "▣\nDELETE", "EXCEL", "PDF"};
        int[] actionColors = {Color.rgb(0,150,45), Color.rgb(0,75,160), Color.rgb(195,25,35), Color.rgb(0,95,145), Color.rgb(0,75,145)};
        Runnable[] actionRun = {() -> showLedgerTransactionForm(customerId), () -> {
            ArrayList<JSONObject> list = getLedgerTransactionsSorted(customerId);
            if (list.isEmpty()) { toast("EDIT करने के लिए ENTRY नहीं है"); return; }
            String[] options = new String[list.size()];
            for (int k=0;k<list.size();k++) options[k] = displayDate(list.get(k).optString("DATE"))+"  "+list.get(k).optString("TYPE");
            new AlertDialog.Builder(this).setTitle("EDIT ENTRY").setItems(options,(d,k)->showLedgerTransactionForm(customerId,list.get(k).optString("ID"))).show();
        }, () -> {
            ArrayList<JSONObject> list = getLedgerTransactionsSorted(customerId);
            if (list.isEmpty()) { toast("DELETE करने के लिए ENTRY नहीं है"); return; }
            String[] options = new String[list.size()];
            for (int k=0;k<list.size();k++) options[k] = displayDate(list.get(k).optString("DATE"))+"  "+list.get(k).optString("TYPE");
            new AlertDialog.Builder(this).setTitle("DELETE ENTRY").setItems(options,(d,k)->confirmDeleteLedgerTransaction(customerId,list.get(k).optString("ID"))).show();
        }, this::exportLedgerCsv, this::exportLedgerPdf};
        for (int i=0;i<actionLabels.length;i++) {
            Button b = smallButton(actionLabels[i]); b.setTextColor(Color.WHITE); b.setTextSize(10); b.setMinHeight(dp(68)); b.setBackground(shape(actionColors[i], 12, Color.rgb(80,180,235)));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(70), 1); lp.setMargins(dp(2), dp(8), dp(2), dp(4)); actions.addView(b,lp);
            final int index=i; b.setOnClickListener(v -> actionRun[index].run());
        }
        root.addView(actions);
        addButton(root, "BACK TO CUSTOMER LIST", gold, this::showLedgerCustomers);
    }

    private void addLedgerStatementRow(LinearLayout table, String date, String particulars,
            double debit, double credit, double balance, int[] widths, boolean opening) {
        LinearLayout row = horizontal();
        String[] values = {date, particulars, debit == 0 ? "-" : String.format(Locale.US,"%.2f",debit),
                credit == 0 ? "-" : String.format(Locale.US,"%.2f",credit), String.format(Locale.US,"%.2f",balance)};
        for (int i=0;i<values.length;i++) {
            int bg = (i==4) ? Color.rgb(225,250,225) : (opening ? Color.rgb(240,247,255) : Color.WHITE);
            TextView cell = text(values[i], 10, i==2 && debit>0 ? Color.rgb(190,30,30) : (i==3 && credit>0 ? Color.rgb(0,120,45) : navy), true);
            cell.setGravity(i==1 ? Gravity.CENTER_VERTICAL|Gravity.LEFT : Gravity.CENTER);
            cell.setPadding(dp(4), dp(8), dp(4), dp(8)); cell.setBackground(shape(bg, 1, Color.rgb(175,190,210)));
            row.addView(cell, new LinearLayout.LayoutParams(dp(widths[i]), -2));
        }
        table.addView(row);
    }

    private void showLedgerTransactionForm(String customerId) {
        showLedgerTransactionForm(customerId, "");
    }

    private void showLedgerTransactionForm(String customerId, String transactionId) {
        JSONObject editingTransaction = null;
        if (transactionId != null && !transactionId.isEmpty()) {
            for (int i = 0; i < ledgerTransactions.length(); i++) {
                JSONObject candidate = ledgerTransactions.optJSONObject(i);
                if (candidate != null && transactionId.equals(candidate.optString("ID"))) {
                    editingTransaction = candidate;
                    break;
                }
            }
        }
        final JSONObject existingTransaction = editingTransaction;
        currentPage = "LEDGER_TXN";
        pageBase(existingTransaction == null ? "NEW LEDGER TRANSACTION" : "EDIT LEDGER TRANSACTION");
        Spinner type = new Spinner(this);
        String[] types = {"ADD RECEIVABLE", "PAYMENT RECEIVED", "ADVANCE RECEIVED", "ADD PAYABLE", "PAYMENT / REFUND PAID", "ADVANCE ADJUSTED", "PAYMENT PAID"};
        type.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, types));
        EditText amount = edit("AMOUNT"); amount.setInputType(8194);
        EditText remarks = edit("REMARKS"); remarks.setFilters(new InputFilter[]{new InputFilter.AllCaps()}); remarks.setSingleLine(false); remarks.setMinLines(2);
        final Calendar date = Calendar.getInstance();
        if (existingTransaction != null) {
            String iso = normalizeDate(existingTransaction.optString("DATE"));
            if (!iso.isEmpty()) {
                String[] parts = iso.split("-");
                date.set(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]) - 1, Integer.parseInt(parts[2]));
            }
        }
        TextView dateText = text("DATE: " + String.format(Locale.US, "%02d-%02d-%04d", date.get(Calendar.DAY_OF_MONTH), date.get(Calendar.MONTH)+1, date.get(Calendar.YEAR)), 14, navy, true);
        addButton(root, "CHOOSE DATE", navy, () -> new DatePickerDialog(this, (v,y,m,d) -> { date.set(y,m,d); dateText.setText("DATE: " + String.format(Locale.US, "%02d-%02d-%04d", d,m+1,y)); }, date.get(Calendar.YEAR), date.get(Calendar.MONTH), date.get(Calendar.DAY_OF_MONTH)).show());
        root.addView(dateText); root.addView(text("TRANSACTION TYPE", 12, navy, true)); root.addView(type);
        root.addView(text("AMOUNT", 12, navy, true)); root.addView(amount);
        root.addView(text("REMARKS", 12, navy, true)); root.addView(remarks);
        if (existingTransaction != null) {
            for (int i = 0; i < types.length; i++) {
                if (types[i].equals(existingTransaction.optString("TYPE"))) type.setSelection(i);
            }
            amount.setText(existingTransaction.optString("AMOUNT"));
            remarks.setText(existingTransaction.optString("REMARKS"));
        }
        addButton(root, "SAVE TRANSACTION", Color.rgb(0, 130, 90), () -> {
            String amountText = amount.getText().toString().trim();
            if (amountText.isEmpty() || !validNonNegativeMoney(amountText)) {
                amount.setError("VALID AMOUNT REQUIRED");
                return;
            }
            double value = number(amountText);
            if (Double.isNaN(value) || Double.isInfinite(value) || value <= 0) {
                amount.setError("AMOUNT MUST BE GREATER THAN ZERO");
                return;
            }
            try {
                JSONObject t = existingTransaction == null ? new JSONObject() : existingTransaction;
                if (existingTransaction == null) t.put("ID", String.valueOf(System.currentTimeMillis()));
                t.put("CUSTOMER_ID", customerId);
                t.put("DATE", String.format(Locale.US, "%04d-%02d-%02d", date.get(Calendar.YEAR), date.get(Calendar.MONTH)+1, date.get(Calendar.DAY_OF_MONTH)));
                t.put("TYPE", types[type.getSelectedItemPosition()]);
                t.put("AMOUNT", String.valueOf(value));
                t.put("REMARKS", remarks.getText().toString().trim().toUpperCase(Locale.ROOT));
                if (existingTransaction == null) ledgerTransactions.put(t);
                saveLedger();
                toast(existingTransaction == null ? "LEDGER TRANSACTION SAVED" : "LEDGER TRANSACTION UPDATED");
                showLedgerDetail(customerId);
            } catch (Exception e) { toast("SAVE ERROR: " + e.getMessage()); }
        });
        addButton(root, "CANCEL", gold, () -> showLedgerDetail(customerId));
    }

    private void confirmDeleteLedgerTransaction(String customerId, String transactionId) {
        new AlertDialog.Builder(this).setTitle("DELETE TRANSACTION?")
                .setMessage("यह Ledger transaction हमेशा के लिए हट जाएगा।")
                .setNegativeButton("CANCEL", null)
                .setPositiveButton("DELETE", (dialog, which) -> {
                    JSONArray updated = new JSONArray();
                    for (int i = 0; i < ledgerTransactions.length(); i++) {
                        JSONObject t = ledgerTransactions.optJSONObject(i);
                        if (t == null || !transactionId.equals(t.optString("ID"))) updated.put(ledgerTransactions.opt(i));
                    }
                    ledgerTransactions = updated;
                    saveLedger();
                    toast("LEDGER TRANSACTION DELETED");
                    showLedgerDetail(customerId);
                }).show();
    }

    private void exportLedgerCsv() {
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT); i.addCategory(Intent.CATEGORY_OPENABLE); i.setType("text/csv");
        i.putExtra(Intent.EXTRA_TITLE, "VIPIN_CUSTOMER_LEDGER.csv"); startActivityForResult(i, REQ_LEDGER_CSV);
    }

    private void writeLedgerCsv(Uri uri) {
        try {
            OutputStream out = getContentResolver().openOutputStream(uri);
            if (out == null) throw new IOException("File open failed");
            OutputStreamWriter w = new OutputStreamWriter(out, "UTF-8");
            JSONObject a = ledgerAccount(activeLedgerCustomerId);
            String customer = a == null ? "" : a.optString("NAME");
            double runR = a == null ? 0 : number(a.optString("OPENING_RECEIVABLE", "0"));
            double runP = a == null ? 0 : number(a.optString("OPENING_PAYABLE", "0"));
            w.write("\uFEFFCUSTOMER,DATE,TRANSACTION TYPE,AMOUNT,RECEIVABLE BALANCE,PAYABLE BALANCE,REMARKS\n");
            w.write(csv(customer) + ",OPENING BALANCE,OPENING," + csv("0") + "," + csv(String.valueOf(runR)) + "," + csv(String.valueOf(runP)) + ",\n");
            for (JSONObject t : getLedgerTransactionsSorted(activeLedgerCustomerId)) {
                double[] next = applyLedgerTransaction(runR, runP, t);
                runR = next[0]; runP = next[1];
                w.write(csv(customer) + "," + csv(displayDate(t.optString("DATE"))) + "," + csv(t.optString("TYPE")) + ","
                        + csv(t.optString("AMOUNT")) + "," + csv(String.valueOf(runR)) + "," + csv(String.valueOf(runP)) + ","
                        + csv(t.optString("REMARKS")) + "\n");
            }
            w.flush();
            w.close();
            toast("LEDGER EXCEL FILE SAVED");
        } catch (Exception e) {
            toast("EXPORT ERROR: " + e.getMessage());
        }
    }

    private void exportLedgerPdf() {
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT); i.addCategory(Intent.CATEGORY_OPENABLE); i.setType("application/pdf");
        i.putExtra(Intent.EXTRA_TITLE, "VIPIN_CUSTOMER_LEDGER.pdf"); startActivityForResult(i, REQ_LEDGER_PDF);
    }

    private void writeLedgerPdf(Uri uri) {
        PdfDocument doc = new PdfDocument();
        OutputStream out = null;
        final int pageWidth = 842, pageHeight = 595;
        final int left = 24, right = 24, bottom = 28;
        final float[] widths = {85f, 115f, 105f, 90f, 105f, 260f};
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        PdfDocument.Page page = null;
        int pageNo = 0;
        int y = 0;
        JSONObject account = ledgerAccount(activeLedgerCustomerId);
        String customerName = account == null ? "" : account.optString("NAME");
        String mobile = account == null ? "" : account.optString("MOBILE");
        double runR = account == null ? 0 : number(account.optString("OPENING_RECEIVABLE", "0"));
        double runP = account == null ? 0 : number(account.optString("OPENING_PAYABLE", "0"));

        try {
            ArrayList<JSONObject> txns = getLedgerTransactionsSorted(activeLedgerCustomerId);
            // Customer title appears on page one; table column labels repeat on continuation pages.
            for (int rowIndex = -1; rowIndex < txns.size(); rowIndex++) {
                JSONObject t = rowIndex < 0 ? null : txns.get(rowIndex);
                if (page == null || y > pageHeight - bottom - 32) {
                    if (page != null) {
                        paint.setColor(navy);
                        paint.setTypeface(Typeface.DEFAULT_BOLD);
                        paint.setTextSize(8);
                        page.getCanvas().drawText("PAGE " + pageNo, pageWidth - right - 45, pageHeight - 12, paint);
                        doc.finishPage(page);
                    }
                    pageNo++;
                    page = doc.startPage(new PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNo).create());
                    Canvas canvas = page.getCanvas();
                    canvas.drawColor(Color.WHITE);
                    y = 26;
                    if (pageNo == 1) {
                        paint.setColor(navy);
                        paint.setTypeface(Typeface.DEFAULT_BOLD);
                        paint.setTextSize(13);
                        canvas.drawText("VIPIN SERVICE CRM - CUSTOMER LEDGER", left, y, paint);
                        y += 18;
                        paint.setTypeface(Typeface.DEFAULT);
                        paint.setTextSize(9);
                        canvas.drawText("CUSTOMER: " + customerName + "    MOBILE: " + mobile, left, y, paint);
                        y += 17;
                        canvas.drawText("OPENING RECEIVABLE: " + money(runR) + "    OPENING PAYABLE: " + money(runP), left, y, paint);
                        y += 18;
                    } else {
                        // Keep continuation pages compact; table column labels are drawn below.
                        y = 26;
                    }
                    // Repeat table headings on every page so continuation rows remain readable.
                    String[] heads = {"DATE", "TYPE", "AMOUNT", "RECEIVABLE", "PAYABLE", "REMARKS"};
                    float x = left;
                    for (int c = 0; c < 6; c++) {
                        paint.setColor(Color.rgb(8, 35, 78));
                        page.getCanvas().drawRect(x, y, x + widths[c], y + 20, paint);
                        paint.setColor(Color.WHITE);
                        paint.setTypeface(Typeface.DEFAULT_BOLD);
                        paint.setTextSize(7);
                        page.getCanvas().drawText(heads[c], x + 4, y + 13, paint);
                        x += widths[c];
                    }
                    y += 22;
                }

                String[] values;
                if (t == null) {
                    values = new String[]{"OPENING", "BALANCE", "—", money(runR), money(runP), "Opening balance"};
                } else {
                    double[] next = applyLedgerTransaction(runR, runP, t);
                    runR = next[0];
                    runP = next[1];
                    values = new String[]{displayDate(t.optString("DATE")), t.optString("TYPE"),
                            money(number(t.optString("AMOUNT"))), money(runR), money(runP),
                            t.optString("REMARKS")};
                }
                float x = left;
                for (int c = 0; c < 6; c++) {
                    paint.setColor((rowIndex % 2 == 0) ? Color.rgb(235, 244, 255) : Color.WHITE);
                    page.getCanvas().drawRect(x, y, x + widths[c], y + 24, paint);
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeWidth(0.5f);
                    paint.setColor(Color.rgb(175, 190, 210));
                    page.getCanvas().drawRect(x, y, x + widths[c], y + 24, paint);
                    paint.setStyle(Paint.Style.FILL);
                    paint.setColor(Color.DKGRAY);
                    paint.setTypeface(Typeface.DEFAULT);
                    paint.setTextSize(7);
                    String value = values[c] == null ? "" : values[c].replace('\n', ' ');
                    while (paint.measureText(value) > widths[c] - 8 && value.length() > 3) {
                        value = value.substring(0, value.length() - 2);
                    }
                    page.getCanvas().drawText(value, x + 4, y + 15, paint);
                    x += widths[c];
                }
                y += 25;
            }

            if (page != null) {
                paint.setColor(navy);
                paint.setTypeface(Typeface.DEFAULT_BOLD);
                paint.setTextSize(8);
                page.getCanvas().drawText("PAGE " + pageNo, pageWidth - right - 45, pageHeight - 12, paint);
                doc.finishPage(page);
                page = null;
            }
            out = getContentResolver().openOutputStream(uri);
            if (out == null) throw new IOException("PDF open failed");
            doc.writeTo(out);
            out.flush();
            toast("LEDGER PDF SAVED");
        } catch (Exception e) {
            if (page != null) {
                try { doc.finishPage(page); } catch (Exception ignored) { }
            }
            toast("PDF ERROR: " + e.getMessage());
        } finally {
            try { if (out != null) out.close(); } catch (Exception ignored) { }
            doc.close();
        }
    }

    // DATE AND AMOUNT HELPERS
    private String normalizeDate(String value) {
        if (value == null) return "";
        String s = value.trim();
        String y = "", m = "", d = "";
        if (s.matches("\\d{4}-\\d{2}-\\d{2}")) {
            String[] p = s.split("-");
            y = p[0]; m = p[1]; d = p[2];
        } else if (s.matches("\\d{2}-\\d{2}-\\d{4}")) {
            String[] p = s.split("-");
            d = p[0]; m = p[1]; y = p[2];
        } else if (s.matches("\\d{2}/\\d{2}/\\d{4}")) {
            String[] p = s.split("/");
            d = p[0]; m = p[1]; y = p[2];
        } else {
            return "";
        }
        try {
            int yi = Integer.parseInt(y), mi = Integer.parseInt(m), di = Integer.parseInt(d);
            Calendar c = Calendar.getInstance();
            c.setLenient(false);
            c.clear();
            c.set(yi, mi - 1, di);
            c.getTime();
            return String.format(Locale.US, "%04d-%02d-%02d", yi, mi, di);
        } catch (Exception e) {
            return "";
        }
    }

    private String displayDate(String value) {
        String iso = normalizeDate(value);
        if (iso.isEmpty()) return value == null ? "" : value;
        String[] p = iso.split("-");
        return p[2] + "-" + p[1] + "-" + p[0];
    }

    private String readMoneyField(JSONObject record, String field) {
        if (record == null) return "0";
        if ("TOTAL AMOUNT".equals(field)) return record.optString("TOTAL AMOUNT", record.optString("AMOUNT", "0"));
        return record.optString(field, "0");
    }

    private double number(String s) {
        try {
            if (s == null) return 0;
            String cleaned = s.replace(",", "").replace("₹", "")
                    .replace("Rs.", "").replace("RS.", "").trim();
            if (cleaned.isEmpty()) return 0;
            double parsed = Double.parseDouble(cleaned);
            return (Double.isNaN(parsed) || Double.isInfinite(parsed)) ? 0 : parsed;
        } catch (Exception e) {
            return 0;
        }
    }

    private String money(double value) {
        return String.format(Locale.US, "₹ %.2f", value);
    }

    private boolean validNonNegativeMoney(String value) {
        if (value == null || value.trim().isEmpty()) return true;
        try {
            String cleaned = value.replace(",", "").replace("₹", "")
                    .replace("Rs.", "").replace("RS.", "").trim();
            double parsed = Double.parseDouble(cleaned);
            return !Double.isNaN(parsed) && !Double.isInfinite(parsed) && parsed >= 0;
        } catch (Exception e) {
            return false;
        }
    }

    private double[] calculateTotals(String month, String year) {
        double[] totals = new double[MONEY_FIELDS.length];
        for (int i = 0; i < records.length(); i++) {
            JSONObject r = records.optJSONObject(i);
            if (r == null) continue;
            String date = normalizeDate(r.optString("DATE"));
            if (date.isEmpty()) continue;
            if (month != null && !"ALL".equals(month) && !date.substring(5, 7).equals(month)) continue;
            if (year != null && !"ALL".equals(year) && !date.startsWith(year + "-")) continue;
            for (int j = 0; j < MONEY_FIELDS.length; j++)
                totals[j] += number(readMoneyField(r, MONEY_FIELDS[j]));
        }
        return totals;
    }

    private void addTotalGrid(LinearLayout parent, double[] totals) {
        int[] c1 = {Color.rgb(0,125,255), Color.rgb(0,170,145), Color.rgb(105,35,230),
                Color.rgb(255,105,0), Color.rgb(210,65,100), Color.rgb(35,105,160)};
        int[] c2 = {Color.rgb(0,180,255), Color.rgb(0,195,160), Color.rgb(150,55,255),
                Color.rgb(255,175,0), Color.rgb(245,100,130), Color.rgb(70,155,210)};
        for (int row = 0; row < 3; row++) {
            LinearLayout line = horizontal();
            for (int col = 0; col < 2; col++) {
                int i = row * 2 + col;
                LinearLayout card = vertical();
                card.setGravity(Gravity.CENTER);
                card.setPadding(dp(5), dp(9), dp(5), dp(9));
                card.setBackground(gradient(c1[i], c2[i], 14));
                TextView name = text(MONEY_FIELDS[i], 10, Color.WHITE, true);
                name.setGravity(Gravity.CENTER);
                TextView value = text(money(totals[i]), 15, Color.WHITE, true);
                value.setGravity(Gravity.CENTER);
                card.addView(name);
                card.addView(value);
                LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, dp(82), 1);
                cp.setMargins(dp(3), dp(3), dp(3), dp(3));
                line.addView(card, cp);
            }
            parent.addView(line);
        }
    }

    // OFFLINE CUSTOMER REMINDERS
    private void showReminderForm() {
    showReminderForm("");
}

private void showReminderForm(String reminderId) {
    int editIndex = reminderId.isEmpty()
            ? -1 : findReminderIndex(reminderId);

    JSONObject old = editIndex >= 0
            ? reminders.optJSONObject(editIndex) : null;

    currentPage = "REMINDERS";
    pageBase(old == null ? "CUSTOMER REMINDERS" : "EDIT REMINDER");

    root.addView(text("REMINDER TYPE", 13, navy, true));
    Spinner typeSpinner = new Spinner(this);

    String[] types = {
            "AMC RENEWAL REMINDER",
            "PAYMENT / COLLECTION REMINDER",
            "CUSTOMER SERVICE REMINDER"
    };

    typeSpinner.setAdapter(new ArrayAdapter<>(
            this, android.R.layout.simple_spinner_dropdown_item, types));
    root.addView(typeSpinner);

    root.addView(text("CUSTOMER NAME", 13, navy, true));
    EditText customer = edit("ENTER CUSTOMER NAME");
    customer.setFilters(new InputFilter[]{new InputFilter.AllCaps()});
    root.addView(customer);

    root.addView(text("MOBILE NUMBER", 13, navy, true));
    EditText mobile = edit("ENTER MOBILE NUMBER");
    mobile.setInputType(3);
    root.addView(mobile);

    root.addView(text("REMINDER DETAILS", 13, navy, true));
    EditText details = edit("REMINDER DETAILS");
    details.setFilters(new InputFilter[]{new InputFilter.AllCaps()});
    details.setSingleLine(false);
    details.setMinLines(2);
    root.addView(details);

    Calendar selected = Calendar.getInstance();

    if (old != null) {
        customer.setText(old.optString("CUSTOMER"));
        mobile.setText(old.optString("MOBILE"));
        details.setText(old.optString("DETAILS"));

        for (int i = 0; i < types.length; i++) {
            if (types[i].equals(old.optString("TYPE"))) {
                typeSpinner.setSelection(i);
                break;
            }
        }

        selected.setTimeInMillis(old.optLong("TIME"));
    }

    TextView dateLabel = text("DATE: " +
            new java.text.SimpleDateFormat(
                    "dd-MM-yyyy", Locale.getDefault())
                    .format(selected.getTime()), 15, ink, true);

    TextView timeLabel = text("TIME: " +
            new java.text.SimpleDateFormat(
                    "HH:mm", Locale.getDefault())
                    .format(selected.getTime()), 15, ink, true);

    addButton(root, "CHOOSE REMINDER DATE", navy, () ->
            new DatePickerDialog(this, (v, y, m, d) -> {
                selected.set(Calendar.YEAR, y);
                selected.set(Calendar.MONTH, m);
                selected.set(Calendar.DAY_OF_MONTH, d);

                dateLabel.setText("DATE: " +
                        String.format(Locale.US,
                                "%02d-%02d-%04d", d, m + 1, y));
            }, selected.get(Calendar.YEAR),
                    selected.get(Calendar.MONTH),
                    selected.get(Calendar.DAY_OF_MONTH)).show());

    root.addView(dateLabel);

    addButton(root, "CHOOSE REMINDER TIME", navy, () ->
            new TimePickerDialog(this, (v, h, m) -> {
                selected.set(Calendar.HOUR_OF_DAY, h);
                selected.set(Calendar.MINUTE, m);
                selected.set(Calendar.SECOND, 0);
                selected.set(Calendar.MILLISECOND, 0);

                timeLabel.setText("TIME: " +
                        String.format(Locale.US, "%02d:%02d", h, m));
            }, selected.get(Calendar.HOUR_OF_DAY),
                    selected.get(Calendar.MINUTE), true).show());

    root.addView(timeLabel);

    addButton(root, old == null
            ? "SAVE & SET REMINDER"
            : "UPDATE REMINDER", Color.rgb(0,130,95), () -> {

        String name = customer.getText().toString()
                .trim().toUpperCase(Locale.ROOT);
        String phone = mobile.getText().toString().trim();
        String note = details.getText().toString()
                .trim().toUpperCase(Locale.ROOT);

        if (name.isEmpty()) {
            customer.setError("CUSTOMER NAME REQUIRED");
            return;
        }

        long when = selected.getTimeInMillis();

        if (when <= System.currentTimeMillis()) {
            toast("FUTURE DATE AND TIME SELECT करें");
            return;
        }

        String type = types[typeSpinner.getSelectedItemPosition()];

        if (old == null) {
            scheduleCustomerReminder(type, name, phone, note, when);
        } else {
            try {
                cancelReminderAlarm(old);

                old.put("TYPE", type);
                old.put("CUSTOMER", name);
                old.put("MOBILE", phone);
                old.put("DETAILS", note);
                old.put("TIME", when);
                old.put("DONE", false);
                old.put("FIRED", false);

                saveReminders();
                scheduleSavedReminder(old);

                toast("REMINDER UPDATED");
                showReminderList();

            } catch (Exception e) {
                toast("UPDATE ERROR: " + e.getMessage());
            }
        }
    });

    addButton(root, "VIEW SAVED REMINDERS", Color.rgb(0,105,150),
            this::showReminderList);
    addButton(root, "BACK TO HOME", gold, this::showHome);
}

    private void scheduleCustomerReminder(String type, String customer, String mobile, String details, long when) {
        try {
            AlarmManager alarm = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
            if (alarm == null) { toast("ALARM SERVICE उपलब्ध नहीं है"); return; }

            long id = System.currentTimeMillis();
            while (findReminderIndex(String.valueOf(id)) >= 0) id++;

            JSONObject item = new JSONObject();
            item.put("ID", id);
            item.put("TYPE", type);
            item.put("CUSTOMER", customer);
            item.put("MOBILE", mobile);
            item.put("DETAILS", details);
            item.put("TIME", when);
            item.put("DONE", false);
            item.put("FIRED", false);

            reminders.put(item);
            saveReminders();
            scheduleSavedReminder(item);

            if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 8101);
            }
            toast("REMINDER SAVED & SET SUCCESSFULLY");
            showReminderList();
        } catch (Exception e) {
            Toast.makeText(this, "REMINDER ERROR: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void showReminderList() {
        loadReminders();
        currentPage = "REMINDER_LIST";
        pageBase("SAVED CUSTOMER REMINDERS");

        if (reminders.length() == 0) {
            root.addView(text("NO REMINDERS SAVED", 15, ink, true));
        } else {
            for (int i = reminders.length() - 1; i >= 0; i--) {
                JSONObject item = reminders.optJSONObject(i);
                if (item == null) continue;
                final String id = item.optString("ID");
                final boolean done = item.optBoolean("DONE", false);
                final boolean fired = item.optBoolean("FIRED", false);

                LinearLayout card = vertical();
                card.setPadding(dp(12), dp(12), dp(12), dp(12));
                card.setBackground(shape(Color.WHITE, 14, Color.rgb(210,220,235)));
                LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2);
                cp.bottomMargin = dp(10);
                root.addView(card, cp);

                card.addView(text(item.optString("TYPE"), 16, navy, true));
                card.addView(text("CUSTOMER: " + item.optString("CUSTOMER"), 14, ink, true));
                card.addView(text("MOBILE: " + item.optString("MOBILE"), 13, ink, false));
                card.addView(text("DETAILS: " + item.optString("DETAILS"), 13, ink, false));
                String dateTime = new java.text.SimpleDateFormat("dd-MM-yyyy hh:mm a", Locale.getDefault())
                        .format(new java.util.Date(item.optLong("TIME", 0L)));
                card.addView(text("DATE & TIME: " + dateTime, 13, ink, false));

                String status = done ? "COMPLETED" : (fired ? "NOTIFICATION SENT" :
                        (item.optLong("TIME", 0L) < System.currentTimeMillis() ? "OVERDUE" : "PENDING"));
                card.addView(text("STATUS: " + status, 13,
                        done ? Color.rgb(0,130,75) : gold, true));
                addButton(card, "EDIT REMINDER", Color.rgb(40, 100, 180),
        () -> showReminderForm(id));
                addButton(card, "COPY REMINDER", Color.rgb(45, 105, 180),
        () -> copyReminder(item));

                if (!done) {
                    addButton(card, "MARK COMPLETE", Color.rgb(0,130,85), () -> completeReminder(id));
                }
                addButton(card, "DELETE REMINDER", Color.rgb(170,45,55), () -> confirmDeleteReminder(id));
            }
        }

        addButton(root, "＋ NEW REMINDER", Color.rgb(0,105,150), this::showReminderForm);
        addButton(root, "BACK TO HOME", gold, this::showHome);
    }
private void copyReminder(JSONObject item) {
    if (item == null) return;

    String copyText =
            "VIPIN SERVICE CRM REMINDER\n"
            + "TYPE: " + item.optString("TYPE") + "\n"
            + "CUSTOMER: " + item.optString("CUSTOMER") + "\n"
            + "MOBILE: " + item.optString("MOBILE") + "\n"
            + "DETAILS: " + item.optString("DETAILS") + "\n"
            + "DATE: " + new java.text.SimpleDateFormat(
                    "dd-MM-yyyy hh:mm a", Locale.getDefault())
                    .format(new java.util.Date(item.optLong("TIME", 0L)));

    ClipboardManager clipboard =
            (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);

    if (clipboard != null) {
        clipboard.setPrimaryClip(
                ClipData.newPlainText("REMINDER", copyText));
        toast("REMINDER COPIED");
    }
}
    private void completeReminder(String id) {
        int index = findReminderIndex(id);
        if (index < 0) return;
        JSONObject item = reminders.optJSONObject(index);
        if (item == null) return;
        try {
            item.put("DONE", true);
            cancelReminderAlarm(item);
            saveReminders();
            toast("REMINDER MARKED COMPLETE");
            showReminderList();
        } catch (Exception e) {
            toast("ERROR: " + e.getMessage());
        }
    }

    private void confirmDeleteReminder(String id) {
        new AlertDialog.Builder(this)
                .setTitle("DELETE REMINDER?")
                .setMessage("क्या आप यह Reminder हमेशा के लिए हटाना चाहते हैं?")
                .setNegativeButton("CANCEL", null)
                .setPositiveButton("DELETE", (dialog, which) -> {
                    int index = findReminderIndex(id);
                    if (index < 0) return;
                    JSONObject item = reminders.optJSONObject(index);
                    cancelReminderAlarm(item);
                    JSONArray updated = new JSONArray();
                    for (int i = 0; i < reminders.length(); i++) {
                        if (i != index) updated.put(reminders.opt(i));
                    }
                    reminders = updated;
                    saveReminders();
                    showReminderList();
                }).show();
    }

    // ADD / EDIT RECORD
    private void showEntry() { showEntry("ALL"); }

    private void showEntry(String mode) {
        entryMode = mode == null ? "ALL" : mode;
        currentPage = "ENTRY";
        if (editing < 0) { photoUris = new String[3]; pdfUri = ""; }
        inputs = new EditText[16];
        fieldGroups = new LinearLayout[16];
        paymentSpinner = null;
        String entryTitle = "AMC".equals(entryMode) ? "⚒  AMC ENTRY"
                : ("COLLECTION".equals(entryMode) ? "🪙  COLLECTION ENTRY" : "NEW SERVICE RECORD");
        pageBase(editing >= 0 ? "EDIT SERVICE RECORD" : entryTitle);

        LinearLayout formCard = vertical();
        formCard.setPadding(dp(12), dp(10), dp(12), dp(12));
        formCard.setBackground(shape(Color.WHITE, 18, Color.rgb(105, 175, 225)));
        root.addView(formCard);

        if ("AMC".equals(entryMode) || "COLLECTION".equals(entryMode)) {
            LinearLayout detailBand = horizontal();
            detailBand.setPadding(dp(12), dp(10), dp(12), dp(10));
            detailBand.setBackground(gradient("AMC".equals(entryMode) ? Color.rgb(0, 75, 165) : Color.rgb(0, 115, 90),
                    "AMC".equals(entryMode) ? Color.rgb(0, 145, 220) : Color.rgb(0, 165, 125), 12));
            TextView detailTitle = text("AMC".equals(entryMode) ? "🛡  AMC DETAILS" : "💰  COLLECTION DETAILS", 14, Color.WHITE, true);
            detailBand.addView(detailTitle);
            formCard.addView(detailBand);
        }

        for (int i = 0; i < FIELDS.length; i++) {
            LinearLayout group = vertical();
            fieldGroups[i] = group;
            LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(-1, -2);
            gp.topMargin = dp(5);
            formCard.addView(group, gp);
            // AMC entry hides only collection-specific fields; collection entry hides
            // only AMC-specific fields. Shared totals, spare, warranty, net and payment
            // fields remain visible in both forms.
            boolean hideForMode = ("AMC".equals(entryMode) && (i == 2 || i == 5))
                    || ("COLLECTION".equals(entryMode) && (i == 1 || i == 4));
            if (hideForMode) continue;
            String fieldLabel = FIELDS[i];
            if (i == 1) fieldLabel = "AMC BILL NUMBER";
            else if (i == 2) fieldLabel = "COLLECTION BILL NUMBER";
            else if (i == 4) fieldLabel = "AMC AMOUNT";
            else if (i == 5) fieldLabel = "COLLECTION AMOUNT";
            TextView label = text(fieldLabel, 12, navy, true);
            label.setPadding(dp(2), dp(5), dp(2), dp(3));
            group.addView(label);
            if (i == 14) {
                paymentSpinner = new Spinner(this);
                ArrayAdapter<String> a = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, PAYMENTS);
                paymentSpinner.setAdapter(a);
                group.addView(paymentSpinner);
            } else {
                EditText e = edit(FIELDS[i]);
                inputs[i] = e;
                e.setBackground(shape(Color.rgb(250, 253, 255), 12, Color.rgb(190, 205, 225)));
                e.setPadding(dp(13), dp(10), dp(13), dp(10));
                if (i == 0) {
                    e.setFocusable(false); e.setHint("▦  SELECT DATE"); e.setOnClickListener(v -> pickDate(e));
                } else {
                    e.setFilters(new InputFilter[]{new InputFilter.AllCaps()});
                    if (i == 4 || i == 5 || i == 10 || i == 11 || i == 12 || i == 13)
                        e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
                    if (i == 7) e.setInputType(android.text.InputType.TYPE_CLASS_PHONE);
                    if (i == 8 || i == 15) {
                        e.setSingleLine(false);
                        e.setMinLines(1);
                        e.setMaxLines(3);
                        e.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                                | android.text.InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
                                | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
                    }
                    e.setImeOptions(i == 15 ? EditorInfo.IME_ACTION_DONE : EditorInfo.IME_ACTION_NEXT);
                }
                group.addView(e, new LinearLayout.LayoutParams(-1, dp((i == 8 || i == 15) ? 58 : 50)));
                animateIn(e);
                if (i != 0) setupKeyboard(e, i);
            }
        }
        if (editing >= 0) fillEditRecord();
        addButton(root, "📷  ATTACH PHOTO (UP TO 3)", Color.rgb(65, 95, 145), this::choosePhoto);
        addButton(root, "📄  ATTACH PDF", Color.rgb(100, 70, 165), this::choosePDF);
        statusText = text(attachmentStatus(), 12, Color.GRAY, true);
        statusText.setPadding(0, dp(5), 0, dp(5)); root.addView(statusText);
        addButton(root, "💾  SAVE RECORD", Color.rgb(0, 145, 190), this::saveRecord);
        addButton(root, "←  CANCEL / BACK", navy, this::goBack);
    }

    private void setupKeyboard(EditText field, int index) {
        field.setOnFocusChangeListener((v, hasFocus) -> {
            if (hasFocus) scrollToInput(field);
        });
        field.setOnClickListener(v -> scrollToInput(field));
        field.setOnEditorActionListener((v, action, event) -> {
            boolean enter = event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER
                    && event.getAction() == KeyEvent.ACTION_DOWN;
            if (action == EditorInfo.IME_ACTION_NEXT || action == EditorInfo.IME_ACTION_DONE || enter) {
                int next = index + 1;
                while (next < FIELDS.length && (next == 0 || next == 14)) next++;
                if (next < FIELDS.length && inputs[next] != null) {
                    EditText nextField = inputs[next];
                    nextField.requestFocus();
                    nextField.postDelayed(() -> {
                        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
                        if (imm != null) imm.showSoftInput(nextField, InputMethodManager.SHOW_IMPLICIT);
                        scrollToInput(nextField);
                    }, 150);
                } else {
                    InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
                    if (imm != null) imm.hideSoftInputFromWindow(field.getWindowToken(), 0);
                    field.clearFocus();
                }
                return true;
            }
            return false;
        });
    }

    private void scrollToInput(EditText field) {
        if (pageScroll == null || field == null) return;

        // Move the whole active field group above the keyboard.
        int index = findInputIndex(field);
        final View target = index >= 0 && fieldGroups != null && fieldGroups[index] != null
                ? fieldGroups[index] : field;

        Runnable reveal = () -> {
            if (pageScroll == null || target.getWindowToken() == null) return;
            try {
                Rect visible = new Rect();
                getWindow().getDecorView().getWindowVisibleDisplayFrame(visible);

                int[] location = new int[2];
                target.getLocationOnScreen(location);
                int targetTop = location[1];
                int targetBottom = targetTop + target.getHeight();

                // Keep a safe gap above the keyboard, including Samsung IME.
                int safeTop = visible.top + dp(12);
                int safeBottom = visible.bottom - dp(115);
                int delta = 0;

                if (targetBottom > safeBottom) {
                    delta = targetBottom - safeBottom;
                } else if (targetTop < safeTop) {
                    delta = targetTop - safeTop;
                }
                if (delta != 0) pageScroll.smoothScrollBy(0, delta);
                field.requestRectangleOnScreen(
                        new Rect(0, 0, field.getWidth(), field.getHeight()), true);
            } catch (Exception ignored) { }
        };

        // Recheck after focus and after the keyboard has resized the window.
        pageScroll.post(reveal);
        pageScroll.postDelayed(reveal, 180);
        pageScroll.postDelayed(reveal, 420);
        pageScroll.postDelayed(reveal, 750);
    }

    private int findInputIndex(EditText field) {
        if (inputs == null) return -1;
        for (int i = 0; i < inputs.length; i++) if (inputs[i] == field) return i;
        return -1;
    }

    private void pickDate(EditText target) {
        Calendar c = Calendar.getInstance();
        String existing = normalizeDate(target.getText().toString());
        if (!existing.isEmpty()) {
            String[] p = existing.split("-");
            c.set(Integer.parseInt(p[0]), Integer.parseInt(p[1]) - 1, Integer.parseInt(p[2]));
        }
        new DatePickerDialog(this, (view, year, month, day) ->
                target.setText(String.format(Locale.US, "%02d-%02d-%04d", day, month + 1, year)),
                c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void fillEditRecord() {
        JSONObject r = records.optJSONObject(editing);
        if (r == null) return;
        for (int i = 0; i < FIELDS.length; i++) {
            if (i == 14) {
                String value = r.optString(FIELDS[i], "CASH");
                if (paymentSpinner != null) {
                    for (int j = 0; j < PAYMENTS.length; j++)
                        if (PAYMENTS[j].equals(value)) paymentSpinner.setSelection(j);
                }
            } else if (inputs[i] != null) {
                String value = i == 10 ? readMoneyField(r, "TOTAL AMOUNT") : r.optString(FIELDS[i]);
                inputs[i].setText(i == 0 ? displayDate(value) : value);
            }
        }
        for (int i = 0; i < 3; i++) photoUris[i] = r.optString("PHOTO" + (i + 1), "");
        pdfUri = r.optString("PDF", "");
    }

    // PHOTO / PDF ATTACHMENTS
    private void choosePhoto() {
        int slot = -1;
        for (int i = 0; i < 3; i++) {
            if (photoUris[i] == null || photoUris[i].isEmpty()) {
                slot = i;
                break;
            }
        }
        if (slot < 0) {
            new AlertDialog.Builder(this).setTitle("SELECT PHOTO SLOT")
                    .setItems(new String[]{"PHOTO 1", "PHOTO 2", "PHOTO 3"},
                            (d, which) -> openPhoto(which)).show();
        } else openPhoto(slot);
    }

    private void openPhoto(int slot) {
        photoSlot = slot;
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.setType("image/*");
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        startActivityForResult(intent, REQ_PHOTO);
    }

    private void choosePDF() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.setType("application/pdf");
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        startActivityForResult(intent, REQ_PDF);
    }

    private String attachmentStatus() {
        int count = 0;
        for (String s : photoUris) if (s != null && !s.isEmpty()) count++;
        return "PHOTOS: " + count + " / 3     PDF: "
                + ((pdfUri == null || pdfUri.isEmpty()) ? "NOT ATTACHED" : "ATTACHED");
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        if (requestCode == REQ_EXPORT) {
            try {
                int grantFlags = data.getFlags()
                        & (Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
                getContentResolver().takePersistableUriPermission(uri, grantFlags);
            } catch (Exception ignored) { }
            getSharedPreferences(PREF, MODE_PRIVATE).edit()
                    .putString(EXPORT_URI, uri.toString()).apply();
            writeCSV(uri);
            return;
        }
        if (requestCode == REQ_REPORT_PDF) {
            writeMonthlyPDF(uri);
            return;
        }
        if (requestCode == REQ_LEDGER_CSV) { writeLedgerCsv(uri); return; }
        if (requestCode == REQ_LEDGER_PDF) { writeLedgerPdf(uri); return; }
        try {
            getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (Exception ignored) { }
        if (requestCode == REQ_PHOTO) photoUris[photoSlot] = uri.toString();
        else if (requestCode == REQ_PDF) pdfUri = uri.toString();
        if (statusText != null) statusText.setText(attachmentStatus());
    }

    private boolean validateAmounts() {
        int[] indexes = {4, 5, 10, 11, 12, 13};
        for (int i : indexes) {
            if (inputs[i] == null) continue;
            String value = inputs[i].getText().toString().trim();
            if (!value.isEmpty()) {
                String cleaned = value.replace(",", "").replace("₹", "")
                        .replace("Rs.", "").replace("RS.", "").trim();
                try {
                    double parsed = Double.parseDouble(cleaned);
                    if (Double.isNaN(parsed) || Double.isInfinite(parsed) || parsed < 0) {
                        inputs[i].setError("रकम 0 या उससे अधिक होनी चाहिए");
                        inputs[i].requestFocus();
                        scrollToInput(inputs[i]);
                        return false;
                    }
                } catch (Exception e) {
                    inputs[i].setError("केवल सही नंबर लिखें");
                    inputs[i].requestFocus();
                    scrollToInput(inputs[i]);
                    return false;
                }
            }
        }
        return true;
    }
  private void saveRecord() {
        if (inputs[0] == null || normalizeDate(inputs[0].getText().toString()).isEmpty()) {
            toast("DATE सही तरीके से चुनें");
            if (inputs[0] != null) inputs[0].performClick();
            return;
        }
        if (!validateAmounts()) return;

        JSONObject r = new JSONObject();
        try {
            for (int i = 0; i < FIELDS.length; i++) {
                if (i == 14) {
                    Object selected = paymentSpinner == null ? null : paymentSpinner.getSelectedItem();
                    r.put(FIELDS[i], selected == null ? "CASH" : selected.toString().toUpperCase(Locale.ROOT));
                } else {
                    String value = inputs[i] == null ? "" : inputs[i].getText().toString().trim();
                    if (i == 0) value = normalizeDate(value);
                    else value = value.toUpperCase(Locale.ROOT);
                    r.put(FIELDS[i], value);
                }
            }
            for (int i = 0; i < 3; i++) r.put("PHOTO" + (i + 1), photoUris[i] == null ? "" : photoUris[i]);
            r.put("PDF", pdfUri == null ? "" : pdfUri);

            if (editing >= 0 && editing < records.length()) records.put(editing, r);
            else records.put(r);
            persist();
            editing = -1;
            entryFromRecords = false;
            hideKeyboard();
            toast("RECORD SAVED SUCCESSFULLY");
            showHome();
        } catch (Exception e) {
            Toast.makeText(this, "Save error: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void hideKeyboard() {
        try {
            InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null && getCurrentFocus() != null)
                imm.hideSoftInputFromWindow(getCurrentFocus().getWindowToken(), 0);
        } catch (Exception ignored) { }
    }

    // RECORD FILTERS
    private ArrayList<String> getYears() {
        TreeSet<String> found = new TreeSet<>(Collections.reverseOrder());
        for (int i = 0; i < records.length(); i++) {
            JSONObject r = records.optJSONObject(i);
            if (r == null) continue;
            String d = normalizeDate(r.optString("DATE"));
            if (!d.isEmpty()) found.add(d.substring(0, 4));
        }
        int now = Calendar.getInstance().get(Calendar.YEAR);
        found.add(String.valueOf(now));
        found.add(String.valueOf(now - 1));
        ArrayList<String> list = new ArrayList<>();
        list.add("ALL YEARS");
        list.addAll(found);
        return list;
    }

    private void setupMonthYearFilters(LinearLayout parent) {
        LinearLayout filters = horizontal();
        monthSpinner = new Spinner(this);
        yearSpinner = new Spinner(this);
        String[] months = {"ALL MONTHS", "01", "02", "03", "04", "05", "06",
                "07", "08", "09", "10", "11", "12"};
        monthSpinner.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, months));
        yearSpinner.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, getYears()));
        filters.addView(monthSpinner, new LinearLayout.LayoutParams(0, dp(40), 1));
        filters.addView(yearSpinner, new LinearLayout.LayoutParams(0, dp(40), 1));
        parent.addView(filters);
    }

    private boolean matchesDate(String value, String month, String year) {
        String d = normalizeDate(value);
        if (d.isEmpty()) return false;
        if (!"ALL MONTHS".equals(month) && !d.substring(5, 7).equals(month)) return false;
        if (!"ALL YEARS".equals(year) && !d.startsWith(year + "-")) return false;
        return true;
    }

    private void showRecords() {
        currentPage = "RECORDS";
        pageBase("SERVICE RECORDS");
        searchBox = edit("SEARCH: NAME / MOBILE / BILL / PRODUCT");
        root.addView(searchBox);
        setupMonthYearFilters(root);
        recordsLayout = vertical();
        root.addView(recordsLayout);

        searchBox.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            public void onTextChanged(CharSequence s, int start, int before, int count) { renderRecords(); }
            public void afterTextChanged(Editable e) { }
        });
        monthSpinner.setOnItemSelectedListener(new SimpleSelect(this::renderRecords));
        yearSpinner.setOnItemSelectedListener(new SimpleSelect(this::renderRecords));
        addButton(root, "BACK TO HOME", gold, this::showHome);
        renderRecords();
    }

    private class SimpleSelect implements AdapterView.OnItemSelectedListener {
        private final Runnable action;
        SimpleSelect(Runnable r) { action = r; }
        public void onItemSelected(AdapterView<?> p, View v, int pos, long id) { action.run(); }
        public void onNothingSelected(AdapterView<?> p) { }
    }

    private void renderRecords() {
        if (recordsLayout == null) return;
        recordsLayout.removeAllViews();
        String q = searchBox == null ? "" : searchBox.getText().toString().toLowerCase(Locale.ROOT).trim();
        String month = monthSpinner == null ? "ALL MONTHS" : monthSpinner.getSelectedItem().toString();
        String year = yearSpinner == null ? "ALL YEARS" : yearSpinner.getSelectedItem().toString();
        double[] totals = new double[MONEY_FIELDS.length];
        int shown = 0;

        for (int i = records.length() - 1; i >= 0; i--) {
            JSONObject r = records.optJSONObject(i);
            if (r == null || !matchesDate(r.optString("DATE"), month, year)) continue;
            StringBuilder all = new StringBuilder();
            for (String field : FIELDS) all.append(r.optString(field)).append(' ');
            if (!all.toString().toLowerCase(Locale.ROOT).contains(q)) continue;

            shown++;
            for (int j = 0; j < MONEY_FIELDS.length; j++)
                totals[j] += number(readMoneyField(r, MONEY_FIELDS[j]));

            final int index = i;
            LinearLayout card = vertical();
            card.setPadding(dp(12), dp(11), dp(12), dp(11));
            card.setBackground(shape(Color.WHITE, 14, Color.rgb(218,224,233)));
            TextView title = text(r.optString("CUSTOMER NAME") + " | "
                    + displayDate(r.optString("DATE")), 15, navy, true);
            card.addView(title);
            for (String field : FIELDS) {
                if ("DATE".equals(field) || "CUSTOMER NAME".equals(field)) continue;
                String displayField = field;
                if ("AMC BILL NUMBER".equals(field)) displayField = "BILL NUMBER – (AMC)";
                else if ("COLLECTION BILL NUMBER".equals(field)) displayField = "BILL NUMBER – (COLLECTION)";
                TextView line = text(displayField + ": " + r.optString(field), 12, ink, true);
                line.setPadding(0, dp(2), 0, dp(2));
                card.addView(line);
            }

            LinearLayout row1 = horizontal();
            Button copy = smallButton("COPY TEXT");
            Button edit = smallButton("EDIT");
            Button del = smallButton("DELETE");
            row1.addView(copy, new LinearLayout.LayoutParams(0, dp(42), 1));
            row1.addView(edit, new LinearLayout.LayoutParams(0, dp(42), 1));
            row1.addView(del, new LinearLayout.LayoutParams(0, dp(42), 1));
            card.addView(row1);
            LinearLayout row2 = horizontal();
            Button photos = smallButton("VIEW PHOTOS");
            Button pdf = smallButton("OPEN PDF");
            row2.addView(photos, new LinearLayout.LayoutParams(0, dp(42), 1));
            row2.addView(pdf, new LinearLayout.LayoutParams(0, dp(42), 1));
            card.addView(row2);

            copy.setOnClickListener(v -> copyRecord(r));
            edit.setOnClickListener(v -> {
                editing = index;
                entryFromRecords = true;
                showEntry();
            });
            del.setOnClickListener(v -> confirmDelete(index));
            photos.setOnClickListener(v -> showPhotos(r));
            pdf.setOnClickListener(v -> openSavedPDF(r));

            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2);
            cp.topMargin = dp(9);
            recordsLayout.addView(card, cp);
        }

        TextView count = text("MATCHING RECORDS: " + shown, 14, navy, true);
        count.setPadding(0, dp(10), 0, dp(5));
        recordsLayout.addView(count);
        TextView totalTitle = text("FILTERED TOTALS", 18, navy, true);
        totalTitle.setPadding(0, dp(8), 0, dp(4));
        recordsLayout.addView(totalTitle);
        addTotalsText(recordsLayout, totals);
        if (shown == 0) recordsLayout.addView(text("कोई रिकॉर्ड नहीं मिला", 14, Color.GRAY, false));
    }

    private void addTotalsText(LinearLayout parent, double[] totals) {
        for (int i = 0; i < MONEY_FIELDS.length; i++) {
            TextView t = text(MONEY_FIELDS[i] + " : " + money(totals[i]), 14, ink, true);
            t.setPadding(dp(10), dp(6), dp(10), dp(6));
            t.setBackground(shape(Color.WHITE, 8, Color.rgb(220,225,235)));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
            p.topMargin = dp(3);
            parent.addView(t, p);
        }
        TextView netTotal = text("NET TOTAL AMOUNT : " + money(totals[5] + totals[4]), 15, navy, true);
        netTotal.setPadding(dp(10), dp(9), dp(10), dp(9));
        netTotal.setBackground(shape(Color.rgb(255, 238, 170), 8, Color.rgb(235, 190, 55)));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(6);
        parent.addView(netTotal, p);
    }

    private void copyRecord(JSONObject r) {
        StringBuilder b = new StringBuilder("VIPIN SERVICE CRM\n----------------------\n");
        for (String field : FIELDS) b.append(field).append(": ").append(r.optString(field)).append("\n");
        ClipboardManager clipboard = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        if (clipboard != null) {
            clipboard.setPrimaryClip(ClipData.newPlainText("SERVICE RECORD", b.toString()));
            toast("पूरा रिकॉर्ड COPY हो गया");
        }
    }

    private Button smallButton(String label) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextSize(10);
        b.setAllCaps(false);
        b.setPadding(0, 0, 0, 0);
        b.setBackground(shape(gold, 9, 0));
        b.setTextColor(navy);
        return b;
    }

    private void confirmDelete(int index) {
        new AlertDialog.Builder(this).setMessage("यह रिकॉर्ड DELETE करें?")
                .setNegativeButton("CANCEL", null)
                .setPositiveButton("DELETE", (d, w) -> {
                    JSONArray next = new JSONArray();
                    for (int k = 0; k < records.length(); k++)
                        if (k != index) next.put(records.opt(k));
                    records = next;
                    persist();
                    renderRecords();
                    toast("RECORD DELETED");
                }).show();
    }

    // REPORTS
    private void showReports() {
        currentPage = "REPORTS";
        pageBase("MONTHLY / YEARLY REPORTS");
        root.addView(text("MONTH AND YEAR SELECT करें", 13, navy, true));
        setupMonthYearFilters(root);
        LinearLayout reportArea = vertical();
        root.addView(reportArea);

        Runnable update = () -> {
            if (monthSpinner.getSelectedItem() == null || yearSpinner.getSelectedItem() == null) return;
            reportArea.removeAllViews();
            String m = monthSpinner.getSelectedItem().toString();
            String y = yearSpinner.getSelectedItem().toString();
            selectedReportMonth = m;
            selectedReportYear = y;
            String month = "ALL MONTHS".equals(m) ? "ALL" : m;
            String year = "ALL YEARS".equals(y) ? "ALL" : y;
            addTotalsText(reportArea, calculateTotals(month, year));
            String period = y + " / " + m;
            TextView selected = text("REPORT PERIOD: " + period, 14, navy, true);
            selected.setPadding(0, dp(12), 0, dp(8));
            reportArea.addView(selected, 0);
            int count = 0;
            for (int i = 0; i < records.length(); i++) {
                JSONObject r = records.optJSONObject(i);
                if (r != null && matchesDate(r.optString("DATE"), m, y)) count++;
            }
            TextView recordsCount = text("TOTAL RECORDS: " + count, 15, navy, true);
            recordsCount.setPadding(0, dp(12), 0, dp(8));
            reportArea.addView(recordsCount);
        };
        monthSpinner.setOnItemSelectedListener(new SimpleSelect(update));
        yearSpinner.setOnItemSelectedListener(new SimpleSelect(update));
        addButton(root, "DOWNLOAD MONTHLY / YEARLY REPORT PDF",
                Color.rgb(190, 35, 75), this::exportMonthlyPDF);
        addButton(root, "BACK TO HOME", gold, this::showHome);
        update.run();
    }

    // PHOTO PREVIEW
    private void showPhotos(JSONObject r) {
        LinearLayout content = vertical();
        content.setPadding(dp(12), dp(8), dp(12), dp(8));
        ScrollView scroll = new ScrollView(this);
        scroll.addView(content);
        int count = 0;
        for (int i = 1; i <= 3; i++) {
            String value = r.optString("PHOTO" + i);
            if (value.isEmpty()) continue;
            count++;
            content.addView(text("PHOTO " + i, 14, navy, true));
            ImageView image = new ImageView(this);
            image.setImageURI(Uri.parse(value));
            image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            image.setBackground(shape(pale, 10, Color.LTGRAY));
            LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(-1, dp(220));
            ip.bottomMargin = dp(8);
            content.addView(image, ip);
            image.setOnClickListener(v -> showLargePhoto(value));
        }
        if (count == 0) content.addView(text("इस रिकॉर्ड में फोटो नहीं है।", 14, Color.GRAY, false));
        new AlertDialog.Builder(this).setTitle("ATTACHED PHOTOS").setView(scroll)
                .setPositiveButton("CLOSE", null).show();
    }

    private void showLargePhoto(String value) {
        try {
            ImageView image = new ImageView(this);
            image.setImageURI(Uri.parse(value));
            image.setAdjustViewBounds(true);
            image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            image.setBackgroundColor(Color.BLACK);
            new AlertDialog.Builder(this).setTitle("PHOTO PREVIEW").setView(image)
                    .setPositiveButton("CLOSE", null).show();
        } catch (Exception e) {
            toast("PHOTO OPEN नहीं हो सकी");
        }
    }

    private void openSavedPDF(JSONObject r) {
        String value = r.optString("PDF", "");
        if (value.isEmpty()) {
            toast("इस रिकॉर्ड में PDF नहीं है");
            return;
        }
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(Uri.parse(value), "application/pdf");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(intent);
        } catch (Exception e) {
            toast("PDF देखने के लिए PDF Viewer इंस्टॉल करें");
        }
    }

    // OFFLINE PDF EXPORT
    private void exportMonthlyPDF() {
        if (monthSpinner != null && monthSpinner.getSelectedItem() != null)
            selectedReportMonth = monthSpinner.getSelectedItem().toString();
        if (yearSpinner != null && yearSpinner.getSelectedItem() != null)
            selectedReportYear = yearSpinner.getSelectedItem().toString();

        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/pdf");
        intent.putExtra(Intent.EXTRA_TITLE, "VIPIN_SERVICE_REPORT_"
                + selectedReportYear.replace(" ", "_") + "_"
                + selectedReportMonth.replace(" ", "_") + ".pdf");
        startActivityForResult(intent, REQ_REPORT_PDF);
    }

    private ArrayList<String> wrapPdfText(Paint paint, String value, float maxWidth) {
        ArrayList<String> lines = new ArrayList<>();
        String textValue = value == null ? "" : value.replace('\n', ' ').trim();
        if (textValue.isEmpty()) { lines.add(""); return lines; }
        StringBuilder line = new StringBuilder();
        String[] words = textValue.split("\\s+");
        for (String word : words) {
            if (paint.measureText(word) > maxWidth) {
                if (line.length() > 0) { lines.add(line.toString()); line.setLength(0); }
                StringBuilder part = new StringBuilder();
                for (int i = 0; i < word.length(); i++) {
                    char ch = word.charAt(i);
                    if (part.length() > 0 && paint.measureText(part.toString() + ch) > maxWidth) {
                        lines.add(part.toString());
                        part.setLength(0);
                    }
                    part.append(ch);
                }
                if (part.length() > 0) line.append(part);
            } else {
                String candidate = line.length() == 0 ? word : line + " " + word;
                if (line.length() > 0 && paint.measureText(candidate) > maxWidth) {
                    lines.add(line.toString());
                    line.setLength(0);
                    line.append(word);
                } else {
                    if (line.length() > 0) line.append(' ');
                    line.append(word);
                }
            }
        }
        if (line.length() > 0) lines.add(line.toString());
        if (lines.isEmpty()) lines.add("");
        return lines;
    }

    private void drawPdfCell(Canvas canvas, Paint paint, float x, float y, float width,
                             float height, String label, String value, int fill) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(fill);
        canvas.drawRect(x, y, x + width, y + height, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(0.55f);
        paint.setColor(Color.rgb(170, 185, 205));
        canvas.drawRect(x, y, x + width, y + height, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.rgb(45, 65, 95));
        paint.setTypeface(Typeface.DEFAULT_BOLD);
        paint.setTextSize(6.2f);
        canvas.drawText(label, x + 4, y + 8, paint);
        paint.setColor(Color.BLACK);
        paint.setTypeface(Typeface.DEFAULT);
        paint.setTextSize(7.4f);
        ArrayList<String> lines = wrapPdfText(paint, value, width - 8);
        float baseline = y + 17;
        for (String line : lines) {
            canvas.drawText(line, x + 4, baseline, paint);
            baseline += 8.2f;
        }
    }

    private void writeMonthlyPDF(Uri uri) {
        PdfDocument document = new PdfDocument();
        OutputStream output = null;

        // A3 landscape gives enough room for the complete bill columns on one row.
        final int pageWidth = 1191, pageHeight = 842;
        final float left = 18f, right = 18f, bottom = 30f;
        final float[] widths = {
                54f, 68f, 68f, 72f, 42f, 48f, 76f, 58f,
                82f, 66f, 58f, 58f, 58f, 58f, 58f, 170f
        };
        final String[] headers = {
                "DATE", "AMC BILL NO.", "COLLECTION BILL NO.", "PRODUCT NAME",
                "AMC", "COLLECTION", "CUSTOMER NAME", "MOBILE",
                "ADDRESS", "SPARE PARTS", "TOTAL AMOUNT", "SPARE AMOUNT",
                "WARRANTY AMOUNT", "NET AMOUNT", "PAYMENT MODE", "REMARKS"
        };

        final int navyPdf = Color.rgb(8, 35, 78);
        final int paleBlue = Color.rgb(235, 244, 255);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        final PdfDocument.Page[] page = {null};
        final int[] pageNo = {0};
        final float[] y = {0f};

        Runnable finishPage = () -> {
            if (page[0] == null) return;
            paint.setStyle(Paint.Style.FILL);
            paint.setTypeface(Typeface.DEFAULT_BOLD);
            paint.setTextSize(8f);
            paint.setColor(navyPdf);
            page[0].getCanvas().drawText("PAGE " + pageNo[0],
                    pageWidth - right - 48, pageHeight - 12, paint);
            document.finishPage(page[0]);
            page[0] = null;
        };

        Runnable startPage = () -> {
            PdfDocument.PageInfo info = new PdfDocument.PageInfo.Builder(
                    pageWidth, pageHeight, ++pageNo[0]).create();
            page[0] = document.startPage(info);
            Canvas canvas = page[0].getCanvas();
            canvas.drawColor(Color.WHITE);
            if (pageNo[0] == 1) {
                paint.setColor(navyPdf);
                paint.setTypeface(Typeface.DEFAULT_BOLD);
                paint.setTextSize(16f);
                canvas.drawText("VIPIN SERVICE CRM", left, 24, paint);
                paint.setTypeface(Typeface.DEFAULT);
                paint.setTextSize(9f);
                canvas.drawText("OFFLINE MANAGEMENT SERVICE CENTER", left, 39, paint);
                paint.setTypeface(Typeface.DEFAULT_BOLD);
                paint.setTextSize(12f);
                canvas.drawText("MONTHLY / YEARLY SERVICE REPORT", 430, 24, paint);
                paint.setTextSize(9f);
                canvas.drawText("PERIOD: " + selectedReportMonth + " / "
                        + selectedReportYear, 900, 24, paint);
                paint.setColor(Color.rgb(75, 130, 190));
                paint.setStrokeWidth(1f);
                canvas.drawLine(left, 48, pageWidth - right, 48, paint);
                y[0] = 58f;

                // Column headings are printed on the first page only.
                float x = left;
                for (int c = 0; c < headers.length; c++) {
                    paint.setStyle(Paint.Style.FILL);
                    paint.setColor(navyPdf);
                    canvas.drawRect(x, y[0], x + widths[c], y[0] + 24f, paint);
                    paint.setColor(Color.WHITE);
                    paint.setTypeface(Typeface.DEFAULT_BOLD);
                    paint.setTextSize(6.2f);
                    ArrayList<String> lines = wrapPdfText(paint, headers[c], widths[c] - 5f);
                    float base = y[0] + 9f;
                    for (String line : lines) {
                        if (base > y[0] + 21f) break;
                        canvas.drawText(line, x + 2.5f, base, paint);
                        base += 7f;
                    }
                    x += widths[c];
                }
                y[0] += 25f;
            } else {
                // Continuation pages intentionally have no repeated header or column headings.
                y[0] = 24f;
            }
        };

        try {
            String monthArg = "ALL MONTHS".equals(selectedReportMonth)
                    ? "ALL" : selectedReportMonth;
            String yearArg = "ALL YEARS".equals(selectedReportYear)
                    ? "ALL" : selectedReportYear;
            double[] totals = calculateTotals(monthArg, yearArg);

            ArrayList<JSONObject> selected = new ArrayList<>();
            for (int i = 0; i < records.length(); i++) {
                JSONObject r = records.optJSONObject(i);
                if (r != null && matchesDate(r.optString("DATE"),
                        selectedReportMonth, selectedReportYear)) {
                    selected.add(r);
                }
            }

            startPage.run();

            for (int recordIndex = 0; recordIndex < selected.size(); recordIndex++) {
                JSONObject r = selected.get(recordIndex);
                String[] values = {
                        displayDate(r.optString("DATE")),
                        r.optString("AMC BILL NUMBER"),
                        r.optString("COLLECTION BILL NUMBER"),
                        r.optString("PRODUCT NAME"),
                        money(number(readMoneyField(r, "AMC"))),
                        money(number(readMoneyField(r, "COLLECTION"))),
                        r.optString("CUSTOMER NAME"),
                        r.optString("MOBILE NUMBER"),
                        r.optString("ADDRESS"),
                        r.optString("SPARE PARTS"),
                        money(number(readMoneyField(r, "TOTAL AMOUNT"))),
                        money(number(readMoneyField(r, "SPARE AMOUNT"))),
                        money(number(readMoneyField(r, "WARRANTY AMOUNT"))),
                        money(number(readMoneyField(r, "NET AMOUNT"))),
                        r.optString("PAYMENT MODE"),
                        r.optString("REMARKS")
                };

                int maxLines = 1;
                for (int c = 0; c < values.length; c++) {
                    paint.setTypeface(Typeface.DEFAULT);
                    paint.setTextSize(6.4f);
                    maxLines = Math.max(maxLines,
                            wrapPdfText(paint, values[c], widths[c] - 5f).size());
                }
                // One bill is always one table row; long text wraps inside its cells.
                maxLines = Math.min(maxLines, 7);
                float rowHeight = Math.max(23f, 8f + maxLines * 7.2f);
                if (y[0] + rowHeight > pageHeight - bottom) {
                    finishPage.run();
                    startPage.run();
                }

                Canvas canvas = page[0].getCanvas();
                float x = left;
                for (int c = 0; c < values.length; c++) {
                    paint.setStyle(Paint.Style.FILL);
                    paint.setColor((recordIndex % 2 == 0)
                            ? paleBlue : Color.WHITE);
                    canvas.drawRect(x, y[0], x + widths[c], y[0] + rowHeight, paint);
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeWidth(0.45f);
                    paint.setColor(Color.rgb(165, 185, 210));
                    canvas.drawRect(x, y[0], x + widths[c], y[0] + rowHeight, paint);
                    paint.setStyle(Paint.Style.FILL);
                    paint.setColor(Color.rgb(25, 40, 65));
                    paint.setTypeface(Typeface.DEFAULT);
                    paint.setTextSize(6.4f);

                    ArrayList<String> lines = wrapPdfText(
                            paint, values[c], widths[c] - 5f);
                    float baseline = y[0] + 8f;
                    for (String line : lines) {
                        if (baseline > y[0] + rowHeight - 2f) break;
                        canvas.drawText(line, x + 2.5f, baseline, paint);
                        baseline += 7.2f;
                    }
                    x += widths[c];
                }
                y[0] += rowHeight;
            }

            if (y[0] + 118f > pageHeight - bottom) {
                finishPage.run();
                startPage.run();
            }

            Canvas summaryCanvas = page[0].getCanvas();
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(navyPdf);
            paint.setTypeface(Typeface.DEFAULT_BOLD);
            paint.setTextSize(11f);
            summaryCanvas.drawText("MONTHLY / YEARLY TOTAL SUMMARY",
                    left, y[0] + 13f, paint);
// OFFLINE PDF EXPORT
private void exportMonthlyPDF() {
    if (monthSpinner != null && monthSpinner.getSelectedItem() != null)
        selectedReportMonth = monthSpinner.getSelectedItem().toString();
    if (yearSpinner != null && yearSpinner.getSelectedItem() != null)
        selectedReportYear = yearSpinner.getSelectedItem().toString();

    Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
    intent.addCategory(Intent.CATEGORY_OPENABLE);
    intent.setType("application/pdf");
    intent.putExtra(Intent.EXTRA_TITLE, "VIPIN_SERVICE_REPORT_"
            + selectedReportYear.replace(" ", "_") + "_"
            + selectedReportMonth.replace(" ", "_") + ".pdf");
    startActivityForResult(intent, REQ_REPORT_PDF);
}

private ArrayList<String> wrapPdfText(Paint paint, String value, float maxWidth) {
    ArrayList<String> lines = new ArrayList<>();
    String textValue = value == null ? "" : value.replace('\n', ' ').trim();
    if (textValue.isEmpty()) {
        lines.add("");
        return lines;
    }

    StringBuilder line = new StringBuilder();
    String[] words = textValue.split("\\s+");

    for (String word : words) {
        if (paint.measureText(word) > maxWidth) {
            if (line.length() > 0) {
                lines.add(line.toString());
                line.setLength(0);
            }

            StringBuilder part = new StringBuilder();
            for (int i = 0; i < word.length(); i++) {
                char ch = word.charAt(i);
                if (part.length() > 0 &&
                        paint.measureText(part.toString() + ch) > maxWidth) {
                    lines.add(part.toString());
                    part.setLength(0);
                }
                part.append(ch);
            }
            if (part.length() > 0) line.append(part);
        } else {
            String candidate = line.length() == 0
                    ? word : line + " " + word;

            if (line.length() > 0 &&
                    paint.measureText(candidate) > maxWidth) {
                lines.add(line.toString());
                line.setLength(0);
                line.append(word);
            } else {
                if (line.length() > 0) line.append(' ');
                line.append(word);
            }
        }
    }

    if (line.length() > 0) lines.add(line.toString());
    if (lines.isEmpty()) lines.add("");
    return lines;
}

private void writeMonthlyPDF(Uri uri) {
    PdfDocument document = new PdfDocument();
    OutputStream output = null;

    final int pageWidth = 1191;
    final int pageHeight = 842;
    final float left = 18f;
    final float right = 18f;
    final float bottom = 28f;

    final float[] widths = {
            42f, 72f, 82f, 88f, 82f, 78f, 82f,
            82f, 76f, 70f, 86f, 82f, 78f, 125f
    };

    final String[] headers = {
            "S.No.", "DATE", "AMC BILL NUMBER",
            "COLLECTION BILL NUMBER", "PRODUCT NAME",
            "AMC AMOUNT", "COLLECTION AMOUNT",
            "TOTAL AMOUNT", "SPARE AMOUNT",
            "SPARE PARTS", "WARRANTY AMOUNT",
            "NET AMOUNT", "PAYMENT MODE", "REMARKS"
    };

    final int navyPdf = Color.rgb(8, 35, 78);
    final int paleBlue = Color.rgb(220, 239, 255);

    Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    final PdfDocument.Page[] page = {null};
    final int[] pageNo = {0};
    final float[] y = {0f};

    Runnable finishPage = () -> {
        if (page[0] == null) return;

        paint.setStyle(Paint.Style.FILL);
        paint.setTypeface(Typeface.DEFAULT_BOLD);
        paint.setTextSize(8f);
        paint.setColor(navyPdf);

        page[0].getCanvas().drawText(
                "PAGE : " + pageNo[0],
                pageWidth - right - 55f,
                pageHeight - 10f,
                paint
        );

        document.finishPage(page[0]);
        page[0] = null;
    };

    Runnable startPage = () -> {
        PdfDocument.PageInfo info =
                new PdfDocument.PageInfo.Builder(
                        pageWidth, pageHeight, ++pageNo[0]
                ).create();

        page[0] = document.startPage(info);
        Canvas canvas = page[0].getCanvas();
        canvas.drawColor(Color.WHITE);

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(navyPdf);
        paint.setTypeface(Typeface.DEFAULT_BOLD);
        paint.setTextSize(15f);

        canvas.drawText("VIPIN SERVICE REPORT",
                left, 31f, paint);

        paint.setTextSize(13f);
        String period = "MONTH : " + selectedReportMonth
                + " - " + selectedReportYear;

        canvas.drawText(period, 270f, 31f, paint);

        paint.setTextSize(12f);
        canvas.drawText("PAGE : " + pageNo[0],
                pageWidth - right - 90f, 31f, paint);

        paint.setStrokeWidth(1.2f);
        paint.setColor(Color.BLACK);
        canvas.drawLine(left, 43f,
                pageWidth - right, 43f, paint);

        float headerY = 58f;
        float headerHeight = 43f;
        float x = left;

        for (int c = 0; c < headers.length; c++) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(paleBlue);
            canvas.drawRect(x, headerY,
                    x + widths[c], headerY + headerHeight, paint);

            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(0.9f);
            paint.setColor(Color.BLACK);
            canvas.drawRect(x, headerY,
                    x + widths[c], headerY + headerHeight, paint);

            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.BLACK);
            paint.setTypeface(Typeface.DEFAULT_BOLD);
            paint.setTextSize(7.3f);

            ArrayList<String> lines =
                    wrapPdfText(paint, headers[c], widths[c] - 7f);

            float lineHeight = 8f;
            float base = headerY
                    + (headerHeight - lines.size() * lineHeight) / 2f + 7f;

            for (String line : lines) {
                canvas.drawText(line, x + 3f, base, paint);
                base += lineHeight;
            }

            x += widths[c];
        }

        y[0] = headerY + headerHeight;
    };

    try {
        String monthArg = "ALL MONTHS".equals(selectedReportMonth)
                ? "ALL" : selectedReportMonth;

        String yearArg = "ALL YEARS".equals(selectedReportYear)
                ? "ALL" : selectedReportYear;

        double[] totals = calculateTotals(monthArg, yearArg);

        ArrayList<JSONObject> selected = new ArrayList<>();

        for (int i = 0; i < records.length(); i++) {
            JSONObject r = records.optJSONObject(i);

            if (r != null && matchesDate(
                    r.optString("DATE"),
                    selectedReportMonth,
                    selectedReportYear)) {
                selected.add(r);
            }
        }

        startPage.run();

        for (int recordIndex = 0;
             recordIndex < selected.size(); recordIndex++) {

            JSONObject r = selected.get(recordIndex);

            String[] values = {
                    String.valueOf(recordIndex + 1),
                    displayDate(r.optString("DATE")),
                    r.optString("AMC BILL NUMBER", ""),
                    r.optString("COLLECTION BILL NUMBER", ""),
                    r.optString("PRODUCT NAME", ""),
                    money(number(readMoneyField(r, "AMC"))),
                    money(number(readMoneyField(r, "COLLECTION"))),
                    money(number(readMoneyField(r, "TOTAL AMOUNT"))),
                    money(number(readMoneyField(r, "SPARE AMOUNT"))),
                    r.optString("SPARE PARTS", ""),
                    money(number(readMoneyField(r, "WARRANTY AMOUNT"))),
                    money(number(readMoneyField(r, "NET AMOUNT"))),
                    r.optString("PAYMENT MODE", ""),
                    r.optString("REMARKS", "")
            };

            int maxLines = 1;

            for (int c = 0; c < values.length; c++) {
                paint.setTypeface(Typeface.DEFAULT);
                paint.setTextSize(7.5f);

                maxLines = Math.max(maxLines,
                        wrapPdfText(paint, values[c],
                                widths[c] - 7f).size());
            }

            float rowHeight = Math.max(31f, 10f + maxLines * 9f);

            if (y[0] + rowHeight > pageHeight - bottom - 12f) {
                finishPage.run();
                startPage.run();
            }

            Canvas canvas = page[0].getCanvas();
            float x = left;

            for (int c = 0; c < values.length; c++) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(recordIndex % 2 == 0
                        ? Color.WHITE : paleBlue);

                canvas.drawRect(x, y[0],
                        x + widths[c], y[0] + rowHeight, paint);

                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(0.9f);
                paint.setColor(Color.BLACK);

                canvas.drawRect(x, y[0],
                        x + widths[c], y[0] + rowHeight, paint);

                paint.setStyle(Paint.Style.FILL);
                paint.setColor(Color.BLACK);
                paint.setTypeface(Typeface.DEFAULT);
                paint.setTextSize(7.5f);

                ArrayList<String> lines =
                        wrapPdfText(paint, values[c], widths[c] - 7f);

                float lineHeight = 9f;
                float base = y[0]
                        + (rowHeight - lines.size() * lineHeight) / 2f + 7f;

                for (String line : lines) {
                    canvas.drawText(line, x + 3f, base, paint);
                    base += lineHeight;
                }

                x += widths[c];
            }

            y[0] += rowHeight;
        }

        if (y[0] + 105f > pageHeight - bottom) {
            finishPage.run();
            startPage.run();
        }

        String[] totalValues = {
                "TOTAL", "", "", "", "",
                money(totals[0]),
                money(totals[1]),
                money(totals[2]),
                money(totals[3]),
                "",
                money(totals[4]),
                money(totals[5]),
                "", ""
        };

        Canvas canvas = page[0].getCanvas();
        float totalHeight = 34f;
        float x = left;

        for (int c = 0; c < totalValues.length; c++) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(paleBlue);

            canvas.drawRect(x, y[0],
                    x + widths[c], y[0] + totalHeight, paint);

            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1f);
            paint.setColor(Color.BLACK);

            canvas.drawRect(x, y[0],
                    x + widths[c], y[0] + totalHeight, paint);

            if (!totalValues[c].isEmpty()) {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(Color.BLACK);
                paint.setTypeface(Typeface.DEFAULT_BOLD);
                paint.setTextSize(c == 0 ? 9f : 7.5f);

                canvas.drawText(totalValues[c],
                        x + 3f, y[0] + 21f, paint);
            }

            x += widths[c];
        }

        y[0] += totalHeight + 48f;

        // TOTAL RECORDS BOX
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(paleBlue);

        canvas.drawRect(left + 8f, y[0],
                left + 250f, y[0] + 38f, paint);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.1f);
        paint.setColor(Color.BLACK);

        canvas.drawRect(left + 8f, y[0],
                left + 250f, y[0] + 38f, paint);

        paint.setStyle(Paint.Style.FILL);
        paint.setTypeface(Typeface.DEFAULT_BOLD);
        paint.setTextSize(11f);
        paint.setColor(Color.BLACK);

        canvas.drawText("TOTAL RECORDS : " + selected.size(),
                left + 20f, y[0] + 24f, paint);

        // TOTAL NET AMOUNT BOX
        float boxLeft = pageWidth - right - 395f;

        paint.setColor(paleBlue);
        canvas.drawRect(boxLeft, y[0],
                pageWidth - right - 8f, y[0] + 38f, paint);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.1f);
        paint.setColor(Color.BLACK);

        canvas.drawRect(boxLeft, y[0],
                pageWidth - right - 8f, y[0] + 38f, paint);

        paint.setStyle(Paint.Style.FILL);
        paint.setTypeface(Typeface.DEFAULT_BOLD);
        paint.setTextSize(11f);
        paint.setColor(Color.BLACK);

        canvas.drawText("TOTAL NET AMOUNT :  " + money(totals[5]),
                boxLeft + 14f, y[0] + 24f, paint);

        finishPage.run();

        output = getContentResolver().openOutputStream(uri, "wt");

        if (output == null)
            throw new IOException("PDF FILE OPEN ERROR");

        document.writeTo(output);
        output.flush();

        toast("PDF REPORT SAVED SUCCESSFULLY");

    } catch (Exception e) {
        Toast.makeText(this, "PDF ERROR: " + e.getMessage(),
                Toast.LENGTH_LONG).show();

    } finally {
        try {
            if (output != null) output.close();
        } catch (Exception ignored) { }

        document.close();
    }
                }

    // CSV EXPORT
    private void exportCSV() {
        String savedUri = getSharedPreferences(PREF, MODE_PRIVATE).getString(EXPORT_URI, "");
        if (savedUri != null && !savedUri.isEmpty()) {
            try {
                if (writeCSV(Uri.parse(savedUri))) return;
                getSharedPreferences(PREF, MODE_PRIVATE).edit().remove(EXPORT_URI).apply();
            } catch (Exception ignored) {
                // If the saved document was moved or deleted, ask the user to choose it again.
                getSharedPreferences(PREF, MODE_PRIVATE).edit().remove(EXPORT_URI).apply();
            }
        }
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("text/csv");
        intent.putExtra(Intent.EXTRA_TITLE, "VIPIN_SERVICE_CRM.csv");
        startActivityForResult(intent, REQ_EXPORT);
    }

    private boolean writeCSV(Uri uri) {
        try {
            OutputStream out = getContentResolver().openOutputStream(uri, "wt");
            if (out == null) throw new IOException("File open failed");
            OutputStreamWriter writer = new OutputStreamWriter(out, "UTF-8");
            writer.write("\uFEFF");
            for (int i = 0; i < FIELDS.length; i++) {
                if (i > 0) writer.write(",");
                writer.write(csv(FIELDS[i]));
            }
            writer.write("\n");
            for (int i = 0; i < records.length(); i++) {
                JSONObject r = records.optJSONObject(i);
                for (int j = 0; j < FIELDS.length; j++) {
                    if (j > 0) writer.write(",");
                    String value = r == null ? "" : r.optString(FIELDS[j]);
                    if (j == 0) value = displayDate(value);
                    writer.write(csv(value));
                }
                writer.write("\n");
            }
            writer.flush();
            writer.close();
            Toast.makeText(this, "CSV FILE UPDATED", Toast.LENGTH_LONG).show();
            return true;
        } catch (Exception e) {
            Toast.makeText(this, "Export error: " + e.getMessage(), Toast.LENGTH_LONG).show();
            return false;
        }
    }

    private String csv(String value) {
        if (value == null) value = "";
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }

    // NAVIGATION
    private void goBack() {
        if ("ENTRY".equals(currentPage)) {
            hideKeyboard();
            if (entryFromRecords) {
                editing = -1;
                entryFromRecords = false;
                showRecords();
            } else {
                editing = -1;
                showHome();
            }
        } else if ("RECORDS".equals(currentPage) || "REPORTS".equals(currentPage)
                || "REMINDERS".equals(currentPage) || "REMINDER_LIST".equals(currentPage)
                || "LEDGER".equals(currentPage) || "LEDGER_FORM".equals(currentPage)
                || "LEDGER_DETAIL".equals(currentPage) || "LEDGER_TXN".equals(currentPage)) {
            showHome();
        } else if ("HOME".equals(currentPage)) {
            new AlertDialog.Builder(this).setTitle("EXIT VIPIN SERVICE CRM")
                    .setMessage("क्या आप ऐप बंद करना चाहते हैं?")
                    .setNegativeButton("CANCEL", null)
                    .setPositiveButton("EXIT", (d, w) -> finish()).show();
        } else {
            new AlertDialog.Builder(this).setTitle("EXIT")
                    .setMessage("क्या आप ऐप बंद करना चाहते हैं?")
                    .setNegativeButton("CANCEL", null)
                    .setPositiveButton("EXIT", (d, w) -> finish()).show();
        }
    }

    @Override public void onBackPressed() {
        goBack();
    }
}

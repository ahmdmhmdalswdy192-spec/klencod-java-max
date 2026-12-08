package com.max.calculator;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.pdf.PdfDocument;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.text.DecimalFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends Activity {

    private static final String PREFS_NAME = "MarketLedgerPrefs";
    private static final String KEY_DATA = "ledger_data_v3";

    private static final String DEVELOPER_NAME = "الكنج احمد";
    private static final String DEVELOPER_PHONE = "+967737328991";

    private static final int COLOR_BG = 0xFF0D1117;
    private static final int COLOR_SURFACE = 0xFF161B22;
    private static final int COLOR_CARD = 0xFF21262D;
    private static final int COLOR_PRIMARY = 0xFF1F6FEB;
    private static final int COLOR_GREEN = 0xFF238636;
    private static final int COLOR_RED = 0xFFDA3633;
    private static final int COLOR_TEXT = 0xFFE6EDF3;
    private static final int COLOR_MUTED = 0xFF8B949E;
    private static final int COLOR_BORDER = 0xFF30363D;

    private static class Entry {
        String id;
        String type;     // "LEH" (له) or "ALAYH" (عليه)
        double amount;
        String currency; // "يمني", "سعودي", "دولار"
        String note;
        String date;

        JSONObject toJson() throws JSONException {
            JSONObject obj = new JSONObject();
            obj.put("id", id);
            obj.put("type", type);
            obj.put("amount", amount);
            obj.put("currency", currency);
            obj.put("note", note);
            obj.put("date", date);
            return obj;
        }

        static Entry fromJson(JSONObject obj) throws JSONException {
            Entry e = new Entry();
            e.id = obj.optString("id", String.valueOf(System.currentTimeMillis()));
            e.type = obj.optString("type", "ALAYH");
            e.amount = obj.optDouble("amount", 0);
            e.currency = obj.optString("currency", "يمني");
            e.note = obj.optString("note", "");
            e.date = obj.optString("date", "");
            return e;
        }
    }

    private static class Person {
        String name;
        String phone;
        ArrayList<Entry> entries = new ArrayList<>();

        Person(String name, String phone) {
            this.name = name;
            this.phone = phone;
        }

        JSONObject toJson() throws JSONException {
            JSONObject obj = new JSONObject();
            obj.put("name", name);
            obj.put("phone", phone);
            JSONArray arr = new JSONArray();
            for (Entry e : entries) {
                arr.put(e.toJson());
            }
            obj.put("entries", arr);
            return obj;
        }

        static Person fromJson(JSONObject obj) throws JSONException {
            Person p = new Person(
                    obj.optString("name", "بدون اسم"),
                    obj.optString("phone", "")
            );
            JSONArray arr = obj.optJSONArray("entries");
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    p.entries.add(Entry.fromJson(arr.getJSONObject(i)));
                }
            }
            return p;
        }
    }

    private final ArrayList<Person> people = new ArrayList<>();
    private int selectedPersonIndex = 0;
    private String selectedCurrencyFilter = "يمني";
    private String searchQuery = "";

    private Spinner spinnerPeople;
    private TextView tvPersonPhone;
    private TextView tvTotalLeh;
    private TextView tvTotalAlayh;
    private TextView tvNetBalance;
    private LinearLayout entriesContainer;
    private EditText etAmount;
    private EditText etNote;
    private RadioButton rbAlayh;
    private RadioButton rbLeh;
    private RadioGroup rgCurrency;

    private final DecimalFormat numFormat = new DecimalFormat("#,##0.##");

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        getWindow().setStatusBarColor(COLOR_BG);
        getWindow().setNavigationBarColor(COLOR_BG);

        loadData();
        if (people.isEmpty()) {
            people.add(new Person("حساب السوق العام", ""));
            saveData();
        }

        ScrollView scrollView = new ScrollView(this);
        scrollView.setBackgroundColor(COLOR_BG);
        scrollView.setFillViewport(true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(COLOR_BG);
        root.setPadding(dp(12), dp(14), dp(12), dp(24));
        scrollView.addView(root);

        // الترويسة العلوية + القائمة
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);

        TextView tvTitle = new TextView(this);
        tvTitle.setText("📒 كشف الحسابات");
        tvTitle.setTextColor(COLOR_TEXT);
        tvTitle.setTextSize(17);
        tvTitle.setTypeface(Typeface.DEFAULT_BOLD);
        topBar.addView(tvTitle, new LinearLayout.LayoutParams(0, -2, 1f));

        Button btnPdf = makeButton("PDF", COLOR_CARD);
        btnPdf.setTextSize(12);
        btnPdf.setPadding(dp(10), dp(8), dp(10), dp(8));
        btnPdf.setOnClickListener(v -> shareStatementAsPdf());
        LinearLayout.LayoutParams pdfParams = new LinearLayout.LayoutParams(-2, -2);
        pdfParams.rightMargin = dp(6);
        topBar.addView(btnPdf, pdfParams);

        Button btnAddPerson = makeButton("+ شخص", COLOR_PRIMARY);
        btnAddPerson.setTextSize(12);
        btnAddPerson.setPadding(dp(10), dp(8), dp(10), dp(8));
        btnAddPerson.setOnClickListener(v -> showPersonDialog(null, -1));
        LinearLayout.LayoutParams addPParams = new LinearLayout.LayoutParams(-2, -2);
        addPParams.rightMargin = dp(6);
        topBar.addView(btnAddPerson, addPParams);

        Button btnMenu = makeButton("☰", COLOR_CARD);
        btnMenu.setTextSize(13);
        btnMenu.setPadding(dp(11), dp(7), dp(11), dp(7));
        btnMenu.setOnClickListener(v -> showMainMenuDialog());
        topBar.addView(btnMenu, new LinearLayout.LayoutParams(-2, -2));

        root.addView(topBar, new LinearLayout.LayoutParams(-1, -2));

        // بطاقة الشخص والعملة
        LinearLayout filterBox = makeCard();
        filterBox.setOrientation(LinearLayout.VERTICAL);

        LinearLayout personHeaderRow = new LinearLayout(this);
        personHeaderRow.setOrientation(LinearLayout.HORIZONTAL);
        personHeaderRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView lblPerson = makeLabel("الشخص / الحساب:");
        personHeaderRow.addView(lblPerson, new LinearLayout.LayoutParams(0, -2, 1f));

        Button btnEditPerson = makeButton("تعديل الشخص", COLOR_CARD);
        btnEditPerson.setTextSize(11);
        btnEditPerson.setPadding(dp(10), dp(5), dp(10), dp(5));
        btnEditPerson.setOnClickListener(v -> {
            if (!people.isEmpty()) {
                showPersonDialog(people.get(selectedPersonIndex), selectedPersonIndex);
            }
        });
        personHeaderRow.addView(btnEditPerson, new LinearLayout.LayoutParams(-2, -2));

        filterBox.addView(personHeaderRow);

        spinnerPeople = new Spinner(this);
        spinnerPeople.setBackground(makeRoundedBg(COLOR_CARD, 10));
        spinnerPeople.setPadding(dp(8), dp(8), dp(8), dp(8));
        LinearLayout.LayoutParams spParams = new LinearLayout.LayoutParams(-1, -2);
        spParams.topMargin = dp(6);
        filterBox.addView(spinnerPeople, spParams);

        tvPersonPhone = new TextView(this);
        tvPersonPhone.setTextColor(COLOR_MUTED);
        tvPersonPhone.setTextSize(12);
        LinearLayout.LayoutParams phParams = new LinearLayout.LayoutParams(-1, -2);
        phParams.topMargin = dp(4);
        filterBox.addView(tvPersonPhone, phParams);

        TextView lblFilterCur = makeLabel("عملة الكشف والملخص:");
        LinearLayout.LayoutParams fcLblParams = new LinearLayout.LayoutParams(-1, -2);
        fcLblParams.topMargin = dp(10);
        filterBox.addView(lblFilterCur, fcLblParams);

        LinearLayout curFilterRow = new LinearLayout(this);
        curFilterRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams cfrParams = new LinearLayout.LayoutParams(-1, -2);
        cfrParams.topMargin = dp(6);
        filterBox.addView(curFilterRow, cfrParams);

        String[] currencies = {"يمني", "سعودي", "دولار"};
        ArrayList<Button> filterBtns = new ArrayList<>();
        for (String cur : currencies) {
            Button b = makeButton(cur, cur.equals(selectedCurrencyFilter) ? COLOR_PRIMARY : COLOR_CARD);
            b.setTextSize(13);
            b.setPadding(0, dp(8), 0, dp(8));
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(0, -2, 1f);
            bp.setMargins(dp(3), 0, dp(3), 0);
            b.setOnClickListener(v -> {
                selectedCurrencyFilter = cur;
                for (Button fb : filterBtns) {
                    boolean active = fb.getText().toString().equals(cur);
                    fb.setBackground(makeRoundedBg(active ? COLOR_PRIMARY : COLOR_CARD, 10));
                }
                refreshUI();
            });
            curFilterRow.addView(b, bp);
            filterBtns.add(b);
        }

        LinearLayout.LayoutParams filterBoxParams = new LinearLayout.LayoutParams(-1, -2);
        filterBoxParams.topMargin = dp(12);
        root.addView(filterBox, filterBoxParams);

        // بطاقة الأرصدة
        LinearLayout summaryBox = makeCard();
        summaryBox.setOrientation(LinearLayout.HORIZONTAL);

        tvTotalLeh = createSummaryColumn(summaryBox, "له", COLOR_GREEN);
        tvTotalAlayh = createSummaryColumn(summaryBox, "عليه", COLOR_RED);
        tvNetBalance = createSummaryColumn(summaryBox, "الرصيد", COLOR_TEXT);

        LinearLayout.LayoutParams sumParams = new LinearLayout.LayoutParams(-1, -2);
        sumParams.topMargin = dp(10);
        root.addView(summaryBox, sumParams);

        // نموذج إضافة قيد
        LinearLayout addBox = makeCard();
        addBox.setOrientation(LinearLayout.VERTICAL);

        TextView lblAdd = new TextView(this);
        lblAdd.setText("إضافة قيد / طلب جديد");
        lblAdd.setTextColor(COLOR_TEXT);
        lblAdd.setTextSize(15);
        lblAdd.setTypeface(Typeface.DEFAULT_BOLD);
        addBox.addView(lblAdd);

        RadioGroup rgType = new RadioGroup(this);
        rgType.setOrientation(RadioGroup.HORIZONTAL);

        rbAlayh = new RadioButton(this);
        rbAlayh.setId(View.generateViewId());
        rbAlayh.setText("عليه");
        rbAlayh.setTextColor(COLOR_TEXT);
        rbAlayh.setChecked(true);

        rbLeh = new RadioButton(this);
        rbLeh.setId(View.generateViewId());
        rbLeh.setText("له");
        rbLeh.setTextColor(COLOR_TEXT);

        rgType.addView(rbAlayh);
        rgType.addView(rbLeh);
        LinearLayout.LayoutParams rgtParams = new LinearLayout.LayoutParams(-1, -2);
        rgtParams.topMargin = dp(8);
        addBox.addView(rgType, rgtParams);

        etAmount = new EditText(this);
        etAmount.setHint("المبلغ");
        etAmount.setHintTextColor(COLOR_MUTED);
        etAmount.setTextColor(COLOR_TEXT);
        etAmount.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        styleInput(etAmount);
        LinearLayout.LayoutParams amtParams = new LinearLayout.LayoutParams(-1, -2);
        amtParams.topMargin = dp(8);
        addBox.addView(etAmount, amtParams);

        rgCurrency = new RadioGroup(this);
        rgCurrency.setOrientation(RadioGroup.HORIZONTAL);
        for (String cur : currencies) {
            RadioButton rbCur = new RadioButton(this);
            rbCur.setId(View.generateViewId());
            rbCur.setText(cur);
            rbCur.setTextColor(COLOR_TEXT);
            if (cur.equals("يمني")) rbCur.setChecked(true);
            rgCurrency.addView(rbCur);
        }
        LinearLayout.LayoutParams rgcParams = new LinearLayout.LayoutParams(-1, -2);
        rgcParams.topMargin = dp(8);
        addBox.addView(rgCurrency, rgcParams);

        etNote = new EditText(this);
        etNote.setHint("البيان (مثال: أغراض السوق، طلب فلان...)");
        etNote.setHintTextColor(COLOR_MUTED);
        etNote.setTextColor(COLOR_TEXT);
        etNote.setInputType(InputType.TYPE_CLASS_TEXT);
        styleInput(etNote);
        LinearLayout.LayoutParams noteParams = new LinearLayout.LayoutParams(-1, -2);
        noteParams.topMargin = dp(8);
        addBox.addView(etNote, noteParams);

        Button btnSaveEntry = makeButton("💾 حفظ المعاملة", COLOR_GREEN);
        btnSaveEntry.setTextSize(14);
        btnSaveEntry.setPadding(0, dp(11), 0, dp(11));
        btnSaveEntry.setOnClickListener(v -> addEntry(rbLeh.isChecked() ? "LEH" : "ALAYH"));
        LinearLayout.LayoutParams saveBtnParams = new LinearLayout.LayoutParams(-1, -2);
        saveBtnParams.topMargin = dp(10);
        addBox.addView(btnSaveEntry, saveBtnParams);

        LinearLayout.LayoutParams addBoxParams = new LinearLayout.LayoutParams(-1, -2);
        addBoxParams.topMargin = dp(10);
        root.addView(addBox, addBoxParams);

        // البحث في المعاملات
        EditText etSearch = new EditText(this);
        etSearch.setHint("بحث في البيان أو المبلغ...");
        etSearch.setHintTextColor(COLOR_MUTED);
        etSearch.setTextColor(COLOR_TEXT);
        etSearch.setInputType(InputType.TYPE_CLASS_TEXT);
        styleInput(etSearch);
        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                searchQuery = s.toString().trim().toLowerCase(Locale.ROOT);
                refreshUI();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
        LinearLayout.LayoutParams searchParams = new LinearLayout.LayoutParams(-1, -2);
        searchParams.topMargin = dp(12);
        root.addView(etSearch, searchParams);

        // سجل المعاملات
        TextView lblHistory = new TextView(this);
        lblHistory.setText("سجل المعاملات");
        lblHistory.setTextColor(COLOR_TEXT);
        lblHistory.setTextSize(15);
        lblHistory.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams histLblParams = new LinearLayout.LayoutParams(-1, -2);
        histLblParams.topMargin = dp(10);
        histLblParams.bottomMargin = dp(6);
        root.addView(lblHistory, histLblParams);

        entriesContainer = new LinearLayout(this);
        entriesContainer.setOrientation(LinearLayout.VERTICAL);
        root.addView(entriesContainer, new LinearLayout.LayoutParams(-1, -2));

        setContentView(scrollView);

        setupPeopleSpinner();
        refreshUI();
    }

    private void showMainMenuDialog() {
        String[] options = {"مشاركة كشف PDF", "عن المطور"};
        new AlertDialog.Builder(this)
                .setTitle("القائمة")
                .setItems(options, (dialog, which) -> {
                    if (which == 0) {
                        shareStatementAsPdf();
                    } else if (which == 1) {
                        showDeveloperDialog();
                    }
                })
                .show();
    }

    private void showDeveloperDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("عن المطور");

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(18), dp(14), dp(18), dp(10));

        TextView tvDevName = new TextView(this);
        tvDevName.setText("المطور: " + DEVELOPER_NAME);
        tvDevName.setTextSize(16);
        tvDevName.setTypeface(Typeface.DEFAULT_BOLD);
        box.addView(tvDevName);

        TextView tvDevPhone = new TextView(this);
        tvDevPhone.setText("رقم المطور: " + DEVELOPER_PHONE);
        tvDevPhone.setTextSize(14);
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(-1, -2);
        pp.topMargin = dp(6);
        box.addView(tvDevPhone, pp);

        Button btnWhatsapp = makeButton("تواصل واتساب (يدوي)", COLOR_GREEN);
        btnWhatsapp.setTextSize(14);
        btnWhatsapp.setPadding(dp(12), dp(10), dp(12), dp(10));
        btnWhatsapp.setOnClickListener(v -> openManualWhatsapp());
        LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(-1, -2);
        wp.topMargin = dp(14);
        box.addView(btnWhatsapp, wp);

        builder.setView(box);
        builder.setPositiveButton("إغلاق", null);
        builder.show();
    }

    private void openManualWhatsapp() {
        String cleanPhone = DEVELOPER_PHONE.replace("+", "").replace(" ", "");
        String url = "https://wa.me/" + cleanPhone;
        Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
        try {
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(this, "تعذر فتح واتساب على الجهاز", Toast.LENGTH_SHORT).show();
        }
    }

    private void shareStatementAsPdf() {
        if (people.isEmpty()) return;
        Person person = people.get(selectedPersonIndex);

        ArrayList<Entry> filtered = new ArrayList<>();
        double totalLeh = 0;
        double totalAlayh = 0;
        for (Entry e : person.entries) {
            if (e.currency.equals(selectedCurrencyFilter)) {
                filtered.add(e);
                if ("LEH".equals(e.type)) {
                    totalLeh += e.amount;
                } else {
                    totalAlayh += e.amount;
                }
            }
        }

        double net = totalLeh - totalAlayh;
        String status = net >= 0 ? "له" : "عليه";

        PdfDocument pdfDocument = new PdfDocument();
        int pageWidth = 595;
        int pageHeight = 842;
        int pageNumber = 1;

        PdfDocument.PageInfo pageInfo = new PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create();
        PdfDocument.Page page = pdfDocument.startPage(pageInfo);
        Canvas canvas = page.getCanvas();

        Paint titlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        titlePaint.setColor(Color.BLACK);
        titlePaint.setTextSize(18f);
        titlePaint.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));

        Paint bodyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        bodyPaint.setColor(Color.DKGRAY);
        bodyPaint.setTextSize(12f);

        Paint linePaint = new Paint();
        linePaint.setColor(Color.LTGRAY);
        linePaint.setStrokeWidth(1f);

        int y = 45;
        canvas.drawText("كشف حساب: " + person.name, 40, y, titlePaint);
        y += 22;
        if (person.phone != null && !person.phone.trim().isEmpty()) {
            canvas.drawText("الرقم: " + person.phone.trim(), 40, y, bodyPaint);
            y += 18;
        }
        canvas.drawText("العملة: " + selectedCurrencyFilter, 40, y, bodyPaint);
        y += 18;
        canvas.drawText("إجمالي له: " + numFormat.format(totalLeh) + "   |   إجمالي عليه: " + numFormat.format(totalAlayh), 40, y, bodyPaint);
        y += 18;
        canvas.drawText("الرصيد الصافي: " + numFormat.format(Math.abs(net)) + " (" + status + ")", 40, y, bodyPaint);
        y += 14;
        canvas.drawLine(40, y, pageWidth - 40, y, linePaint);
        y += 22;

        for (Entry e : filtered) {
            if (y > pageHeight - 60) {
                pdfDocument.finishPage(page);
                pageNumber++;
                pageInfo = new PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create();
                page = pdfDocument.startPage(pageInfo);
                canvas = page.getCanvas();
                y = 45;
            }

            String t = "LEH".equals(e.type) ? "له" : "عليه";
            String rowText = "[" + t + "] " + numFormat.format(e.amount) + " " + e.currency + " - " + e.note;
            canvas.drawText(rowText, 40, y, bodyPaint);
            y += 15;
            canvas.drawText("التاريخ: " + e.date, 52, y, bodyPaint);
            y += 22;
        }

        pdfDocument.finishPage(page);

        File baseDir = getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS);
        if (baseDir == null) {
            baseDir = getFilesDir();
        }
        File outDir = new File(baseDir, "pdfs");
        if (!outDir.exists() && !outDir.mkdirs()) {
            pdfDocument.close();
            Toast.makeText(this, "تعذر إنشاء مجلد PDF", Toast.LENGTH_SHORT).show();
            return;
        }

        String safeName = person.name.replaceAll("[^a-zA-Z0-9_-]", "_");
        File pdfFile = new File(outDir, "statement_" + safeName + ".pdf");

        try (FileOutputStream fos = new FileOutputStream(pdfFile)) {
            pdfDocument.writeTo(fos);
        } catch (IOException e) {
            pdfDocument.close();
            Toast.makeText(this, "حدث خطأ أثناء حفظ ملف PDF", Toast.LENGTH_SHORT).show();
            return;
        }
        pdfDocument.close();

        try {
            Uri uri = Uri.fromFile(pdfFile);
            Intent shareIntent = new Intent(Intent.ACTION_SEND);
            shareIntent.setType("application/pdf");
            shareIntent.putExtra(Intent.EXTRA_STREAM, uri);
            shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(shareIntent, "مشاركة ملف PDF"));
        } catch (Exception e) {
            Toast.makeText(this, "تم حفظ الملف: " + pdfFile.getAbsolutePath(), Toast.LENGTH_LONG).show();
        }
    }

    private void setupPeopleSpinner() {
        ArrayList<String> labels = new ArrayList<>();
        for (Person p : people) {
            if (p.phone != null && !p.phone.trim().isEmpty()) {
                labels.add(p.name + " (" + p.phone.trim() + ")");
            } else {
                labels.add(p.name);
            }
        }

        ArrayAdapter<String> adapter = new ArrayAdapter<String>(
                this, android.R.layout.simple_spinner_item, labels) {
            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                TextView tv = (TextView) super.getView(position, convertView, parent);
                tv.setTextColor(COLOR_TEXT);
                tv.setTextSize(14);
                return tv;
            }

            @Override
            public View getDropDownView(int position, View convertView, ViewGroup parent) {
                TextView tv = (TextView) super.getDropDownView(position, convertView, parent);
                tv.setBackgroundColor(COLOR_SURFACE);
                tv.setTextColor(COLOR_TEXT);
                tv.setPadding(dp(12), dp(12), dp(12), dp(12));
                return tv;
            }
        };
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerPeople.setAdapter(adapter);

        if (selectedPersonIndex >= 0 && selectedPersonIndex < people.size()) {
            spinnerPeople.setSelection(selectedPersonIndex, false);
        }

        spinnerPeople.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                selectedPersonIndex = position;
                refreshUI();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
    }

    private void showPersonDialog(Person existing, int index) {
        boolean isEdit = (existing != null);
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle(isEdit ? "تعديل بيانات الشخص" : "إضافة شخص جديد");

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(10), dp(16), dp(4));

        final EditText etName = new EditText(this);
        etName.setHint("اسم الشخص");
        etName.setInputType(InputType.TYPE_CLASS_TEXT);
        if (isEdit) etName.setText(existing.name);
        box.addView(etName);

        final EditText etPhone = new EditText(this);
        etPhone.setHint("رقم الهاتف (اختياري)");
        etPhone.setInputType(InputType.TYPE_CLASS_PHONE);
        if (isEdit && existing.phone != null) etPhone.setText(existing.phone);
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(-1, -2);
        pp.topMargin = dp(8);
        box.addView(etPhone, pp);

        builder.setView(box);

        builder.setPositiveButton(isEdit ? "حفظ التعديل" : "إضافة", (dialog, which) -> {
            String name = etName.getText().toString().trim();
            String phone = etPhone.getText().toString().trim();
            if (name.isEmpty()) {
                Toast.makeText(this, "اكتب اسم الشخص أولاً", Toast.LENGTH_SHORT).show();
                return;
            }
            if (isEdit) {
                existing.name = name;
                existing.phone = phone;
                selectedPersonIndex = index;
            } else {
                people.add(new Person(name, phone));
                selectedPersonIndex = people.size() - 1;
            }
            saveData();
            setupPeopleSpinner();
            refreshUI();
        });

        if (isEdit && people.size() > 1) {
            builder.setNeutralButton("حذف الشخص", (dialog, which) -> {
                people.remove(index);
                if (selectedPersonIndex >= people.size()) {
                    selectedPersonIndex = Math.max(0, people.size() - 1);
                }
                saveData();
                setupPeopleSpinner();
                refreshUI();
            });
        }

        builder.setNegativeButton("إلغاء", null);
        builder.show();
    }

    private void addEntry(String type) {
        if (people.isEmpty()) return;

        String amountStr = etAmount.getText().toString().trim();
        if (amountStr.isEmpty()) {
            Toast.makeText(this, "أدخل المبلغ أولاً", Toast.LENGTH_SHORT).show();
            return;
        }

        double amount;
        try {
            amount = Double.parseDouble(amountStr);
            if (amount <= 0) {
                Toast.makeText(this, "المبلغ يجب أن يكون أكبر من صفر", Toast.LENGTH_SHORT).show();
                return;
            }
        } catch (NumberFormatException e) {
            Toast.makeText(this, "صيغة المبلغ غير صحيحة", Toast.LENGTH_SHORT).show();
            return;
        }

        String currency = "يمني";
        int checkedId = rgCurrency.getCheckedRadioButtonId();
        RadioButton rbSelected = findViewById(checkedId);
        if (rbSelected != null) {
            currency = rbSelected.getText().toString();
        }

        String note = etNote.getText().toString().trim();
        String now = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(new Date());

        Entry entry = new Entry();
        entry.id = String.valueOf(System.currentTimeMillis());
        entry.type = type;
        entry.amount = amount;
        entry.currency = currency;
        entry.note = note.isEmpty() ? "معاملة سوق" : note;
        entry.date = now;

        people.get(selectedPersonIndex).entries.add(0, entry);
        selectedCurrencyFilter = currency;
        saveData();

        etAmount.setText("");
        etNote.setText("");
        refreshUI();
        Toast.makeText(this, "تم حفظ المعاملة", Toast.LENGTH_SHORT).show();
    }

    private void showEditEntryDialog(Person person, Entry entry) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("تعديل المعاملة");

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(10), dp(16), dp(4));

        RadioGroup rgEditType = new RadioGroup(this);
        rgEditType.setOrientation(RadioGroup.HORIZONTAL);
        RadioButton rbEdAlayh = new RadioButton(this);
        rbEdAlayh.setId(View.generateViewId());
        rbEdAlayh.setText("عليه");
        RadioButton rbEdLeh = new RadioButton(this);
        rbEdLeh.setId(View.generateViewId());
        rbEdLeh.setText("له");
        rgEditType.addView(rbEdAlayh);
        rgEditType.addView(rbEdLeh);
        if ("LEH".equals(entry.type)) {
            rbEdLeh.setChecked(true);
        } else {
            rbEdAlayh.setChecked(true);
        }
        box.addView(rgEditType);

        final EditText etEdAmt = new EditText(this);
        etEdAmt.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        etEdAmt.setText(numFormat.format(entry.amount).replace(",", ""));
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(-1, -2);
        ap.topMargin = dp(8);
        box.addView(etEdAmt, ap);

        final EditText etEdNote = new EditText(this);
        etEdNote.setInputType(InputType.TYPE_CLASS_TEXT);
        etEdNote.setText(entry.note);
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(-1, -2);
        np.topMargin = dp(8);
        box.addView(etEdNote, np);

        builder.setView(box);

        builder.setPositiveButton("حفظ", (dialog, which) -> {
            try {
                double newAmt = Double.parseDouble(etEdAmt.getText().toString().trim());
                if (newAmt <= 0) {
                    Toast.makeText(this, "المبلغ غير صالح", Toast.LENGTH_SHORT).show();
                    return;
                }
                entry.type = rbEdLeh.isChecked() ? "LEH" : "ALAYH";
                entry.amount = newAmt;
                String newNote = etEdNote.getText().toString().trim();
                entry.note = newNote.isEmpty() ? "معاملة سوق" : newNote;
                saveData();
                refreshUI();
            } catch (Exception e) {
                Toast.makeText(this, "أدخل مبلغاً صحيحاً", Toast.LENGTH_SHORT).show();
            }
        });
        builder.setNegativeButton("إلغاء", null);
        builder.show();
    }

    private void refreshUI() {
        if (people.isEmpty()) return;

        if (selectedPersonIndex < 0 || selectedPersonIndex >= people.size()) {
            selectedPersonIndex = 0;
        }

        Person person = people.get(selectedPersonIndex);
        if (person.phone != null && !person.phone.trim().isEmpty()) {
            tvPersonPhone.setText("الرقم: " + person.phone.trim());
        } else {
            tvPersonPhone.setText("الرقم: غير مسجل");
        }

        double totalLeh = 0;
        double totalAlayh = 0;

        entriesContainer.removeAllViews();

        for (Entry e : person.entries) {
            if (!e.currency.equals(selectedCurrencyFilter)) continue;

            if ("LEH".equals(e.type)) {
                totalLeh += e.amount;
            } else {
                totalAlayh += e.amount;
            }

            boolean matchesSearch = searchQuery.isEmpty()
                    || e.note.toLowerCase(Locale.ROOT).contains(searchQuery)
                    || String.valueOf(e.amount).contains(searchQuery);
            if (!matchesSearch) continue;

            LinearLayout itemCard = new LinearLayout(this);
            itemCard.setOrientation(LinearLayout.VERTICAL);
            itemCard.setPadding(dp(12), dp(10), dp(12), dp(10));
            itemCard.setBackground(makeRoundedBg(COLOR_CARD, 12));

            LinearLayout topRow = new LinearLayout(this);
            topRow.setOrientation(LinearLayout.HORIZONTAL);

            TextView tvType = new TextView(this);
            boolean isLeh = "LEH".equals(e.type);
            tvType.setText(isLeh ? "⬇ له" : "⬆ عليه");
            tvType.setTextColor(isLeh ? COLOR_GREEN : COLOR_RED);
            tvType.setTypeface(Typeface.DEFAULT_BOLD);
            tvType.setTextSize(14);
            topRow.addView(tvType, new LinearLayout.LayoutParams(0, -2, 1f));

            TextView tvAmt = new TextView(this);
            tvAmt.setText(numFormat.format(e.amount) + " " + e.currency);
            tvAmt.setTextColor(COLOR_TEXT);
            tvAmt.setTypeface(Typeface.DEFAULT_BOLD);
            tvAmt.setTextSize(15);
            topRow.addView(tvAmt, new LinearLayout.LayoutParams(-2, -2));

            itemCard.addView(topRow);

            TextView tvNote = new TextView(this);
            tvNote.setText("البيان: " + e.note);
            tvNote.setTextColor(COLOR_TEXT);
            tvNote.setTextSize(13);
            LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(-1, -2);
            np.topMargin = dp(4);
            itemCard.addView(tvNote, np);

            LinearLayout bottomRow = new LinearLayout(this);
            bottomRow.setOrientation(LinearLayout.HORIZONTAL);
            bottomRow.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams brParams = new LinearLayout.LayoutParams(-1, -2);
            brParams.topMargin = dp(6);

            TextView tvDate = new TextView(this);
            tvDate.setText(e.date);
            tvDate.setTextColor(COLOR_MUTED);
            tvDate.setTextSize(11);
            bottomRow.addView(tvDate, new LinearLayout.LayoutParams(0, -2, 1f));

            Button btnEdit = makeButton("تعديل", COLOR_PRIMARY);
            btnEdit.setTextSize(11);
            btnEdit.setPadding(dp(10), dp(4), dp(10), dp(4));
            btnEdit.setOnClickListener(v -> showEditEntryDialog(person, e));
            LinearLayout.LayoutParams edBtnParams = new LinearLayout.LayoutParams(-2, -2);
            edBtnParams.rightMargin = dp(6);
            bottomRow.addView(btnEdit, edBtnParams);

            Button btnDel = makeButton("حذف", COLOR_RED);
            btnDel.setTextSize(11);
            btnDel.setPadding(dp(10), dp(4), dp(10), dp(4));
            btnDel.setOnClickListener(v -> new AlertDialog.Builder(MainActivity.this)
                    .setTitle("حذف المعاملة")
                    .setMessage("هل تريد حذف هذا القيد؟")
                    .setPositiveButton("حذف", (d, w) -> {
                        person.entries.remove(e);
                        saveData();
                        refreshUI();
                    })
                    .setNegativeButton("إلغاء", null)
                    .show());
            bottomRow.addView(btnDel, new LinearLayout.LayoutParams(-2, -2));

            itemCard.addView(bottomRow, brParams);

            LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(-1, -2);
            cardParams.bottomMargin = dp(8);
            entriesContainer.addView(itemCard, cardParams);
        }

        double net = totalLeh - totalAlayh;
        tvTotalLeh.setText(numFormat.format(totalLeh) + "\n" + selectedCurrencyFilter);
        tvTotalAlayh.setText(numFormat.format(totalAlayh) + "\n" + selectedCurrencyFilter);

        String status = net >= 0 ? "له" : "عليه";
        tvNetBalance.setText(numFormat.format(Math.abs(net)) + " (" + status + ")\n" + selectedCurrencyFilter);
    }

    private void saveData() {
        try {
            JSONArray arr = new JSONArray();
            for (Person p : people) {
                arr.put(p.toJson());
            }
            SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
            prefs.edit().putString(KEY_DATA, arr.toString()).apply();
        } catch (JSONException e) {
            Toast.makeText(this, "تعذر حفظ البيانات", Toast.LENGTH_SHORT).show();
        }
    }

    private void loadData() {
        people.clear();
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        String raw = prefs.getString(KEY_DATA, null);
        if (raw == null || raw.isEmpty()) return;

        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                people.add(Person.fromJson(arr.getJSONObject(i)));
            }
        } catch (JSONException ignored) {
        }
    }

    private LinearLayout makeCard() {
        LinearLayout card = new LinearLayout(this);
        card.setPadding(dp(12), dp(12), dp(12), dp(12));
        card.setBackground(makeRoundedBg(COLOR_SURFACE, 14));
        return card;
    }

    private TextView makeLabel(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(COLOR_MUTED);
        tv.setTextSize(12);
        return tv;
    }

    private TextView createSummaryColumn(LinearLayout parent, String title, int valueColor) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER);

        TextView lbl = new TextView(this);
        lbl.setText(title);
        lbl.setTextColor(COLOR_MUTED);
        lbl.setTextSize(12);
        col.addView(lbl);

        TextView val = new TextView(this);
        val.setText("0");
        val.setTextColor(valueColor);
        val.setTextSize(14);
        val.setTypeface(Typeface.DEFAULT_BOLD);
        val.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams vp = new LinearLayout.LayoutParams(-1, -2);
        vp.topMargin = dp(4);
        col.addView(val, vp);

        parent.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
        return val;
    }

    private void styleInput(EditText et) {
        et.setPadding(dp(12), dp(10), dp(12), dp(10));
        et.setBackground(makeRoundedBg(COLOR_CARD, 10));
        et.setTextSize(14);
    }

    private Button makeButton(String text, int bgColor) {
        Button btn = new Button(this);
        btn.setText(text);
        btn.setTextColor(Color.WHITE);
        btn.setTypeface(Typeface.DEFAULT_BOLD);
        btn.setAllCaps(false);
        btn.setBackground(makeRoundedBg(bgColor, 10));
        return btn;
    }

    private GradientDrawable makeRoundedBg(int color, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radiusDp));
        d.setStroke(dp(1), COLOR_BORDER);
        return d;
    }
}

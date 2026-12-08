package com.max.calculator;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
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

import java.text.DecimalFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends Activity {

    private static final String PREFS_NAME = "MarketLedgerPrefs";
    private static final String KEY_DATA = "ledger_data_v1";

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
        ArrayList<Entry> entries = new ArrayList<>();

        Person(String name) {
            this.name = name;
        }

        JSONObject toJson() throws JSONException {
            JSONObject obj = new JSONObject();
            obj.put("name", name);
            JSONArray arr = new JSONArray();
            for (Entry e : entries) {
                arr.put(e.toJson());
            }
            obj.put("entries", arr);
            return obj;
        }

        static Person fromJson(JSONObject obj) throws JSONException {
            Person p = new Person(obj.optString("name", "بدون اسم"));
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

    private Spinner spinnerPeople;
    private TextView tvTotalLeh;
    private TextView tvTotalAlayh;
    private TextView tvNetBalance;
    private LinearLayout entriesContainer;
    private EditText etAmount;
    private EditText etNote;
    private RadioGroup rgType;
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
            people.add(new Person("حساب السوق العام"));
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

        // العنوان وزر إضافة شخص
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);

        TextView tvTitle = new TextView(this);
        tvTitle.setText("📒 كشف الحسابات والمعاملات");
        tvTitle.setTextColor(COLOR_TEXT);
        tvTitle.setTextSize(18);
        tvTitle.setTypeface(Typeface.DEFAULT_BOLD);
        topBar.addView(tvTitle, new LinearLayout.LayoutParams(0, -2, 1f));

        Button btnAddPerson = makeButton("+ شخص جديد", COLOR_PRIMARY);
        btnAddPerson.setTextSize(13);
        btnAddPerson.setPadding(dp(12), dp(8), dp(12), dp(8));
        btnAddPerson.setOnClickListener(v -> showAddPersonDialog());
        topBar.addView(btnAddPerson, new LinearLayout.LayoutParams(-2, -2));

        root.addView(topBar, new LinearLayout.LayoutParams(-1, -2));

        // اختيار الشخص وتصفية العملة
        LinearLayout filterBox = makeCard();
        filterBox.setOrientation(LinearLayout.VERTICAL);

        TextView lblPerson = makeLabel("اختر الشخص / الحساب:");
        filterBox.addView(lblPerson);

        spinnerPeople = new Spinner(this);
        spinnerPeople.setBackgroundColor(COLOR_CARD);
        spinnerPeople.setPadding(dp(8), dp(10), dp(8), dp(10));
        LinearLayout.LayoutParams spParams = new LinearLayout.LayoutParams(-1, -2);
        spParams.topMargin = dp(6);
        filterBox.addView(spinnerPeople, spParams);

        TextView lblFilterCur = makeLabel("عرض ملخص وعملة الكشف:");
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

        // بطاقة الأرصدة (له / عليه / الرصيد)
        LinearLayout summaryBox = makeCard();
        summaryBox.setOrientation(LinearLayout.HORIZONTAL);

        tvTotalLeh = createSummaryColumn(summaryBox, "له", COLOR_GREEN);
        tvTotalAlayh = createSummaryColumn(summaryBox, "عليه", COLOR_RED);
        tvNetBalance = createSummaryColumn(summaryBox, "الرصيد", COLOR_TEXT);

        LinearLayout.LayoutParams sumParams = new LinearLayout.LayoutParams(-1, -2);
        sumParams.topMargin = dp(10);
        root.addView(summaryBox, sumParams);

        // نموذج إضافة قيد / معاملة
        LinearLayout addBox = makeCard();
        addBox.setOrientation(LinearLayout.VERTICAL);

        TextView lblAdd = new TextView(this);
        lblAdd.setText("إضافة قيد / طلب جديد");
        lblAdd.setTextColor(COLOR_TEXT);
        lblAdd.setTextSize(15);
        lblAdd.setTypeface(Typeface.DEFAULT_BOLD);
        addBox.addView(lblAdd);

        rgType = new RadioGroup(this);
        rgType.setOrientation(RadioGroup.HORIZONTAL);
        RadioButton rbAlayh = new RadioButton(this);
        rbAlayh.setId(View.generateViewId());
        rbAlayh.setText("عليه (صرف/طلب)");
        rbAlayh.setTextColor(COLOR_TEXT);
        rbAlayh.setChecked(true);

        RadioButton rbLeh = new RadioButton(this);
        rbLeh.setId(View.generateViewId());
        rbLeh.setText("له (أعطى/رصيد له)");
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
        etNote.setHint("البيان (مثال: أغراض السوق، قات، كذا...)");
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

        // سجل المعاملات
        TextView lblHistory = new TextView(this);
        lblHistory.setText("سجل المعاملات (اضغط مطولاً على قيد لحذفه)");
        lblHistory.setTextColor(COLOR_TEXT);
        lblHistory.setTextSize(15);
        lblHistory.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams histLblParams = new LinearLayout.LayoutParams(-1, -2);
        histLblParams.topMargin = dp(14);
        histLblParams.bottomMargin = dp(6);
        root.addView(lblHistory, histLblParams);

        entriesContainer = new LinearLayout(this);
        entriesContainer.setOrientation(LinearLayout.VERTICAL);
        root.addView(entriesContainer, new LinearLayout.LayoutParams(-1, -2));

        setContentView(scrollView);

        setupPeopleSpinner();
        refreshUI();
    }

    private void setupPeopleSpinner() {
        ArrayList<String> names = new ArrayList<>();
        for (Person p : people) {
            names.add(p.name);
        }

        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_item, names);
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

    private void showAddPersonDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("إضافة شخص / حساب جديد");

        final EditText input = new EditText(this);
        input.setHint("اسم الشخص");
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        builder.setView(input);

        builder.setPositiveButton("إضافة", (dialog, which) -> {
            String name = input.getText().toString().trim();
            if (name.isEmpty()) {
                Toast.makeText(this, "اكتب اسم الشخص أولاً", Toast.LENGTH_SHORT).show();
                return;
            }
            people.add(new Person(name));
            selectedPersonIndex = people.size() - 1;
            saveData();
            setupPeopleSpinner();
            refreshUI();
        });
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

    private void refreshUI() {
        if (people.isEmpty()) return;

        if (selectedPersonIndex < 0 || selectedPersonIndex >= people.size()) {
            selectedPersonIndex = 0;
        }

        Person person = people.get(selectedPersonIndex);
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

            TextView tvDate = new TextView(this);
            tvDate.setText(e.date);
            tvDate.setTextColor(COLOR_MUTED);
            tvDate.setTextSize(11);
            LinearLayout.LayoutParams dpParams = new LinearLayout.LayoutParams(-1, -2);
            dpParams.topMargin = dp(3);
            itemCard.addView(tvDate, dpParams);

            itemCard.setOnLongClickListener(v -> {
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle("حذف المعاملة")
                        .setMessage("هل تريد حذف هذا القيد؟")
                        .setPositiveButton("حذف", (d, w) -> {
                            person.entries.remove(e);
                            saveData();
                            refreshUI();
                        })
                        .setNegativeButton("إلغاء", null)
                        .show();
                return true;
            });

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

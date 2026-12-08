package com.max.calculator;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.DecimalFormat;

public class MainActivity extends Activity {

    private static final int COLOR_BG = 0xFF0D1117;
    private static final int COLOR_SURFACE = 0xFF161B22;
    private static final int COLOR_NUM_BTN = 0xFF21262D;
    private static final int COLOR_OP_BTN = 0xFF1F6FEB;
    private static final int COLOR_ACTION_BTN = 0xFF30363D;
    private static final int COLOR_EQ_BTN = 0xFF238636;
    private static final int COLOR_TEXT = 0xFFE6EDF3;
    private static final int COLOR_MUTED = 0xFF8B949E;

    private TextView tvExpression;
    private TextView tvDisplay;

    private double firstValue = Double.NaN;
    private char currentOp = ' ';
    private boolean isNewInput = true;

    private final DecimalFormat df = new DecimalFormat("#.##########");

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        getWindow().setStatusBarColor(COLOR_BG);
        getWindow().setNavigationBarColor(COLOR_BG);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(COLOR_BG);
        root.setPadding(dp(12), dp(16), dp(12), dp(16));

        // شاشة العرض
        LinearLayout displayBox = new LinearLayout(this);
        displayBox.setOrientation(LinearLayout.VERTICAL);
        displayBox.setGravity(Gravity.BOTTOM | Gravity.END);
        displayBox.setPadding(dp(16), dp(20), dp(16), dp(20));

        GradientDrawable boxBg = new GradientDrawable();
        boxBg.setColor(COLOR_SURFACE);
        boxBg.setCornerRadius(dp(16));
        boxBg.setStroke(dp(1), 0xFF30363D);
        displayBox.setBackground(boxBg);

        tvExpression = new TextView(this);
        tvExpression.setText("");
        tvExpression.setTextColor(COLOR_MUTED);
        tvExpression.setTextSize(18);
        tvExpression.setGravity(Gravity.END);
        displayBox.addView(tvExpression);

        tvDisplay = new TextView(this);
        tvDisplay.setText("0");
        tvDisplay.setTextColor(COLOR_TEXT);
        tvDisplay.setTextSize(38);
        tvDisplay.setTypeface(Typeface.DEFAULT_BOLD);
        tvDisplay.setGravity(Gravity.END);
        tvDisplay.setMaxLines(1);
        LinearLayout.LayoutParams dispParams = new LinearLayout.LayoutParams(-1, -2);
        dispParams.topMargin = dp(8);
        displayBox.addView(tvDisplay, dispParams);

        LinearLayout.LayoutParams boxParams = new LinearLayout.LayoutParams(-1, 0, 1.2f);
        boxParams.bottomMargin = dp(14);
        root.addView(displayBox, boxParams);

        // صفوف الأزرار
        String[][] rows = {
                {"C", "⌫", "%", "/"},
                {"7", "8", "9", "*"},
                {"4", "5", "6", "-"},
                {"1", "2", "3", "+"},
                {"0", ".", "="}
        };

        for (String[] row : rows) {
            LinearLayout rowLayout = new LinearLayout(this);
            rowLayout.setOrientation(LinearLayout.HORIZONTAL);
            rowLayout.setGravity(Gravity.CENTER);

            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, 0, 1f);
            rowParams.bottomMargin = dp(10);

            for (String label : row) {
                Button btn = new Button(this);
                btn.setText(label);
                btn.setTextSize(20);
                btn.setAllCaps(false);
                btn.setTypeface(Typeface.DEFAULT_BOLD);
                btn.setTextColor(Color.WHITE);
                btn.setPadding(0, 0, 0, 0);

                int bgColor = getButtonColor(label);
                GradientDrawable btnBg = new GradientDrawable();
                btnBg.setColor(bgColor);
                btnBg.setCornerRadius(dp(14));
                btn.setBackground(btnBg);

                float weight = label.equals("0") ? 2f : 1f;
                LinearLayout.LayoutParams btnParams = new LinearLayout.LayoutParams(0, -1, weight);
                btnParams.setMargins(dp(5), 0, dp(5), 0);

                btn.setOnClickListener(v -> handleButtonClick(label));
                rowLayout.addView(btn, btnParams);
            }

            root.addView(rowLayout, rowParams);
        }

        setContentView(root);
    }

    private int getButtonColor(String label) {
        if (label.equals("=")) return COLOR_EQ_BTN;
        if (label.equals("/") || label.equals("*") || label.equals("-") || label.equals("+")) {
            return COLOR_OP_BTN;
        }
        if (label.equals("C") || label.equals("⌫") || label.equals("%")) {
            return COLOR_ACTION_BTN;
        }
        return COLOR_NUM_BTN;
    }

    private void handleButtonClick(String label) {
        String currentText = tvDisplay.getText().toString();

        if (label.equals("C")) {
            firstValue = Double.NaN;
            currentOp = ' ';
            isNewInput = true;
            tvExpression.setText("");
            tvDisplay.setText("0");
            return;
        }

        if (label.equals("⌫")) {
            if (currentText.startsWith("خطأ") || currentText.length() <= 1 || isNewInput) {
                tvDisplay.setText("0");
                isNewInput = true;
            } else {
                tvDisplay.setText(currentText.substring(0, currentText.length() - 1));
            }
            return;
        }

        if (label.equals("%")) {
            try {
                double val = Double.parseDouble(currentText) / 100.0;
                tvDisplay.setText(df.format(val));
                isNewInput = true;
            } catch (Exception ignored) {
            }
            return;
        }

        if (label.equals(".")) {
            if (isNewInput || currentText.startsWith("خطأ")) {
                tvDisplay.setText("0.");
                isNewInput = false;
            } else if (!currentText.contains(".")) {
                tvDisplay.append(".");
            }
            return;
        }

        if (label.equals("+") || label.equals("-") || label.equals("*") || label.equals("/")) {
            char op = label.charAt(0);
            if (!Double.isNaN(firstValue) && !isNewInput) {
                calculate(false);
            } else {
                try {
                    firstValue = Double.parseDouble(currentText);
                } catch (Exception e) {
                    firstValue = 0;
                }
            }
            currentOp = op;
            isNewInput = true;
            tvExpression.setText(df.format(firstValue) + " " + op);
            return;
        }

        if (label.equals("=")) {
            if (!Double.isNaN(firstValue) && currentOp != ' ') {
                calculate(true);
            }
            return;
        }

        // أرقام 0-9
        if (isNewInput || currentText.equals("0") || currentText.startsWith("خطأ")) {
            tvDisplay.setText(label);
            isNewInput = false;
        } else {
            tvDisplay.append(label);
        }
    }

    private void calculate(boolean isFinalEquals) {
        double secondValue;
        try {
            secondValue = Double.parseDouble(tvDisplay.getText().toString());
        } catch (Exception e) {
            secondValue = 0;
        }

        double result = 0;
        switch (currentOp) {
            case '+':
                result = firstValue + secondValue;
                break;
            case '-':
                result = firstValue - secondValue;
                break;
            case '*':
                result = firstValue * secondValue;
                break;
            case '/':
                if (secondValue == 0) {
                    tvDisplay.setText("خطأ: قسمة على صفر");
                    tvExpression.setText("");
                    firstValue = Double.NaN;
                    currentOp = ' ';
                    isNewInput = true;
                    return;
                }
                result = firstValue / secondValue;
                break;
        }

        if (isFinalEquals) {
            tvExpression.setText(df.format(firstValue) + " " + currentOp + " " + df.format(secondValue) + " =");
            firstValue = Double.NaN;
            currentOp = ' ';
            isNewInput = true;
        } else {
            firstValue = result;
            isNewInput = true;
        }

        tvDisplay.setText(df.format(result));
    }
}

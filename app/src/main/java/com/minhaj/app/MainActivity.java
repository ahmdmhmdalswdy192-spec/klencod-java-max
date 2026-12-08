package com.minhaj.app;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class MainActivity extends Activity {

    private static final int BG_DARK = 0xFF090D16;
    private static final int SURFACE_CARD = 0xFF111827;
    private static final int CELL_BG = 0xFF1E293B;
    private static final int CELL_WIN = 0xFF14532D;
    private static final int BORDER_COLOR = 0xFF334155;
    private static final int COLOR_O = 0xFF38BDF8;
    private static final int COLOR_X = 0xFFF87171;
    private static final int ACCENT_BLUE = 0xFF2563EB;
    private static final int ACCENT_PURPLE = 0xFF7C3AED;
    private static final int ACCENT_RED = 0xFFDC2626;
    private static final int TEXT_MAIN = 0xFFF8FAFC;
    private static final int TEXT_MUTED = 0xFF94A3B8;

    private final String[] board = new String[9];
    private final Button[] cells = new Button[9];
    private final Random random = new Random();

    private boolean vsBot = true;
    private String currentTurn = "O";
    private boolean gameOver = false;
    private int[] winningLine = null;

    private int scoreO = 0;
    private int scoreX = 0;
    private int draws = 0;

    private TextView tvStatus;
    private TextView tvScoreO;
    private TextView tvScoreDraw;
    private TextView tvScoreX;
    private Button btnMode;

    private int dp(int val) {
        return Math.round(val * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        try {
            getWindow().setStatusBarColor(BG_DARK);
            getWindow().setNavigationBarColor(BG_DARK);
        } catch (Exception ignored) {
        }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG_DARK);
        root.setPadding(dp(14), dp(18), dp(14), dp(18));
        setContentView(root);

        // بطاقة العنوان
        LinearLayout headerCard = makeCard(SURFACE_CARD, BORDER_COLOR, 16);
        headerCard.setOrientation(LinearLayout.VERTICAL);
        headerCard.setGravity(Gravity.CENTER);

        TextView tvTitle = new TextView(this);
        tvTitle.setText("لعبة O - X • إصدار 2027");
        tvTitle.setTextColor(TEXT_MAIN);
        tvTitle.setTextSize(20);
        tvTitle.setTypeface(Typeface.DEFAULT_BOLD);
        tvTitle.setGravity(Gravity.CENTER);
        tvTitle.setTextDirection(View.TEXT_DIRECTION_RTL);
        headerCard.addView(tvTitle);

        tvStatus = new TextView(this);
        tvStatus.setTextColor(0xFFFACC15);
        tvStatus.setTextSize(15);
        tvStatus.setTypeface(Typeface.DEFAULT_BOLD);
        tvStatus.setGravity(Gravity.CENTER);
        tvStatus.setTextDirection(View.TEXT_DIRECTION_RTL);
        LinearLayout.LayoutParams stLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        stLp.topMargin = dp(6);
        headerCard.addView(tvStatus, stLp);

        root.addView(headerCard, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        // لوحة النتائج (O | تعادل | X)
        LinearLayout scoreRow = new LinearLayout(this);
        scoreRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams scRowLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        scRowLp.topMargin = dp(10);
        root.addView(scoreRow, scRowLp);

        tvScoreO = makeScoreBox(scoreRow, "لاعب O", COLOR_O, true);
        tvScoreDraw = makeScoreBox(scoreRow, "تعادل", TEXT_MUTED, true);
        tvScoreX = makeScoreBox(scoreRow, "لاعب X", COLOR_X, false);

        // شبكة 3x3 المربعة
        LinearLayout boardCard = makeCard(SURFACE_CARD, BORDER_COLOR, 18);
        boardCard.setOrientation(LinearLayout.VERTICAL);
        boardCard.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams bCardLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        bCardLp.topMargin = dp(12);
        bCardLp.bottomMargin = dp(12);
        root.addView(boardCard, bCardLp);

        for (int r = 0; r < 3; r++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
            if (r > 0) {
                rowLp.topMargin = dp(10);
            }

            for (int c = 0; c < 3; c++) {
                final int idx = r * 3 + c;
                Button cell = new Button(this);
                cell.setText("");
                cell.setTextSize(32);
                cell.setTypeface(Typeface.DEFAULT_BOLD);
                cell.setGravity(Gravity.CENTER);
                cell.setAllCaps(false);
                cell.setBackground(makeRounded(CELL_BG, BORDER_COLOR, 14, 2));
                cell.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        handleCellClick(idx);
                    }
                });

                LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                        0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
                if (c > 0) {
                    cLp.leftMargin = dp(10);
                }
                row.addView(cell, cLp);
                cells[idx] = cell;
            }
            boardCard.addView(row, rowLp);
        }

        // أزرار التحكم السفلية
        LinearLayout bottomControls = new LinearLayout(this);
        bottomControls.setOrientation(LinearLayout.HORIZONTAL);

        btnMode = new Button(this);
        btnMode.setTextColor(Color.WHITE);
        btnMode.setTextSize(14);
        btnMode.setTypeface(Typeface.DEFAULT_BOLD);
        btnMode.setAllCaps(false);
        btnMode.setTextDirection(View.TEXT_DIRECTION_RTL);
        btnMode.setBackground(makeRounded(ACCENT_PURPLE, 0xFFA78BFA, 12, 1));
        btnMode.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                vsBot = !vsBot;
                refreshModeLabel();
                startNewRound();
            }
        });
        LinearLayout.LayoutParams modeLp = new LinearLayout.LayoutParams(
                0, dp(48), 1.15f);
        modeLp.rightMargin = dp(8);
        bottomControls.addView(btnMode, modeLp);

        Button btnRestart = new Button(this);
        btnRestart.setText("جولة جديدة");
        btnRestart.setTextColor(Color.WHITE);
        btnRestart.setTextSize(14);
        btnRestart.setTypeface(Typeface.DEFAULT_BOLD);
        btnRestart.setAllCaps(false);
        btnRestart.setTextDirection(View.TEXT_DIRECTION_RTL);
        btnRestart.setBackground(makeRounded(ACCENT_BLUE, 0xFF60A5FA, 12, 1));
        btnRestart.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startNewRound();
            }
        });
        LinearLayout.LayoutParams resLp = new LinearLayout.LayoutParams(
                0, dp(48), 1f);
        resLp.rightMargin = dp(8);
        bottomControls.addView(btnRestart, resLp);

        Button btnResetScore = new Button(this);
        btnResetScore.setText("تصفير");
        btnResetScore.setTextColor(Color.WHITE);
        btnResetScore.setTextSize(14);
        btnResetScore.setTypeface(Typeface.DEFAULT_BOLD);
        btnResetScore.setAllCaps(false);
        btnResetScore.setTextDirection(View.TEXT_DIRECTION_RTL);
        btnResetScore.setBackground(makeRounded(ACCENT_RED, 0xFFFCA5A5, 12, 1));
        btnResetScore.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                scoreO = 0;
                scoreX = 0;
                draws = 0;
                startNewRound();
            }
        });
        bottomControls.addView(btnResetScore, new LinearLayout.LayoutParams(
                0, dp(48), 0.75f));

        root.addView(bottomControls, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        refreshModeLabel();
        startNewRound();
    }

    private TextView makeScoreBox(LinearLayout parent, String label, int titleColor, boolean hasRightMargin) {
        LinearLayout box = makeCard(SURFACE_CARD, BORDER_COLOR, 14);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);

        TextView lbl = new TextView(this);
        lbl.setText(label);
        lbl.setTextColor(titleColor);
        lbl.setTextSize(12);
        lbl.setTypeface(Typeface.DEFAULT_BOLD);
        lbl.setGravity(Gravity.CENTER);
        lbl.setTextDirection(View.TEXT_DIRECTION_RTL);
        box.addView(lbl);

        TextView val = new TextView(this);
        val.setText("0");
        val.setTextColor(TEXT_MAIN);
        val.setTextSize(18);
        val.setTypeface(Typeface.DEFAULT_BOLD);
        val.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams vLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        vLp.topMargin = dp(2);
        box.addView(val, vLp);

        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        if (hasRightMargin) {
            bLp.rightMargin = dp(8);
        }
        parent.addView(box, bLp);
        return val;
    }

    private void refreshModeLabel() {
        btnMode.setText(vsBot ? "الوضع: ضد روبوت" : "الوضع: لاعبان");
    }

    private void startNewRound() {
        for (int i = 0; i < 9; i++) {
            board[i] = "";
            if (cells[i] != null) {
                cells[i].setText("");
                cells[i].setTextColor(TEXT_MAIN);
                cells[i].setBackground(makeRounded(CELL_BG, BORDER_COLOR, 14, 2));
            }
        }
        winningLine = null;
        gameOver = false;
        currentTurn = "O";
        updateScoreViews();
        updateStatus(vsBot ? "دورك الآن (O)" : "الدور الآن: O");
    }

    private void handleCellClick(int idx) {
        if (gameOver || idx < 0 || idx >= 9 || !"".equals(board[idx])) {
            return;
        }

        if (vsBot) {
            if (!"O".equals(currentTurn)) return;
            placeMark(idx, "O");
            if (!gameOver && "X".equals(currentTurn)) {
                int botMove = chooseBotMove();
                if (botMove != -1) {
                    placeMark(botMove, "X");
                }
            }
        } else {
            placeMark(idx, currentTurn);
        }
    }

    private void placeMark(int idx, String mark) {
        board[idx] = mark;
        cells[idx].setText(mark);
        cells[idx].setTextColor("O".equals(mark) ? COLOR_O : COLOR_X);

        String winner = evaluateWinner();
        if (!"".equals(winner)) {
            gameOver = true;
            highlightWinLine();
            if ("O".equals(winner)) scoreO++;
            else scoreX++;
            updateScoreViews();
            if (vsBot) {
                updateStatus("O".equals(winner) ? "مبروك! فزت أنت (O)" : "فاز الروبوت (X)");
            } else {
                updateStatus("الفائز في الجولة: " + winner);
            }
            return;
        }

        if (isBoardFull()) {
            gameOver = true;
            draws++;
            updateScoreViews();
            updateStatus("انتهت الجولة بتعادل");
            return;
        }

        currentTurn = "O".equals(mark) ? "X" : "O";
        if (vsBot) {
            updateStatus("O".equals(currentTurn) ? "دورك الآن (O)" : "دور الروبوت (X)...");
        } else {
            updateStatus("الدور الآن: " + currentTurn);
        }
    }

    private int chooseBotMove() {
        // 1. فوز مباشر للروبوت (X)
        for (int i = 0; i < 9; i++) {
            if ("".equals(board[i])) {
                board[i] = "X";
                boolean win = "X".equals(evaluateWinner());
                board[i] = "";
                if (win) return i;
            }
        }

        // 2. منع فوز اللاعب (O)
        for (int i = 0; i < 9; i++) {
            if ("".equals(board[i])) {
                board[i] = "O";
                boolean block = "O".equals(evaluateWinner());
                board[i] = "";
                if (block) return i;
            }
        }

        // 3. أخذ المربع الأوسط
        if ("".equals(board[4])) return 4;

        // 4. أخذ زاوية متاحة
        int[] corners = {0, 2, 6, 8};
        List<Integer> freeCorners = new ArrayList<Integer>();
        for (int c : corners) {
            if ("".equals(board[c])) freeCorners.add(c);
        }
        if (!freeCorners.isEmpty()) {
            return freeCorners.get(random.nextInt(freeCorners.size()));
        }

        // 5. أي خانة متبقية
        List<Integer> freeAll = new ArrayList<Integer>();
        for (int i = 0; i < 9; i++) {
            if ("".equals(board[i])) freeAll.add(i);
        }
        if (freeAll.isEmpty()) return -1;
        return freeAll.get(random.nextInt(freeAll.size()));
    }

    private String evaluateWinner() {
        int[][] lines = {
                {0, 1, 2}, {3, 4, 5}, {6, 7, 8},
                {0, 3, 6}, {1, 4, 7}, {2, 5, 8},
                {0, 4, 8}, {2, 4, 6}
        };
        for (int[] line : lines) {
            String a = board[line[0]];
            if (!"".equals(a) && a.equals(board[line[1]]) && a.equals(board[line[2]])) {
                winningLine = line;
                return a;
            }
        }
        return "";
    }

    private void highlightWinLine() {
        if (winningLine == null) return;
        for (int pos : winningLine) {
            if (pos >= 0 && pos < 9 && cells[pos] != null) {
                cells[pos].setBackground(makeRounded(CELL_WIN, 0xFF4ADE80, 14, 3));
            }
        }
    }

    private boolean isBoardFull() {
        for (String s : board) {
            if ("".equals(s)) return false;
        }
        return true;
    }

    private void updateStatus(String text) {
        if (tvStatus != null) tvStatus.setText(text);
    }

    private void updateScoreViews() {
        if (tvScoreO != null) tvScoreO.setText(String.valueOf(scoreO));
        if (tvScoreDraw != null) tvScoreDraw.setText(String.valueOf(draws));
        if (tvScoreX != null) tvScoreX.setText(String.valueOf(scoreX));
    }

    private LinearLayout makeCard(int bg, int stroke, int radiusDp) {
        LinearLayout card = new LinearLayout(this);
        card.setPadding(dp(12), dp(12), dp(12), dp(12));
        card.setBackground(makeRounded(bg, stroke, radiusDp, 1));
        return card;
    }

    private GradientDrawable makeRounded(int fillColor, int strokeColor, int radiusDp, int strokeDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(fillColor);
        gd.setCornerRadius(dp(radiusDp));
        gd.setStroke(dp(strokeDp), strokeColor);
        return gd;
    }
}

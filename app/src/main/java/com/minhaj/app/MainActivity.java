package com.minhaj.app;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Random;

public class MainActivity extends Activity {

    private final String[] cells = new String[9];
    private final Button[] buttons = new Button[9];
    private final Random random = new Random();

    private String mySymbol = "O";
    private String enemySymbol = "X";
    private String currentTurn = "O";
    private boolean vsBot = false;
    private boolean gameOver = false;

    private int scoreO = 0;
    private int scoreX = 0;

    private TextView tvTurn;
    private TextView tvScore;
    private Button btnMode;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.BLACK);
        root.setPadding(24, 28, 24, 28);

        TextView title = new TextView(this);
        title.setText("O - X (9 مربعات)");
        title.setTextColor(Color.WHITE);
        title.setTextSize(22);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setGravity(Gravity.CENTER);
        root.addView(title);

        tvTurn = new TextView(this);
        tvTurn.setTextColor(Color.YELLOW);
        tvTurn.setTextSize(17);
        tvTurn.setTypeface(Typeface.DEFAULT_BOLD);
        tvTurn.setGravity(Gravity.CENTER);
        tvTurn.setPadding(0, 12, 0, 6);
        root.addView(tvTurn);

        tvScore = new TextView(this);
        tvScore.setTextColor(Color.WHITE);
        tvScore.setTextSize(15);
        tvScore.setGravity(Gravity.CENTER);
        tvScore.setPadding(0, 0, 0, 16);
        root.addView(tvScore);

        // 3 صفوف × 3 أعمدة = 9 مربعات
        for (int row = 0; row < 3; row++) {
            LinearLayout rowLayout = new LinearLayout(this);
            rowLayout.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, 190);
            if (row > 0) {
                rowParams.topMargin = 10;
            }

            for (int col = 0; col < 3; col++) {
                final int index = row * 3 + col;
                Button btn = new Button(this);
                btn.setText("");
                btn.setTextSize(30);
                btn.setTypeface(Typeface.DEFAULT_BOLD);
                btn.setTextColor(Color.WHITE);
                btn.setBackgroundColor(Color.DKGRAY);
                btn.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        onSquareClick(index);
                    }
                });

                LinearLayout.LayoutParams btnParams = new LinearLayout.LayoutParams(
                        0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
                if (col > 0) {
                    btnParams.leftMargin = 10;
                }
                rowLayout.addView(btn, btnParams);
                buttons[index] = btn;
            }
            root.addView(rowLayout, rowParams);
        }

        LinearLayout bottomRow = new LinearLayout(this);
        bottomRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams bottomParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        bottomParams.topMargin = 20;

        btnMode = new Button(this);
        btnMode.setTextColor(Color.WHITE);
        btnMode.setBackgroundColor(Color.BLUE);
        btnMode.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                vsBot = !vsBot;
                updateModeLabel();
                resetRound();
            }
        });
        LinearLayout.LayoutParams modeParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        modeParams.rightMargin = 10;
        bottomRow.addView(btnMode, modeParams);

        Button btnNewRound = new Button(this);
        btnNewRound.setText("جولة جديدة");
        btnNewRound.setTextColor(Color.WHITE);
        btnNewRound.setBackgroundColor(Color.RED);
        btnNewRound.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                resetRound();
            }
        });
        bottomRow.addView(btnNewRound, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        root.addView(bottomRow, bottomParams);

        setContentView(root);
        updateModeLabel();
        resetRound();
    }

    private void updateModeLabel() {
        btnMode.setText(vsBot ? "ضد روبوت" : "لاعبان (O / X)");
    }

    private void resetRound() {
        for (int i = 0; i < 9; i++) {
            cells[i] = "";
            if (buttons[i] != null) {
                buttons[i].setText("");
                buttons[i].setTextColor(Color.WHITE);
            }
        }
        gameOver = false;
        currentTurn = mySymbol; // يبدأ بـ O
        updateStatus("الدور الآن: " + currentTurn);
        updateScore();
    }

    private void onSquareClick(int idx) {
        if (gameOver || idx < 0 || idx >= 9 || !"".equals(cells[idx])) {
            return;
        }

        if (vsBot) {
            if (!mySymbol.equals(currentTurn)) return;
            markSquare(idx, mySymbol);
            if (!gameOver && enemySymbol.equals(currentTurn)) {
                int botIdx = chooseBotSquare();
                if (botIdx != -1) {
                    markSquare(botIdx, enemySymbol);
                }
            }
        } else {
            markSquare(idx, currentTurn);
        }
    }

    private void markSquare(int idx, String symbol) {
        cells[idx] = symbol;
        buttons[idx].setText(symbol);
        buttons[idx].setTextColor("O".equals(symbol) ? Color.CYAN : Color.RED);

        String winner = checkWinner();
        if (!"".equals(winner)) {
            gameOver = true;
            if ("O".equals(winner)) scoreO++;
            else scoreX++;
            updateScore();
            updateStatus("الفائز: " + winner);
            return;
        }

        if (isBoardFull()) {
            gameOver = true;
            updateStatus("تعادل!");
            return;
        }

        currentTurn = "O".equals(symbol) ? enemySymbol : mySymbol;
        updateStatus("الدور الآن: " + currentTurn);
    }

    private int chooseBotSquare() {
        for (int i = 0; i < 9; i++) {
            if ("".equals(cells[i])) {
                cells[i] = enemySymbol;
                boolean win = enemySymbol.equals(checkWinner());
                cells[i] = "";
                if (win) return i;
            }
        }

        for (int i = 0; i < 9; i++) {
            if ("".equals(cells[i])) {
                cells[i] = mySymbol;
                boolean block = mySymbol.equals(checkWinner());
                cells[i] = "";
                if (block) return i;
            }
        }

        if ("".equals(cells[4])) return 4;

        int[] free = new int[9];
        int count = 0;
        for (int i = 0; i < 9; i++) {
            if ("".equals(cells[i])) {
                free[count++] = i;
            }
        }
        if (count == 0) return -1;
        return free[random.nextInt(count)];
    }

    private String checkWinner() {
        int[][] lines = {
                {0, 1, 2}, {3, 4, 5}, {6, 7, 8},
                {0, 3, 6}, {1, 4, 7}, {2, 5, 8},
                {0, 4, 8}, {2, 4, 6}
        };
        for (int i = 0; i < lines.length; i++) {
            int a = lines[i][0];
            int b = lines[i][1];
            int c = lines[i][2];
            if (!"".equals(cells[a]) && cells[a].equals(cells[b]) && cells[a].equals(cells[c])) {
                return cells[a];
            }
        }
        return "";
    }

    private boolean isBoardFull() {
        for (int i = 0; i < 9; i++) {
            if ("".equals(cells[i])) return false;
        }
        return true;
    }

    private void updateStatus(String text) {
        if (tvTurn != null) tvTurn.setText(text);
    }

    private void updateScore() {
        if (tvScore != null) {
            tvScore.setText("O: " + scoreO + "  |  X: " + scoreX);
        }
    }
}

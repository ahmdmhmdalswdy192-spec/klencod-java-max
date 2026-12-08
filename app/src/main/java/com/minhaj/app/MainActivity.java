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

    private final String[] grid = new String[9];
    private final Button[] boxes = new Button[9];
    private final Random random = new Random();

    private boolean vsBot = true;
    private String turn = "X";
    private boolean over = false;
    private int scoreX = 0;
    private int scoreO = 0;

    private TextView statusText;
    private TextView scoreText;
    private Button modeBtn;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.BLACK);
        root.setPadding(24, 28, 24, 28);

        TextView title = new TextView(this);
        title.setText("لعبة المربعات (O - X)");
        title.setTextColor(Color.WHITE);
        title.setTextSize(22);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setGravity(Gravity.CENTER);
        root.addView(title);

        statusText = new TextView(this);
        statusText.setTextColor(Color.YELLOW);
        statusText.setTextSize(16);
        statusText.setGravity(Gravity.CENTER);
        statusText.setPadding(0, 12, 0, 6);
        root.addView(statusText);

        scoreText = new TextView(this);
        scoreText.setTextColor(Color.WHITE);
        scoreText.setTextSize(15);
        scoreText.setGravity(Gravity.CENTER);
        scoreText.setPadding(0, 0, 0, 16);
        root.addView(scoreText);

        for (int r = 0; r < 3; r++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, 190);
            if (r > 0) {
                rowParams.topMargin = 10;
            }

            for (int c = 0; c < 3; c++) {
                final int idx = r * 3 + c;
                Button box = new Button(this);
                box.setText("");
                box.setTextSize(28);
                box.setTypeface(Typeface.DEFAULT_BOLD);
                box.setTextColor(Color.WHITE);
                box.setBackgroundColor(Color.DKGRAY);
                box.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        onBoxClick(idx);
                    }
                });

                LinearLayout.LayoutParams boxParams = new LinearLayout.LayoutParams(
                        0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
                if (c > 0) {
                    boxParams.leftMargin = 10;
                }
                row.addView(box, boxParams);
                boxes[idx] = box;
            }
            root.addView(row, rowParams);
        }

        LinearLayout bottomBar = new LinearLayout(this);
        bottomBar.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams bottomParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        bottomParams.topMargin = 20;

        modeBtn = new Button(this);
        modeBtn.setTextColor(Color.WHITE);
        modeBtn.setBackgroundColor(Color.BLUE);
        modeBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                vsBot = !vsBot;
                updateModeText();
                startNewRound();
            }
        });
        LinearLayout.LayoutParams mParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        mParams.rightMargin = 10;
        bottomBar.addView(modeBtn, mParams);

        Button resetBtn = new Button(this);
        resetBtn.setText("جولة جديدة");
        resetBtn.setTextColor(Color.WHITE);
        resetBtn.setBackgroundColor(Color.RED);
        resetBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startNewRound();
            }
        });
        bottomBar.addView(resetBtn, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        root.addView(bottomBar, bottomParams);

        setContentView(root);
        updateModeText();
        startNewRound();
    }

    private void updateModeText() {
        modeBtn.setText(vsBot ? "ضد روبوت" : "لاعبان");
    }

    private void startNewRound() {
        for (int i = 0; i < 9; i++) {
            grid[i] = "";
            if (boxes[i] != null) {
                boxes[i].setText("");
                boxes[i].setTextColor(Color.WHITE);
            }
        }
        over = false;
        turn = "X";
        updateInfo(vsBot ? "دورك (X)" : "الدور: X");
    }

    private void onBoxClick(int idx) {
        if (over || idx < 0 || idx >= 9 || !"".equals(grid[idx])) {
            return;
        }

        if (vsBot) {
            if (!"X".equals(turn)) return;
            putSymbol(idx, "X");
            if (!over && "O".equals(turn)) {
                int botMove = pickBotMove();
                if (botMove != -1) {
                    putSymbol(botMove, "O");
                }
            }
        } else {
            putSymbol(idx, turn);
        }
    }

    private void putSymbol(int idx, String sym) {
        grid[idx] = sym;
        boxes[idx].setText(sym);
        boxes[idx].setTextColor("X".equals(sym) ? Color.RED : Color.CYAN);

        String winner = checkWinner();
        if (!"".equals(winner)) {
            over = true;
            if ("X".equals(winner)) scoreX++;
            else scoreO++;
            updateInfo(vsBot
                    ? ("X".equals(winner) ? "فزت أنت (X)!" : "فاز الروبوت (O)!")
                    : ("الفائز: " + winner));
            return;
        }

        if (isBoardFull()) {
            over = true;
            updateInfo("تعادل!");
            return;
        }

        turn = "X".equals(sym) ? "O" : "X";
        updateInfo(vsBot
                ? ("X".equals(turn) ? "دورك (X)" : "دور الروبوت (O)")
                : ("الدور: " + turn));
    }

    private int pickBotMove() {
        for (int i = 0; i < 9; i++) {
            if ("".equals(grid[i])) {
                grid[i] = "O";
                boolean win = "O".equals(getWinner());
                grid[i] = "";
                if (win) return i;
            }
        }

        for (int i = 0; i < 9; i++) {
            if ("".equals(grid[i])) {
                grid[i] = "X";
                boolean danger = "X".equals(getWinner());
                grid[i] = "";
                if (danger) return i;
            }
        }

        if ("".equals(grid[4])) return 4;

        int[] emptyList = new int[9];
        int count = 0;
        for (int i = 0; i < 9; i++) {
            if ("".equals(grid[i])) {
                emptyList[count++] = i;
            }
        }
        if (count == 0) return -1;
        return emptyList[random.nextInt(count)];
    }

    private String getWinner() {
        return checkWinner();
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
            if (!"".equals(grid[a]) && grid[a].equals(grid[b]) && grid[a].equals(grid[c])) {
                return grid[a];
            }
        }
        return "";
    }

    private boolean isBoardFull() {
        for (int i = 0; i < 9; i++) {
            if ("".equals(grid[i])) return false;
        }
        return true;
    }

    private void updateInfo(String status) {
        if (statusText != null) {
            statusText.setText(status);
        }
        if (scoreText != null) {
            scoreText.setText("X: " + scoreX + "  |  O: " + scoreO);
        }
    }
}

package com.minhaj.app;

import android.app.Activity;
import android.content.pm.ActivityInfo;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

public class MainActivity extends Activity {

    private static final int BG_DARK = 0xFF090D16;
    private static final int SURFACE = 0xFF111827;
    private static final int TABLE_GREEN = 0xFF0B2920;
    private static final int TABLE_BORDER = 0xFF1F5C4A;
    private static final int ACCENT_BLUE = 0xFF2563EB;
    private static final int ACCENT_GREEN = 0xFF16A34A;
    private static final int ACCENT_AMBER = 0xFFD97706;
    private static final int ACCENT_PURPLE = 0xFF7C3AED;
    private static final int ACCENT_RED = 0xFFDC2626;
    private static final int TEXT_MAIN = 0xFFF8FAFC;
    private static final int TEXT_MUTED = 0xFF94A3B8;

    // مسارات اللعب: 0 = غرب/يسار، 1 = شرق/يمين، 2 = شمال، 3 = جنوب
    private static final int DIR_WEST = 0;
    private static final int DIR_EAST = 1;
    private static final int DIR_NORTH = 2;
    private static final int DIR_SOUTH = 3;

    private static class Tile {
        final int a;
        final int b;

        Tile(int a, int b) {
            this.a = a;
            this.b = b;
        }

        boolean isDouble() {
            return a == b;
        }

        int pips() {
            return a + b;
        }

        boolean matches(int val) {
            return a == val || b == val;
        }
    }

    private static class PlacedTile {
        final int left;
        final int right;
        final int dir;

        PlacedTile(int left, int right, int dir) {
            this.left = left;
            this.right = right;
            this.dir = dir;
        }

        boolean isDouble() {
            return left == right;
        }
    }

    private final List<Tile> boneyard = new ArrayList<Tile>();
    private final List<Tile> playerHand = new ArrayList<Tile>();
    private final List<Tile> botHand = new ArrayList<Tile>();

    private final List<PlayedTile> westChain = new ArrayList<PlayedTile>();
    private final List<PlayedTile> eastChain = new ArrayList<PlayedTile>();
    private final List<PlayedTile> northChain = new ArrayList<PlayedTile>();
    private final List<PlayedTile> southChain = new ArrayList<PlayedTile>();

    private final Handler handler = new Handler();
    private final Random random = new Random();

    private int westEnd = -1;
    private int eastEnd = -1;
    private int northEnd = -1;
    private int southEnd = -1;

    private boolean playerTurn = true;
    private boolean roundOver = false;
    private int selectedIndex = -1;
    private boolean landscapeMode = true;

    private int playerScore = 0;
    private int botScore = 0;

    private TextView tvScores;
    private TextView tvStatus;
    private TextView tvCounts;
    private LinearLayout handContainer;
    private LinearLayout dirChoiceBar;
    private Button btnDrawOrPass;
    private Button btnRotate;
    private BoardCanvas boardCanvas;

    private int dp(int val) {
        return Math.round(val * getResources().getDisplayMetrics().density);
    }

    private float dpFloat(float val) {
        return val * getResources().getDisplayMetrics().density;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        try {
            getWindow().setStatusBarColor(BG_DARK);
            getWindow().setNavigationBarColor(BG_DARK);
        } catch (Exception ignored) {
        }

        // البدء بوضع العرض تلقائياً وتوفير زر تبديل فوري
        applyOrientation(landscapeMode);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG_DARK);
        root.setPadding(dp(8), dp(6), dp(8), dp(6));
        setContentView(root);

        // الشريط العلوي: النقاط، الحالة، وزر العرض
        LinearLayout topCard = new LinearLayout(this);
        topCard.setOrientation(LinearLayout.HORIZONTAL);
        topCard.setGravity(Gravity.CENTER_VERTICAL);
        topCard.setPadding(dp(8), dp(5), dp(8), dp(5));
        topCard.setBackground(makeRounded(SURFACE, 0xFF334155, 12, 1));

        LinearLayout infoCol = new LinearLayout(this);
        infoCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams infoLp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        infoLp.rightMargin = dp(6);

        tvScores = new TextView(this);
        tvScores.setTextColor(TEXT_MAIN);
        tvScores.setTextSize(13);
        tvScores.setTypeface(Typeface.DEFAULT_BOLD);
        tvScores.setTextDirection(View.TEXT_DIRECTION_RTL);
        infoCol.addView(tvScores);

        tvStatus = new TextView(this);
        tvStatus.setTextColor(0xFFFACC15);
        tvStatus.setTextSize(12);
        tvStatus.setTypeface(Typeface.DEFAULT_BOLD);
        tvStatus.setTextDirection(View.TEXT_DIRECTION_RTL);
        infoCol.addView(tvStatus);

        tvCounts = new TextView(this);
        tvCounts.setTextColor(TEXT_MUTED);
        tvCounts.setTextSize(11);
        tvCounts.setTextDirection(View.TEXT_DIRECTION_RTL);
        infoCol.addView(tvCounts);

        topCard.addView(infoCol, infoLp);

        btnRotate = makeActionButton(landscapeMode ? "وضع طولي" : "بالعرض", ACCENT_PURPLE);
        btnRotate.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                landscapeMode = !landscapeMode;
                applyOrientation(landscapeMode);
                btnRotate.setText(landscapeMode ? "وضع طولي" : "بالعرض");
            }
        });
        topCard.addView(btnRotate, new LinearLayout.LayoutParams(dp(92), dp(38)));

        root.addView(topCard, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        // طاولة اللعب (تدعم العرض الأفقي والشمال والجنوب والسحب)
        boardCanvas = new BoardCanvas(this);
        LinearLayout.LayoutParams boardLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1.55f);
        boardLp.topMargin = dp(5);
        boardLp.bottomMargin = dp(5);
        root.addView(boardCanvas, boardLp);

        // شريط اختيار الاتجاه: شمال / جنوب / غرب / شرق
        dirChoiceBar = new LinearLayout(this);
        dirChoiceBar.setOrientation(LinearLayout.HORIZONTAL);
        dirChoiceBar.setVisibility(View.GONE);
        dirChoiceBar.setPadding(0, 0, 0, dp(4));

        Button btnNorth = makeSmallDirButton("شمال ⬆", ACCENT_PURPLE);
        btnNorth.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                playSelectedToDirection(DIR_NORTH);
            }
        });

        Button btnSouth = makeSmallDirButton("جنوب ⬇", ACCENT_AMBER);
        btnSouth.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                playSelectedToDirection(DIR_SOUTH);
            }
        });

        Button btnWest = makeSmallDirButton("غرب ⬅", ACCENT_BLUE);
        btnWest.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                playSelectedToDirection(DIR_WEST);
            }
        });

        Button btnEast = makeSmallDirButton("شرق ➡", ACCENT_GREEN);
        btnEast.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                playSelectedToDirection(DIR_EAST);
            }
        });

        dirChoiceBar.addView(btnNorth, dirLp(true));
        dirChoiceBar.addView(btnSouth, dirLp(true));
        dirChoiceBar.addView(btnWest, dirLp(true));
        dirChoiceBar.addView(btnEast, dirLp(false));
        root.addView(dirChoiceBar);

        // منطقة الكروت السفلية
        LinearLayout handBox = new LinearLayout(this);
        handBox.setOrientation(LinearLayout.VERTICAL);
        handBox.setPadding(dp(8), dp(5), dp(8), dp(5));
        handBox.setBackground(makeRounded(SURFACE, 0xFF334155, 12, 1));

        TextView handTitle = new TextView(this);
        handTitle.setText("كروتك (اضغط على الكرت للعب • الدبل يفتح شمال/جنوب):");
        handTitle.setTextColor(TEXT_MUTED);
        handTitle.setTextSize(11);
        handTitle.setTextDirection(View.TEXT_DIRECTION_RTL);
        handBox.addView(handTitle);

        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        LinearLayout.LayoutParams scLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(82));
        scLp.topMargin = dp(3);

        handContainer = new LinearLayout(this);
        handContainer.setOrientation(LinearLayout.HORIZONTAL);
        handContainer.setGravity(Gravity.CENTER_VERTICAL);
        scroll.addView(handContainer);
        handBox.addView(scroll, scLp);

        root.addView(handBox, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        // أزرار السحب والجولة الجديدة
        LinearLayout bottomControls = new LinearLayout(this);
        bottomControls.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams botCtrlLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        botCtrlLp.topMargin = dp(5);

        btnDrawOrPass = makeActionButton("اسحب كرت", ACCENT_AMBER);
        btnDrawOrPass.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onDrawOrPassClicked();
            }
        });
        LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(0, dp(38), 1.25f);
        dLp.rightMargin = dp(6);
        bottomControls.addView(btnDrawOrPass, dLp);

        Button btnNewRound = makeActionButton("جولة جديدة", ACCENT_RED);
        btnNewRound.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startNewRound();
            }
        });
        bottomControls.addView(btnNewRound, new LinearLayout.LayoutParams(0, dp(38), 1f));

        root.addView(bottomControls, botCtrlLp);

        startNewRound();
    }

    private void applyOrientation(boolean landscape) {
        try {
            setRequestedOrientation(landscape
                    ? ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    : ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT);
        } catch (Exception ignored) {
        }
    }

    private LinearLayout.LayoutParams dirLp(boolean marginRight) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(34), 1f);
        if (marginRight) lp.rightMargin = dp(4);
        return lp;
    }

    private Button makeSmallDirButton(String label, int color) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextColor(Color.WHITE);
        b.setTextSize(11);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setPadding(dp(2), 0, dp(2), 0);
        b.setAllCaps(false);
        b.setBackground(makeRounded(color, 0xFFCBD5E1, 10, 1));
        return b;
    }

    private void startNewRound() {
        handler.removeCallbacksAndMessages(null);
        boneyard.clear();
        playerHand.clear();
        botHand.clear();
        westChain.clear();
        eastChain.clear();
        northChain.clear();
        southChain.clear();

        westEnd = -1;
        eastEnd = -1;
        northEnd = -1;
        southEnd = -1;

        roundOver = false;
        selectedIndex = -1;
        dirChoiceBar.setVisibility(View.GONE);

        for (int i = 0; i <= 6; i++) {
            for (int j = i; j <= 6; j++) {
                boneyard.add(new Tile(i, j));
            }
        }
        Collections.shuffle(boneyard, random);

        for (int i = 0; i < 7; i++) {
            playerHand.add(boneyard.remove(0));
            botHand.add(boneyard.remove(0));
        }

        int bestPlayerDouble = highestDouble(playerHand);
        int bestBotDouble = highestDouble(botHand);

        if (bestPlayerDouble > bestBotDouble) {
            playerTurn = true;
            setStatus("دورك للبداية (معك دبل [" + bestPlayerDouble + "|" + bestPlayerDouble + "])");
        } else if (bestBotDouble > bestPlayerDouble) {
            playerTurn = false;
            setStatus("الروبوت يبدأ (معه دبل [" + bestBotDouble + "|" + bestBotDouble + "])");
        } else {
            playerTurn = highestTileSum(playerHand) >= highestTileSum(botHand);
            setStatus(playerTurn ? "دورك للبداية" : "الروبوت يبدأ الجولة");
        }

        refreshUI();

        if (!playerTurn) {
            scheduleBotMove();
        }
    }

    private int highestDouble(List<Tile> hand) {
        int best = -1;
        for (Tile t : hand) {
            if (t.isDouble() && t.a > best) best = t.a;
        }
        return best;
    }

    private int highestTileSum(List<Tile> hand) {
        int best = -1;
        for (Tile t : hand) {
            if (t.pips() > best) best = t.pips();
        }
        return best;
    }

    private List<Integer> getPlayableDirections(Tile t) {
        List<Integer> dirs = new ArrayList<Integer>();
        if (westChain.isEmpty() && eastChain.isEmpty() && northChain.isEmpty() && southChain.isEmpty()) {
            dirs.add(DIR_EAST);
            return dirs;
        }
        if (westEnd != -1 && t.matches(westEnd)) dirs.add(DIR_WEST);
        if (eastEnd != -1 && t.matches(eastEnd)) dirs.add(DIR_EAST);
        if (northEnd != -1 && t.matches(northEnd)) dirs.add(DIR_NORTH);
        if (southEnd != -1 && t.matches(southEnd)) dirs.add(DIR_SOUTH);
        return dirs;
    }

    private void onTileClicked(int index) {
        if (roundOver || !playerTurn || index < 0 || index >= playerHand.size()) return;

        Tile t = playerHand.get(index);
        List<Integer> dirs = getPlayableDirections(t);

        if (dirs.isEmpty()) {
            Toast.makeText(this, "هذا الكرت لا يطابق أي طرف متاح على الطاولة", Toast.LENGTH_SHORT).show();
            return;
        }

        if (dirs.size() == 1) {
            playPlayerTile(index, dirs.get(0));
        } else {
            selectedIndex = index;
            dirChoiceBar.setVisibility(View.VISIBLE);
            setStatus("اختر اتجاه اللعب (شمال / جنوب / غرب / شرق)");
            refreshHandViews();
        }
    }

    private void playSelectedToDirection(int dir) {
        if (selectedIndex < 0 || selectedIndex >= playerHand.size()) return;
        Tile t = playerHand.get(selectedIndex);
        if (!getPlayableDirections(t).contains(dir)) {
            Toast.makeText(this, "هذا الاتجاه غير متاح لهذا الكرت", Toast.LENGTH_SHORT).show();
            return;
        }
        playPlayerTile(selectedIndex, dir);
    }

    private void playPlayerTile(int index, int dir) {
        if (roundOver || !playerTurn || index < 0 || index >= playerHand.size()) return;
        Tile t = playerHand.get(index);
        if (!placeTileInDirection(t, dir)) return;

        playerHand.remove(index);
        selectedIndex = -1;
        dirChoiceBar.setVisibility(View.GONE);

        if (checkRoundEnd()) return;

        playerTurn = false;
        setStatus("دور الروبوت يخطط...");
        refreshUI();
        scheduleBotMove();
    }

    private boolean placeTileInDirection(Tile t, int dir) {
        if (westChain.isEmpty() && eastChain.isEmpty() && northChain.isEmpty() && southChain.isEmpty()) {
            eastChain.add(new PlayedTile(t.a, t.b, DIR_EAST));
            westEnd = t.a;
            eastEnd = t.b;
            if (t.isDouble()) {
                northEnd = t.a;
                southEnd = t.a;
            }
            return true;
        }

        if (dir == DIR_WEST && westEnd != -1 && t.matches(westEnd)) {
            int other = (t.a == westEnd) ? t.b : t.a;
            westChain.add(new PlayedTile(other, westEnd, DIR_WEST));
            westEnd = other;
            if (t.isDouble() && northEnd == -1) {
                northEnd = t.a;
                southEnd = t.a;
            }
            return true;
        }

        if (dir == DIR_EAST && eastEnd != -1 && t.matches(eastEnd)) {
            int other = (t.a == eastEnd) ? t.b : t.a;
            eastChain.add(new PlayedTile(eastEnd, other, DIR_EAST));
            eastEnd = other;
            if (t.isDouble() && northEnd == -1) {
                northEnd = t.a;
                southEnd = t.a;
            }
            return true;
        }

        if (dir == DIR_NORTH && northEnd != -1 && t.matches(northEnd)) {
            int other = (t.a == northEnd) ? t.b : t.a;
            northChain.add(new PlayedTile(northEnd, other, DIR_NORTH));
            northEnd = other;
            return true;
        }

        if (dir == DIR_SOUTH && southEnd != -1 && t.matches(southEnd)) {
            int other = (t.a == southEnd) ? t.b : t.a;
            southChain.add(new PlayedTile(southEnd, other, DIR_SOUTH));
            southEnd = other;
            return true;
        }

        return false;
    }

    private void onDrawOrPassClicked() {
        if (roundOver || !playerTurn) return;

        if (hasAnyValidMove(playerHand)) {
            Toast.makeText(this, "لديك كرت صالح للعب! اضغط عليه", Toast.LENGTH_SHORT).show();
            return;
        }

        if (!boneyard.isEmpty()) {
            Tile drawn = boneyard.remove(0);
            playerHand.add(drawn);
            setStatus("سحبت كرت [" + drawn.a + "|" + drawn.b + "]");
            refreshUI();
            if (checkBlockedGame()) return;
        } else {
            setStatus("لا يوجد كروت للسحب — تمرير الدور للروبوت");
            playerTurn = false;
            selectedIndex = -1;
            dirChoiceBar.setVisibility(View.GONE);
            refreshUI();
            if (checkBlockedGame()) return;
            scheduleBotMove();
        }
    }

    private void scheduleBotMove() {
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                executeBotTurn();
            }
        }, 650);
    }

    private void executeBotTurn() {
        if (roundOver || playerTurn) return;

        while (!hasAnyValidMove(botHand) && !boneyard.isEmpty()) {
            botHand.add(boneyard.remove(0));
            refreshUI();
        }

        int bestIdx = -1;
        int bestDir = DIR_EAST;
        int bestScore = Integer.MIN_VALUE;

        for (int i = 0; i < botHand.size(); i++) {
            Tile t = botHand.get(i);
            List<Integer> dirs = getPlayableDirections(t);
            for (int d : dirs) {
                int sc = scoreBotMove(botHand, i, t, d);
                if (sc > bestScore) {
                    bestScore = sc;
                    bestIdx = i;
                    bestDir = d;
                }
            }
        }

        if (bestIdx != -1) {
            Tile chosen = botHand.remove(bestIdx);
            placeTileInDirection(chosen, bestDir);
            if (checkRoundEnd()) return;

            playerTurn = true;
            setStatus("دورك الآن • " + describeOpenEnds());
            refreshUI();
            checkBlockedGame();
        } else {
            if (checkBlockedGame()) return;
            playerTurn = true;
            setStatus("الروبوت مرّر الدور — دورك الآن");
            refreshUI();
        }
    }

    // ذكاء روبوت محسّن: يوازن بين التخلص من النقاط الكبيرة، فتح/إغلاق الأطراف، وحماية نفسه من الحبس
    private int scoreBotMove(List<Tile> hand, int skipIdx, Tile t, int dir) {
        int score = t.pips() * 3 + (t.isDouble() ? 12 : 0);

        // إنهاء اليد أو الاقتراب من النهاية
        if (hand.size() - 1 == 0) score += 120;
        else if (hand.size() - 1 == 1) score += 25;

        int nextEnd = (westChain.isEmpty() && eastChain.isEmpty())
                ? t.b
                : currentEndForDir(dir);
        int newExposedVal = (nextEnd != -1 && t.a == nextEnd) ? t.b : t.a;
        if (t.isDouble()) newExposedVal = t.a;

        // كم كرت متبقٍ في يد الروبوت يطابق القيمة الجديدة؟
        int support = countMatchingInHand(hand, skipIdx, newExposedVal);
        score += support * 8;

        // تقليل المخاطرة إذا ترك قيمة عالية لا يملك دعماً لها
        if (support == 0 && newExposedVal >= 5) {
            score -= 10;
        }

        // تشجيع فتح مسار شمال/جنوب عندما يملك الروبوت دبلات أو دعماً لأرقام إضافية
        if (t.isDouble() && countDoublesInHand(hand, skipIdx) > 0) {
            score += 9;
        }

        return score;
    }

    private int currentEndForDir(int dir) {
        if (dir == DIR_WEST) return westEnd;
        if (dir == DIR_EAST) return eastEnd;
        if (dir == DIR_NORTH) return northEnd;
        if (dir == DIR_SOUTH) return southEnd;
        return -1;
    }

    private int countMatchingInHand(List<Tile> hand, int skipIdx, int val) {
        int c = 0;
        for (int i = 0; i < hand.size(); i++) {
            if (i == skipIdx) continue;
            if (hand.get(i).matches(val)) c++;
        }
        return c;
    }

    private int countDoublesInHand(List<Tile> hand, int skipIdx) {
        int c = 0;
        for (int i = 0; i < hand.size(); i++) {
            if (i == skipIdx) continue;
            if (hand.get(i).isDouble()) c++;
        }
        return c;
    }

    private boolean hasAnyValidMove(List<Tile> hand) {
        if (hand.isEmpty()) return false;
        for (Tile t : hand) {
            if (!getPlayableDirections(t).isEmpty()) return true;
        }
        return false;
    }

    private boolean checkRoundEnd() {
        if (playerHand.isEmpty()) {
            roundOver = true;
            int gained = totalPips(botHand);
            playerScore += gained;
            setStatus("ضومنة! فزت بالجولة (+" + gained + " نقطة)");
            refreshUI();
            return true;
        }
        if (botHand.isEmpty()) {
            roundOver = true;
            int gained = totalPips(playerHand);
            botScore += gained;
            setStatus("فاز الروبوت بالجولة (+" + gained + " نقطة)");
            refreshUI();
            return true;
        }
        return checkBlockedGame();
    }

    private boolean checkBlockedGame() {
        if (!boneyard.isEmpty()) return false;
        if (hasAnyValidMove(playerHand) || hasAnyValidMove(botHand)) return false;

        roundOver = true;
        int pPips = totalPips(playerHand);
        int bPips = totalPips(botHand);

        if (pPips < bPips) {
            int diff = bPips - pPips;
            playerScore += diff;
            setStatus("قفلت اللعبة! فزت بأقل نقاط (" + pPips + " مقابل " + bPips + ")");
        } else if (bPips < pPips) {
            int diff = pPips - bPips;
            botScore += diff;
            setStatus("قفلت اللعبة! فاز الروبوت بأقل نقاط (" + bPips + " مقابل " + pPips + ")");
        } else {
            setStatus("قفلت اللعبة بتعادل في النقاط (" + pPips + ")");
        }
        refreshUI();
        return true;
    }

    private int totalPips(List<Tile> hand) {
        int sum = 0;
        for (Tile t : hand) sum += t.pips();
        return sum;
    }

    private String describeOpenEnds() {
        StringBuilder sb = new StringBuilder("الأطراف: ");
        if (westEnd != -1) sb.append("غرب[").append(westEnd).append("] ");
        if (eastEnd != -1) sb.append("شرق[").append(eastEnd).append("] ");
        if (northEnd != -1) sb.append("شمال[").append(northEnd).append("] ");
        if (southEnd != -1) sb.append("جنوب[").append(southEnd).append("]");
        return sb.toString().trim();
    }

    private void refreshUI() {
        tvScores.setText("أنت: " + playerScore + "  |  الروبوت: " + botScore);
        tvCounts.setText("كروتك: " + playerHand.size()
                + " • الروبوت: " + botHand.size()
                + " • السحب: " + boneyard.size());

        if (roundOver) {
            btnDrawOrPass.setText("انتهت الجولة");
            btnDrawOrPass.setEnabled(false);
        } else if (!playerTurn) {
            btnDrawOrPass.setText("دور الروبوت...");
            btnDrawOrPass.setEnabled(false);
        } else if (hasAnyValidMove(playerHand)) {
            btnDrawOrPass.setText("لديك كرت صالح");
            btnDrawOrPass.setEnabled(false);
        } else if (!boneyard.isEmpty()) {
            btnDrawOrPass.setText("اسحب كرت (" + boneyard.size() + ")");
            btnDrawOrPass.setEnabled(true);
        } else {
            btnDrawOrPass.setText("تمرير الدور");
            btnDrawOrPass.setEnabled(true);
        }

        refreshHandViews();
        boardCanvas.invalidate();
    }

    private void refreshHandViews() {
        handContainer.removeAllViews();
        for (int i = 0; i < playerHand.size(); i++) {
            final int idx = i;
            Tile t = playerHand.get(i);
            boolean playable = playerTurn && !roundOver && !getPlayableDirections(t).isEmpty();
            boolean isSelected = (idx == selectedIndex);

            DominoTileView tileView = new DominoTileView(this, t.a, t.b, playable, isSelected);
            tileView.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    onTileClicked(idx);
                }
            });

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(48), dp(76));
            if (i > 0) lp.leftMargin = dp(6);
            handContainer.addView(tileView, lp);
        }
    }

    private void setStatus(String text) {
        if (tvStatus != null) tvStatus.setText(text);
    }

    private Button makeActionButton(String label, int color) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextColor(Color.WHITE);
        b.setTextSize(12);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setPadding(dp(6), 0, dp(6), 0);
        b.setAllCaps(false);
        b.setTextDirection(View.TEXT_DIRECTION_RTL);
        b.setBackground(makeRounded(color, 0xFF94A3B8, 10, 1));
        return b;
    }

    private GradientDrawable makeRounded(int fill, int stroke, int radiusDp, int strokeDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(fill);
        gd.setCornerRadius(dp(radiusDp));
        gd.setStroke(dp(strokeDp), stroke);
        return gd;
    }

    private class DominoTileView extends View {
        private final int topVal;
        private final int bottomVal;
        private final boolean playable;
        private final boolean selected;
        private final Paint cardPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint pipPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        DominoTileView(Activity ctx, int topVal, int bottomVal, boolean playable, boolean selected) {
            super(ctx);
            this.topVal = topVal;
            this.bottomVal = bottomVal;
            this.playable = playable;
            this.selected = selected;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth();
            float h = getHeight();
            RectF rect = new RectF(2, 2, w - 2, h - 2);

            cardPaint.setColor(playable ? 0xFFF8FAFC : 0xFF94A3B8);
            canvas.drawRoundRect(rect, dpFloat(7f), dpFloat(7f), cardPaint);

            borderPaint.setStyle(Paint.Style.STROKE);
            if (selected) {
                borderPaint.setColor(0xFF2563EB);
                borderPaint.setStrokeWidth(dpFloat(3f));
            } else if (playable) {
                borderPaint.setColor(0xFF16A34A);
                borderPaint.setStrokeWidth(dpFloat(2f));
            } else {
                borderPaint.setColor(0xFF475569);
                borderPaint.setStrokeWidth(dpFloat(1f));
            }
            canvas.drawRoundRect(rect, dpFloat(7f), dpFloat(7f), borderPaint);

            pipPaint.setColor(0xFF1E293B);
            pipPaint.setStrokeWidth(dpFloat(1.8f));
            canvas.drawLine(dpFloat(6f), h / 2f, w - dpFloat(6f), h / 2f, pipPaint);

            drawPips(canvas, topVal, 0, 0, w, h / 2f);
            drawPips(canvas, bottomVal, 0, h / 2f, w, h / 2f);
        }

        private void drawPips(Canvas c, int val, float x, float y, float w, float h) {
            pipPaint.setStyle(Paint.Style.FILL);
            pipPaint.setColor(pipColor(val));
            float r = Math.min(w, h) * 0.095f;
            float cx = x + w / 2f;
            float cy = y + h / 2f;
            float dx = w * 0.26f;
            float dy = h * 0.26f;

            if (val == 1 || val == 3 || val == 5) c.drawCircle(cx, cy, r, pipPaint);
            if (val >= 2) {
                c.drawCircle(cx - dx, cy - dy, r, pipPaint);
                c.drawCircle(cx + dx, cy + dy, r, pipPaint);
            }
            if (val >= 4) {
                c.drawCircle(cx + dx, cy - dy, r, pipPaint);
                c.drawCircle(cx - dx, cy + dy, r, pipPaint);
            }
            if (val == 6) {
                c.drawCircle(cx - dx, cy, r, pipPaint);
                c.drawCircle(cx + dx, cy, r, pipPaint);
            }
        }
    }

    private class BoardCanvas extends View {
        private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint tilePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint tileStroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint pipPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        private float panX = 0f;
        private float panY = 0f;
        private float lastX = 0f;
        private float lastY = 0f;

        BoardCanvas(Activity ctx) {
            super(ctx);
            bgPaint.setColor(TABLE_GREEN);
            borderPaint.setColor(TABLE_BORDER);
            borderPaint.setStyle(Paint.Style.STROKE);
            borderPaint.setStrokeWidth(dpFloat(2f));

            tilePaint.setColor(0xFFF8FAFC);
            tileStroke.setColor(0xFF0F172A);
            tileStroke.setStyle(Paint.Style.STROKE);
            tileStroke.setStrokeWidth(dpFloat(1.8f));

            textPaint.setColor(0xFFE2E8F0);
            textPaint.setTextSize(dpFloat(12f));
            textPaint.setTextAlign(Paint.Align.CENTER);
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            if (event.getAction() == MotionEvent.ACTION_DOWN) {
                lastX = event.getX();
                lastY = event.getY();
                return true;
            } else if (event.getAction() == MotionEvent.ACTION_MOVE) {
                panX += (event.getX() - lastX);
                panY += (event.getY() - lastY);
                lastX = event.getX();
                lastY = event.getY();
                invalidate();
                return true;
            }
            return super.onTouchEvent(event);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth();
            float h = getHeight();
            RectF tableRect = new RectF(2, 2, w - 2, h - 2);
            canvas.drawRoundRect(tableRect, dpFloat(14f), dpFloat(14f), bgPaint);
            canvas.drawRoundRect(tableRect, dpFloat(14f), dpFloat(14f), borderPaint);

            boolean empty = westChain.isEmpty() && eastChain.isEmpty() && northChain.isEmpty() && southChain.isEmpty();
            if (empty) {
                canvas.drawText("الطاولة جاهزة — العب أول كرت (اسحب الطاولة بأي اتجاه)", w / 2f, h / 2f, textPaint);
                return;
            }

            float cx = w / 2f + panX;
            float cy = h / 2f + dpFloat(8f) + panY;

            float stepH = dpFloat(56f);
            float stepV = dpFloat(48f);

            // الكروت الشرقية (يمين المركز)
            float curX = cx;
            for (PlayedTile pt : eastChain) {
                drawHorizontalTile(canvas, pt, curX, cy);
                curX += stepH;
            }

            // الكروت الغربية (يسار المركز)
            curX = cx - stepH;
            for (PlayedTile pt : westChain) {
                drawHorizontalTile(canvas, pt, curX, cy);
                curX -= stepH;
            }

            // الكروت الشمالية (أعلى المركز)
            float curY = cy - stepV;
            for (PlayedTile pt : northChain) {
                drawVerticalTile(canvas, pt, cx, curY);
                curY -= stepV;
            }

            // الكروت الجنوبية (أسفل المركز)
            curY = cy + stepV;
            for (PlayedTile pt : southChain) {
                drawVerticalTile(canvas, pt, cx, curY);
                curY += stepV;
            }

            canvas.drawText(describeOpenEnds() + "  (اسحب الطاولة)", w / 2f, dpFloat(16f), textPaint);
        }

        private void drawHorizontalTile(Canvas c, PlayedTile pt, float leftX, float centerY) {
            float tw = dpFloat(52f);
            float th = dpFloat(28f);
            float top = centerY - th / 2f;
            RectF r = new RectF(leftX, top, leftX + tw, top + th);
            c.drawRoundRect(r, dpFloat(5f), dpFloat(5f), tilePaint);
            c.drawRoundRect(r, dpFloat(5f), dpFloat(5f), tileStroke);

            pipPaint.setColor(0xFF1E293B);
            pipPaint.setStrokeWidth(dpFloat(1.5f));
            float midX = leftX + tw / 2f;
            c.drawLine(midX, top + dpFloat(3f), midX, top + th - dpFloat(3f), pipPaint);

            drawBoardPips(c, pt.left, leftX, top, tw / 2f, th);
            drawBoardPips(c, pt.right, midX, top, tw / 2f, th);
        }

        private void drawVerticalTile(Canvas c, PlayedTile pt, float centerX, float topY) {
            float tw = dpFloat(30f);
            float th = dpFloat(44f);
            float left = centerX - tw / 2f;
            RectF r = new RectF(left, topY, left + tw, topY + th);
            c.drawRoundRect(r, dpFloat(5f), dpFloat(5f), tilePaint);
            c.drawRoundRect(r, dpFloat(5f), dpFloat(5f), tileStroke);

            pipPaint.setColor(0xFF1E293B);
            pipPaint.setStrokeWidth(dpFloat(1.5f));
            float midY = topY + th / 2f;
            c.drawLine(left + dpFloat(3f), midY, left + tw - dpFloat(3f), midY, pipPaint);

            drawBoardPips(c, pt.left, left, topY, tw, th / 2f);
            drawBoardPips(c, pt.right, left, midY, tw, th / 2f);
        }

        private void drawBoardPips(Canvas c, int val, float x, float y, float w, float h) {
            pipPaint.setStyle(Paint.Style.FILL);
            pipPaint.setColor(pipColor(val));
            float r = Math.min(w, h) * 0.11f;
            float cx = x + w / 2f;
            float cy = y + h / 2f;
            float dx = w * 0.25f;
            float dy = h * 0.25f;

            if (val == 1 || val == 3 || val == 5) c.drawCircle(cx, cy, r, pipPaint);
            if (val >= 2) {
                c.drawCircle(cx - dx, cy - dy, r, pipPaint);
                c.drawCircle(cx + dx, cy + dy, r, pipPaint);
            }
            if (val >= 4) {
                c.drawCircle(cx + dx, cy - dy, r, pipPaint);
                c.drawCircle(cx - dx, cy + dy, r, pipPaint);
            }
            if (val == 6) {
                c.drawCircle(cx - dx, cy, r, pipPaint);
                c.drawCircle(cx + dx, cy, r, pipPaint);
            }
        }
    }

    private int pipColor(int val) {
        switch (val) {
            case 1: return 0xFFDC2626;
            case 2: return 0xFF2563EB;
            case 3: return 0xFF16A34A;
            case 4: return 0xFFD97706;
            case 5: return 0xFF7C3AED;
            case 6: return 0xFF0F172A;
            default: return 0xFF0F172A;
        }
    }
}

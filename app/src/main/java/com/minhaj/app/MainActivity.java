package com.minhaj.app;

import android.app.Activity;
import android.content.pm.ActivityInfo;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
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

    private static final int GOAL_SCORE = 200;

    private static final int ROYAL_DARK = 0xFF030B1C;
    private static final int ROYAL_MID = 0xFF092254;
    private static final int ROYAL_LIGHT = 0xFF154399;
    private static final int GLASS_BG = 0xFF071533;
    private static final int GLASS_BORDER = 0xFF254E9E;
    private static final int GOLD_ACTIVE = 0xFFFBBF24;

    private static final int BTN_BLUE = 0xFF1D4ED8;
    private static final int BTN_GREEN = 0xFF15803D;
    private static final int BTN_AMBER = 0xFFD97706;
    private static final int BTN_RED = 0xFFDC2626;

    private static final int TEXT_BRIGHT = 0xFFF8FAFC;
    private static final int TEXT_SOFT = 0xFF93C5FD;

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

    private static class PlayedTile {
        final int left;
        final int right;

        PlayedTile(int left, int right) {
            this.left = left;
            this.right = right;
        }

        boolean isDouble() {
            return left == right;
        }
    }

    private final List<Tile> boneyard = new ArrayList<Tile>();
    private final List<Tile> playerHand = new ArrayList<Tile>();
    private final List<Tile> botHand = new ArrayList<Tile>();
    private final List<PlayedTile> chain = new ArrayList<PlayedTile>();

    private final Handler handler = new Handler();
    private final Random random = new Random();

    private int leftEnd = -1;
    private int rightEnd = -1;
    private boolean playerTurn = true;
    private boolean roundOver = false;
    private int pendingTileIndex = -1;

    private int playerScore = 0;
    private int botScore = 0;

    private TextView tvScores;
    private TextView tvStatus;
    private TextView tvGoal;
    private LinearLayout handContainer;
    private LinearLayout sideChoiceBar;
    private Button btnDrawOrPass;
    private LuxuryTableView tableView;

    private int dp(int val) {
        return Math.round(val * getResources().getDisplayMetrics().density);
    }

    private float dpFloat(float val) {
        return val * getResources().getDisplayMetrics().density;
    }

    private int colorForPip(int val) {
        switch (val) {
            case 1:
                return 0xFFDC2626;
            case 2:
                return 0xFF1D4ED8;
            case 3:
                return 0xFF15803D;
            case 4:
                return 0xFFB45309;
            case 5:
                return 0xFF6D28D9;
            case 6:
                return 0xFF0F172A;
            default:
                return 0xFF0F172A;
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        try {
            requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
            getWindow().setFlags(
                    WindowManager.LayoutParams.FLAG_FULLSCREEN,
                    WindowManager.LayoutParams.FLAG_FULLSCREEN);
            getWindow().setStatusBarColor(ROYAL_DARK);
            getWindow().setNavigationBarColor(ROYAL_DARK);
        } catch (Exception ignored) {
        }

        try {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
        } catch (Exception ignored) {
        }

        buildLuxuryUi();
        startNewRound();
    }

    private void buildLuxuryUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(ROYAL_DARK);
        root.setPadding(dp(6), dp(4), dp(6), dp(4));
        setContentView(root);

        // الشريط العلوي الفخم: النتائج + الحالة + الهدف
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(dp(10), dp(4), dp(10), dp(4));
        topBar.setBackground(makePanelDrawable(GLASS_BG, GLASS_BORDER, 9));

        tvScores = new TextView(this);
        tvScores.setTextColor(TEXT_BRIGHT);
        tvScores.setTextSize(11);
        tvScores.setTypeface(Typeface.DEFAULT_BOLD);
        tvScores.setTextDirection(View.TEXT_DIRECTION_RTL);
        LinearLayout.LayoutParams scLp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.15f);
        topBar.addView(tvScores, scLp);

        tvStatus = new TextView(this);
        tvStatus.setTextColor(GOLD_ACTIVE);
        tvStatus.setTextSize(11);
        tvStatus.setTypeface(Typeface.DEFAULT_BOLD);
        tvStatus.setGravity(Gravity.CENTER);
        tvStatus.setTextDirection(View.TEXT_DIRECTION_RTL);
        LinearLayout.LayoutParams stLp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.25f);
        topBar.addView(tvStatus, stLp);

        tvGoal = new TextView(this);
        tvGoal.setText("Goal: " + GOAL_SCORE);
        tvGoal.setTextColor(TEXT_SOFT);
        tvGoal.setTextSize(11);
        tvGoal.setTypeface(Typeface.DEFAULT_BOLD);
        tvGoal.setGravity(Gravity.END);
        LinearLayout.LayoutParams gLp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 0.65f);
        topBar.addView(tvGoal, gLp);

        LinearLayout.LayoutParams topParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        topParams.weight = 0f;
        root.addView(topBar, topParams);

        // طاولة اللعب الرئيسية
        tableView = new LuxuryTableView(this);
        LinearLayout.LayoutParams tblParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        tblParams.topMargin = dp(3);
        tblParams.bottomMargin = dp(3);
        root.addView(tableView, tblParams);

        // اختيار الجهة عند إمكانية اللعب يساراً أو يميناً بقيم مختلفة
        sideChoiceBar = new LinearLayout(this);
        sideChoiceBar.setOrientation(LinearLayout.HORIZONTAL);
        sideChoiceBar.setVisibility(View.GONE);
        sideChoiceBar.setPadding(0, 0, 0, dp(2));

        Button btnLeft = makeLuxuryButton("يسار ⬅", BTN_BLUE);
        btnLeft.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (pendingTileIndex >= 0 && pendingTileIndex < playerHand.size()) {
                    playPlayerTile(pendingTileIndex, true);
                }
            }
        });
        LinearLayout.LayoutParams lLp = new LinearLayout.LayoutParams(0, dp(28), 1f);
        lLp.rightMargin = dp(6);
        sideChoiceBar.addView(btnLeft, lLp);

        Button btnRight = makeLuxuryButton("➡ يمين", BTN_GREEN);
        btnRight.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (pendingTileIndex >= 0 && pendingTileIndex < playerHand.size()) {
                    playPlayerTile(pendingTileIndex, false);
                }
            }
        });
        sideChoiceBar.addView(btnRight, new LinearLayout.LayoutParams(0, dp(28), 1f));
        LinearLayout.LayoutParams choiceParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        choiceParams.weight = 0f;
        root.addView(sideChoiceBar, choiceParams);

        // الشريط السفلي: كروت اللاعب + أزرار التحكم
        LinearLayout bottomBar = new LinearLayout(this);
        bottomBar.setOrientation(LinearLayout.HORIZONTAL);
        bottomBar.setGravity(Gravity.CENTER_VERTICAL);
        bottomBar.setPadding(dp(8), dp(4), dp(8), dp(4));
        bottomBar.setBackground(makePanelDrawable(GLASS_BG, GLASS_BORDER, 9));

        HorizontalScrollView handScroll = new HorizontalScrollView(this);
        handScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout.LayoutParams hsLp = new LinearLayout.LayoutParams(
                0, dp(64), 1f);
        hsLp.rightMargin = dp(8);

        handContainer = new LinearLayout(this);
        handContainer.setOrientation(LinearLayout.HORIZONTAL);
        handContainer.setGravity(Gravity.CENTER_VERTICAL);
        handScroll.addView(handContainer);
        bottomBar.addView(handScroll, hsLp);

        LinearLayout actionColumn = new LinearLayout(this);
        actionColumn.setOrientation(LinearLayout.VERTICAL);

        btnDrawOrPass = makeLuxuryButton("اسحب", BTN_AMBER);
        btnDrawOrPass.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onDrawOrPassClicked();
            }
        });
        LinearLayout.LayoutParams drLp = new LinearLayout.LayoutParams(dp(88), dp(29));
        drLp.bottomMargin = dp(4);
        actionColumn.addView(btnDrawOrPass, drLp);

        Button btnNewRound = makeLuxuryButton("جولة جديدة", BTN_RED);
        btnNewRound.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startNewRound();
            }
        });
        actionColumn.addView(btnNewRound, new LinearLayout.LayoutParams(dp(88), dp(29)));

        bottomBar.addView(actionColumn);

        LinearLayout.LayoutParams botParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        botParams.weight = 0f;
        root.addView(bottomBar, botParams);
    }

    private void startNewRound() {
        handler.removeCallbacksAndMessages(null);
        boneyard.clear();
        playerHand.clear();
        botHand.clear();
        chain.clear();

        leftEnd = -1;
        rightEnd = -1;
        roundOver = false;
        pendingTileIndex = -1;
        sideChoiceBar.setVisibility(View.GONE);
        if (tableView != null) {
            tableView.resetPan();
        }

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

        int pDouble = highestDouble(playerHand);
        int bDouble = highestDouble(botHand);

        if (pDouble > bDouble) {
            playerTurn = true;
            setStatus("دورك للبداية [" + pDouble + "|" + pDouble + "]");
        } else if (bDouble > pDouble) {
            playerTurn = false;
            setStatus("الروبوت يبدأ [" + bDouble + "|" + bDouble + "]");
        } else {
            playerTurn = highestSum(playerHand) >= highestSum(botHand);
            setStatus(playerTurn ? "دورك للبداية" : "الروبوت يبدأ");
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

    private int highestSum(List<Tile> hand) {
        int best = -1;
        for (Tile t : hand) {
            if (t.pips() > best) best = t.pips();
        }
        return best;
    }

    private void onTileTap(int index) {
        if (roundOver || !playerTurn || index < 0 || index >= playerHand.size()) return;

        Tile t = playerHand.get(index);
        if (chain.isEmpty()) {
            playPlayerTile(index, true);
            return;
        }

        boolean canLeft = t.matches(leftEnd);
        boolean canRight = t.matches(rightEnd);

        if (!canLeft && !canRight) {
            Toast.makeText(this, "لا يطابق [" + leftEnd + "] أو [" + rightEnd + "]", Toast.LENGTH_SHORT).show();
            return;
        }

        if (canLeft && canRight && leftEnd != rightEnd) {
            pendingTileIndex = index;
            sideChoiceBar.setVisibility(View.VISIBLE);
            setStatus("اختر يسار أو يمين");
            refreshHandViews();
        } else if (canLeft) {
            playPlayerTile(index, true);
        } else {
            playPlayerTile(index, false);
        }
    }

    private void playPlayerTile(int index, boolean onLeft) {
        if (roundOver || !playerTurn || index < 0 || index >= playerHand.size()) return;
        Tile t = playerHand.get(index);
        if (!placeTileOnChain(t, onLeft)) return;

        playerHand.remove(index);
        pendingTileIndex = -1;
        sideChoiceBar.setVisibility(View.GONE);

        if (checkRoundEnd()) return;

        playerTurn = false;
        setStatus("دور الروبوت...");
        refreshUI();
        scheduleBotMove();
    }

    private boolean placeTileOnChain(Tile t, boolean onLeft) {
        if (chain.isEmpty()) {
            chain.add(new PlayedTile(t.a, t.b));
            leftEnd = t.a;
            rightEnd = t.b;
            return true;
        }

        if (onLeft) {
            if (t.b == leftEnd) {
                chain.add(0, new PlayedTile(t.a, t.b));
                leftEnd = t.a;
                return true;
            } else if (t.a == leftEnd) {
                chain.add(0, new PlayedTile(t.b, t.a));
                leftEnd = t.b;
                return true;
            }
        } else {
            if (t.a == rightEnd) {
                chain.add(new PlayedTile(t.a, t.b));
                rightEnd = t.b;
                return true;
            } else if (t.b == rightEnd) {
                chain.add(new PlayedTile(t.b, t.a));
                rightEnd = t.a;
                return true;
            }
        }
        return false;
    }

    private void onDrawOrPassClicked() {
        if (roundOver || !playerTurn) return;

        if (hasAnyMove(playerHand)) {
            Toast.makeText(this, "اضغط على الكرت الأخضر الصالح للعب", Toast.LENGTH_SHORT).show();
            return;
        }

        if (!boneyard.isEmpty()) {
            Tile drawn = boneyard.remove(0);
            playerHand.add(drawn);
            setStatus("سحبت [" + drawn.a + "|" + drawn.b + "]");
            refreshUI();
            checkBlockedGame();
        } else {
            setStatus("تمرير الدور للروبوت");
            playerTurn = false;
            pendingTileIndex = -1;
            sideChoiceBar.setVisibility(View.GONE);
            refreshUI();
            if (!checkBlockedGame()) {
                scheduleBotMove();
            }
        }
    }

    private void scheduleBotMove() {
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                runBotTurn();
            }
        }, 480);
    }

    private void runBotTurn() {
        if (roundOver || playerTurn) return;

        while (!hasAnyMove(botHand) && !boneyard.isEmpty()) {
            botHand.add(boneyard.remove(0));
            refreshUI();
        }

        int bestIdx = -1;
        boolean bestLeft = true;
        int bestScore = Integer.MIN_VALUE;

        for (int i = 0; i < botHand.size(); i++) {
            Tile t = botHand.get(i);
            int base = t.pips() * 3 + (t.isDouble() ? 10 : 0);

            if (chain.isEmpty()) {
                int sc = base + countSupport(botHand, i, t.a) * 6 + countSupport(botHand, i, t.b) * 6;
                if (sc > bestScore) {
                    bestScore = sc;
                    bestIdx = i;
                    bestLeft = true;
                }
            } else {
                if (t.matches(leftEnd)) {
                    int newLeft = (t.a == leftEnd) ? t.b : t.a;
                    int sc = evaluateMove(botHand, i, newLeft, rightEnd, base);
                    if (sc > bestScore) {
                        bestScore = sc;
                        bestIdx = i;
                        bestLeft = true;
                    }
                }
                if (t.matches(rightEnd)) {
                    int newRight = (t.a == rightEnd) ? t.b : t.a;
                    int sc = evaluateMove(botHand, i, leftEnd, newRight, base);
                    if (sc > bestScore) {
                        bestScore = sc;
                        bestIdx = i;
                        bestLeft = false;
                    }
                }
            }
        }

        if (bestIdx != -1) {
            Tile chosen = botHand.remove(bestIdx);
            placeTileOnChain(chosen, bestLeft);
            if (checkRoundEnd()) return;

            playerTurn = true;
            setStatus("دورك [" + leftEnd + "] • [" + rightEnd + "]");
            refreshUI();
            checkBlockedGame();
        } else {
            if (!checkBlockedGame()) {
                playerTurn = true;
                setStatus("الروبوت مرّر — دورك");
                refreshUI();
            }
        }
    }

    private int evaluateMove(List<Tile> hand, int skipIdx, int nextLeft, int nextRight, int base) {
        int sc = base;
        int supL = countSupport(hand, skipIdx, nextLeft);
        int supR = countSupport(hand, skipIdx, nextRight);
        sc += (supL + supR) * 8;

        if (hand.size() - 1 == 0) sc += 120;
        else if (hand.size() - 1 == 1) sc += 25;

        if (supL == 0 && nextLeft >= 5) sc -= 8;
        if (supR == 0 && nextRight >= 5) sc -= 8;
        return sc;
    }

    private int countSupport(List<Tile> hand, int skipIdx, int val) {
        int c = 0;
        for (int i = 0; i < hand.size(); i++) {
            if (i == skipIdx) continue;
            if (hand.get(i).matches(val)) c++;
        }
        return c;
    }

    private boolean hasAnyMove(List<Tile> hand) {
        if (hand.isEmpty()) return false;
        if (chain.isEmpty()) return true;
        for (Tile t : hand) {
            if (t.matches(leftEnd) || t.matches(rightEnd)) return true;
        }
        return false;
    }

    private boolean checkRoundEnd() {
        if (playerHand.isEmpty()) {
            roundOver = true;
            int pts = sumPips(botHand);
            playerScore += pts;
            setStatus("فزت بالجولة (+" + pts + ")");
            refreshUI();
            return true;
        }
        if (botHand.isEmpty()) {
            roundOver = true;
            int pts = sumPips(playerHand);
            botScore += pts;
            setStatus("فاز الروبوت (+" + pts + ")");
            refreshUI();
            return true;
        }
        return checkBlockedGame();
    }

    private boolean checkBlockedGame() {
        if (!boneyard.isEmpty()) return false;
        if (hasAnyMove(playerHand) || hasAnyMove(botHand)) return false;

        roundOver = true;
        int pSum = sumPips(playerHand);
        int bSum = sumPips(botHand);

        if (pSum < bSum) {
            int diff = bSum - pSum;
            playerScore += diff;
            setStatus("قفلت! فزت (" + pSum + " / " + bSum + ")");
        } else if (bSum < pSum) {
            int diff = pSum - bSum;
            botScore += diff;
            setStatus("قفلت! فاز الروبوت (" + bSum + " / " + pSum + ")");
        } else {
            setStatus("تعادل (" + pSum + ")");
        }
        refreshUI();
        return true;
    }

    private int sumPips(List<Tile> hand) {
        int s = 0;
        for (Tile t : hand) s += t.pips();
        return s;
    }

    private void refreshUI() {
        tvScores.setText("أنت: " + playerScore + "  |  روبوت: " + botScore
                + "  •  سحب: " + boneyard.size());

        if (roundOver) {
            btnDrawOrPass.setText("انتهت");
            btnDrawOrPass.setEnabled(false);
        } else if (!playerTurn) {
            btnDrawOrPass.setText("روبوت...");
            btnDrawOrPass.setEnabled(false);
        } else if (hasAnyMove(playerHand)) {
            btnDrawOrPass.setText("جاهز للعب");
            btnDrawOrPass.setEnabled(false);
        } else if (!boneyard.isEmpty()) {
            btnDrawOrPass.setText("اسحب (" + boneyard.size() + ")");
            btnDrawOrPass.setEnabled(true);
        } else {
            btnDrawOrPass.setText("تمرير");
            btnDrawOrPass.setEnabled(true);
        }

        refreshHandViews();
        tableView.invalidate();
    }

    private void refreshHandViews() {
        handContainer.removeAllViews();
        for (int i = 0; i < playerHand.size(); i++) {
            final int idx = i;
            Tile t = playerHand.get(i);
            boolean playable = playerTurn && !roundOver
                    && (chain.isEmpty() || t.matches(leftEnd) || t.matches(rightEnd));
            boolean isSelected = (idx == pendingTileIndex);

            LuxuryHandTile hv = new LuxuryHandTile(this, t.a, t.b, playable, isSelected);
            hv.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    onTileTap(idx);
                }
            });

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(40), dp(58));
            if (i > 0) lp.leftMargin = dp(6);
            handContainer.addView(hv, lp);
        }
    }

    private void setStatus(String s) {
        if (tvStatus != null) tvStatus.setText(s);
    }

    private Button makeLuxuryButton(String text, int bgColor) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextColor(TEXT_BRIGHT);
        b.setTextSize(10);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setPadding(dp(2), 0, dp(2), 0);
        b.setAllCaps(false);
        b.setTextDirection(View.TEXT_DIRECTION_RTL);
        b.setBackground(makePanelDrawable(bgColor, 0xFF93C5FD, 7));
        return b;
    }

    private GradientDrawable makePanelDrawable(int fill, int stroke, int radDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(fill);
        gd.setCornerRadius(dp(radDp));
        gd.setStroke(dp(1), stroke);
        return gd;
    }

    private class LuxuryHandTile extends View {
        private final int a;
        private final int b;
        private final boolean playable;
        private final boolean selected;
        private final Paint pShadow = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint pBody = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint pStroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint pDivider = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint pPip = new Paint(Paint.ANTI_ALIAS_FLAG);

        LuxuryHandTile(Activity ctx, int a, int b, boolean playable, boolean selected) {
            super(ctx);
            this.a = a;
            this.b = b;
            this.playable = playable;
            this.selected = selected;
            pShadow.setColor(0x66000000);
            pDivider.setColor(0xFF334155);
            pDivider.setStrokeWidth(dpFloat(1.4f));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth();
            float h = getHeight();

            RectF sh = new RectF(dpFloat(3f), dpFloat(4f), w - dpFloat(1f), h - dpFloat(1f));
            canvas.drawRoundRect(sh, dpFloat(6f), dpFloat(6f), pShadow);

            RectF r = new RectF(dpFloat(2f), dpFloat(2f), w - dpFloat(2f), h - dpFloat(3f));
            pBody.setColor(playable ? 0xFFFDFEFE : 0xFF94A3B8);
            canvas.drawRoundRect(r, dpFloat(6f), dpFloat(6f), pBody);

            pStroke.setStyle(Paint.Style.STROKE);
            if (selected) {
                pStroke.setColor(0xFF38BDF8);
                pStroke.setStrokeWidth(dpFloat(2.6f));
            } else if (playable) {
                pStroke.setColor(0xFF22C55E);
                pStroke.setStrokeWidth(dpFloat(2f));
            } else {
                pStroke.setColor(0xFF475569);
                pStroke.setStrokeWidth(dpFloat(1f));
            }
            canvas.drawRoundRect(r, dpFloat(6f), dpFloat(6f), pStroke);

            float midY = r.top + r.height() / 2f;
            canvas.drawLine(r.left + dpFloat(5f), midY, r.right - dpFloat(5f), midY, pDivider);

            drawHalfPips(canvas, a, r.left, r.top, r.width(), r.height() / 2f);
            drawHalfPips(canvas, b, r.left, midY, r.width(), r.height() / 2f);
        }

        private void drawHalfPips(Canvas c, int val, float x, float y, float w, float h) {
            pPip.setStyle(Paint.Style.FILL);
            pPip.setColor(colorForPip(val));
            float rad = Math.min(w, h) * 0.1f;
            float cx = x + w / 2f;
            float cy = y + h / 2f;
            float dx = w * 0.25f;
            float dy = h * 0.25f;

            if (val == 1 || val == 3 || val == 5) c.drawCircle(cx, cy, rad, pPip);
            if (val >= 2) {
                c.drawCircle(cx - dx, cy - dy, rad, pPip);
                c.drawCircle(cx + dx, cy + dy, rad, pPip);
            }
            if (val >= 4) {
                c.drawCircle(cx + dx, cy - dy, rad, pPip);
                c.drawCircle(cx - dx, cy + dy, rad, pPip);
            }
            if (val == 6) {
                c.drawCircle(cx - dx, cy, rad, pPip);
                c.drawCircle(cx + dx, cy, rad, pPip);
            }
        }
    }

    // طاولة فخمة بسلسلة مستقيمة ومنسقة وبدون أي تعويج
    private class LuxuryTableView extends View {
        private final Paint pBg = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint pCenterGlow = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint pFeltLine = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint pBorder = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint pShadow = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint pTile = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint pTileBorder = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint pDivider = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint pPip = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint pCardBg = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint pCardRing = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint pLabel = new Paint(Paint.ANTI_ALIAS_FLAG);

        private float panX = 0f;
        private float panY = 0f;
        private float lastX = 0f;
        private float lastY = 0f;

        LuxuryTableView(Activity ctx) {
            super(ctx);
            pFeltLine.setColor(0x1893C5FD);
            pFeltLine.setStyle(Paint.Style.STROKE);
            pFeltLine.setStrokeWidth(dpFloat(1f));

            pBorder.setColor(GLASS_BORDER);
            pBorder.setStyle(Paint.Style.STROKE);
            pBorder.setStrokeWidth(dpFloat(1.5f));

            pShadow.setColor(0x66000000);
            pTile.setColor(0xFFFDFEFE);
            pTileBorder.setColor(0xFF0F172A);
            pTileBorder.setStyle(Paint.Style.STROKE);
            pTileBorder.setStrokeWidth(dpFloat(1.6f));

            pDivider.setColor(0xFF334155);
            pDivider.setStrokeWidth(dpFloat(1.3f));

            pCardRing.setStyle(Paint.Style.STROKE);
            pCardRing.setStrokeWidth(dpFloat(2f));

            pLabel.setTypeface(Typeface.DEFAULT_BOLD);
            pLabel.setTextAlign(Paint.Align.CENTER);
        }

        void resetPan() {
            panX = 0f;
            panY = 0f;
            invalidate();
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
            if (w <= 0 || h <= 0) return;

            LinearGradient bgGrad = new LinearGradient(0, 0, 0, h,
                    new int[]{ROYAL_MID, ROYAL_DARK, 0xFF020712},
                    new float[]{0f, 0.6f, 1f},
                    Shader.TileMode.CLAMP);
            pBg.setShader(bgGrad);

            RectF tableRect = new RectF(1, 1, w - 1, h - 1);
            canvas.drawRoundRect(tableRect, dpFloat(11f), dpFloat(11f), pBg);

            RadialGradient glow = new RadialGradient(
                    w / 2f, h / 2f, Math.max(w, h) * 0.42f,
                    new int[]{0x382563EB, 0x00030B1C},
                    null,
                    Shader.TileMode.CLAMP);
            pCenterGlow.setShader(glow);
            canvas.drawRoundRect(tableRect, dpFloat(11f), dpFloat(11f), pCenterGlow);

            // خط منتصف الطاولة الخفيف
            canvas.drawLine(dpFloat(18f), h / 2f, w - dpFloat(18f), h / 2f, pFeltLine);
            canvas.drawRoundRect(tableRect, dpFloat(11f), dpFloat(11f), pBorder);

            // بطاقات اللاعبين (BOT في الأعلى و YOU في الأسفل)
            drawPlayerPill(canvas, w / 2f, dpFloat(18f),
                    "BOT  (" + botHand.size() + ")", !playerTurn && !roundOver, 0xFF5B21B6);
            drawPlayerPill(canvas, dpFloat(62f), h - dpFloat(18f),
                    "YOU  (" + playerHand.size() + ")", playerTurn && !roundOver, 0xFF1E40AF);

            if (chain.isEmpty()) {
                pLabel.setColor(TEXT_SOFT);
                pLabel.setTextSize(dpFloat(12f));
                canvas.drawText("اختر كرتاً لبدء الجولة على الطاولة", w / 2f, h / 2f + dpFloat(4f), pLabel);
                return;
            }

            // رسم السلسلة بخط مستقيم ومنسق بدون أي تعويج
            float unitW = dpFloat(28f);
            float unitH = dpFloat(52f);
            float gap = dpFloat(4f);
            float totalW = 0f;
            for (PlayedTile pt : chain) {
                totalW += (pt.isDouble() ? unitW : unitH) + gap;
            }

            float maxPanX = Math.max(dpFloat(24f), (totalW - w) / 2f + dpFloat(45f));
            if (panX > maxPanX) panX = maxPanX;
            if (panX < -maxPanX) panX = -maxPanX;

            float maxPanY = dpFloat(36f);
            if (panY > maxPanY) panY = maxPanY;
            if (panY < -maxPanY) panY = -maxPanY;

            float startX = (w - totalW) / 2f + panX;
            float centerY = h / 2f + panY;

            for (int i = 0; i < chain.size(); i++) {
                PlayedTile pt = chain.get(i);
                boolean dbl = pt.isDouble();
                float tw = dbl ? unitW : unitH;
                float th = dbl ? unitH : unitW;
                float top = centerY - th / 2f;

                RectF shadow = new RectF(startX + dpFloat(2f), top + dpFloat(3f),
                        startX + tw + dpFloat(2f), top + th + dpFloat(3f));
                canvas.drawRoundRect(shadow, dpFloat(4f), dpFloat(4f), pShadow);

                RectF rect = new RectF(startX, top, startX + tw, top + th);
                canvas.drawRoundRect(rect, dpFloat(4f), dpFloat(4f), pTile);
                canvas.drawRoundRect(rect, dpFloat(4f), dpFloat(4f), pTileBorder);

                if (dbl) {
                    float midY = top + th / 2f;
                    canvas.drawLine(startX + dpFloat(3f), midY, startX + tw - dpFloat(3f), midY, pDivider);
                    drawBoardPips(canvas, pt.left, startX, top, tw, th / 2f);
                    drawBoardPips(canvas, pt.right, startX, midY, tw, th / 2f);
                } else {
                    float midX = startX + tw / 2f;
                    canvas.drawLine(midX, top + dpFloat(3f), midX, top + th - dpFloat(3f), pDivider);
                    drawBoardPips(canvas, pt.left, startX, top, tw / 2f, th);
                    drawBoardPips(canvas, pt.right, midX, top, tw / 2f, th);
                }

                startX += tw + gap;
            }

            // مؤشر الأطراف في الزاوية السفلية اليمنى
            pLabel.setColor(TEXT_SOFT);
            pLabel.setTextSize(dpFloat(10f));
            pLabel.setTextAlign(Paint.Align.RIGHT);
            canvas.drawText("الأطراف: [" + leftEnd + "]  ◄──►  [" + rightEnd + "]",
                    w - dpFloat(14f), h - dpFloat(14f), pLabel);
            pLabel.setTextAlign(Paint.Align.CENTER);
        }

        private void drawPlayerPill(Canvas c, float cx, float cy, String title, boolean active, int bgColor) {
            float pw = dpFloat(84f);
            float ph = dpFloat(22f);
            RectF pill = new RectF(cx - pw / 2f, cy - ph / 2f, cx + pw / 2f, cy + ph / 2f);

            pCardBg.setColor(bgColor);
            c.drawRoundRect(pill, dpFloat(11f), dpFloat(11f), pCardBg);

            pCardRing.setColor(active ? GOLD_ACTIVE : 0xFF60A5FA);
            c.drawRoundRect(pill, dpFloat(11f), dpFloat(11f), pCardRing);

            pLabel.setColor(TEXT_BRIGHT);
            pLabel.setTextSize(dpFloat(9.5f));
            c.drawText(title, cx, cy + dpFloat(3.2f), pLabel);
        }

        private void drawBoardPips(Canvas c, int val, float x, float y, float w, float h) {
            pPip.setStyle(Paint.Style.FILL);
            pPip.setColor(colorForPip(val));
            float rad = Math.min(w, h) * 0.1f;
            float cx = x + w / 2f;
            float cy = y + h / 2f;
            float dx = w * 0.25f;
            float dy = h * 0.25f;

            if (val == 1 || val == 3 || val == 5) c.drawCircle(cx, cy, rad, pPip);
            if (val >= 2) {
                c.drawCircle(cx - dx, cy - dy, rad, pPip);
                c.drawCircle(cx + dx, cy + dy, rad, pPip);
            }
            if (val >= 4) {
                c.drawCircle(cx + dx, cy - dy, rad, pPip);
                c.drawCircle(cx - dx, cy + dy, rad, pPip);
            }
            if (val == 6) {
                c.drawCircle(cx - dx, cy, rad, pPip);
                c.drawCircle(cx + dx, cy, rad, pPip);
            }
        }
    }
}

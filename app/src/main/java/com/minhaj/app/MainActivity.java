package com.minhaj.app;

import android.app.Activity;
import android.content.pm.ActivityInfo;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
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

    private static final int NAVY_DARK = 0xFF040D21;
    private static final int NAVY_MID = 0xFF0A2351;
    private static final int NAVY_GLOW = 0xFF143D8A;
    private static final int PANEL_BG = 0xFF081736;
    private static final int PANEL_BORDER = 0xFF1E40AF;

    private static final int ACCENT_BLUE = 0xFF2563EB;
    private static final int ACCENT_GREEN = 0xFF16A34A;
    private static final int ACCENT_AMBER = 0xFFD97706;
    private static final int ACCENT_RED = 0xFFDC2626;
    private static final int TEXT_MAIN = 0xFFF8FAFC;
    private static final int TEXT_MUTED = 0xFF93C5FD;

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

    private TextView tvScoreboard;
    private TextView tvGoal;
    private TextView tvStatus;
    private LinearLayout handContainer;
    private LinearLayout sideChoiceBar;
    private Button btnDrawOrPass;
    private DominoStageView stageView;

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
            getWindow().setStatusBarColor(NAVY_DARK);
            getWindow().setNavigationBarColor(NAVY_DARK);
        } catch (Exception ignored) {
        }

        try {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
        } catch (Exception ignored) {
        }

        buildUi();
        startNewRound();
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(NAVY_DARK);
        root.setPadding(dp(6), dp(4), dp(6), dp(4));
        setContentView(root);

        // شريط علوي رفيع وواضح شبيه بالصورة (نقاط + هدف + حالة)
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(dp(8), dp(3), dp(8), dp(3));
        topBar.setBackground(makeRounded(PANEL_BG, PANEL_BORDER, 8, 1));

        tvScoreboard = new TextView(this);
        tvScoreboard.setTextColor(TEXT_MAIN);
        tvScoreboard.setTextSize(11);
        tvScoreboard.setTypeface(Typeface.DEFAULT_BOLD);
        tvScoreboard.setTextDirection(View.TEXT_DIRECTION_RTL);
        LinearLayout.LayoutParams sbLp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        topBar.addView(tvScoreboard, sbLp);

        tvStatus = new TextView(this);
        tvStatus.setTextColor(0xFFFACC15);
        tvStatus.setTextSize(11);
        tvStatus.setTypeface(Typeface.DEFAULT_BOLD);
        tvStatus.setGravity(Gravity.CENTER);
        tvStatus.setTextDirection(View.TEXT_DIRECTION_RTL);
        LinearLayout.LayoutParams stLp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.3f);
        topBar.addView(tvStatus, stLp);

        tvGoal = new TextView(this);
        tvGoal.setText("Goal: " + GOAL_SCORE);
        tvGoal.setTextColor(TEXT_MUTED);
        tvGoal.setTextSize(11);
        tvGoal.setTypeface(Typeface.DEFAULT_BOLD);
        tvGoal.setGravity(Gravity.END);
        LinearLayout.LayoutParams gLp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 0.7f);
        topBar.addView(tvGoal, gLp);

        LinearLayout.LayoutParams topLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        topLp.weight = 0f;
        root.addView(topBar, topLp);

        // طاولة اللعب الرئيسية بالخلفية الزرقاء واللاعبين والسلسلة
        stageView = new DominoStageView(this);
        LinearLayout.LayoutParams stgLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        stgLp.topMargin = dp(3);
        stgLp.bottomMargin = dp(3);
        root.addView(stageView, stgLp);

        // اختيار يسار/يمين عند الحاجة فقط
        sideChoiceBar = new LinearLayout(this);
        sideChoiceBar.setOrientation(LinearLayout.HORIZONTAL);
        sideChoiceBar.setVisibility(View.GONE);
        sideChoiceBar.setPadding(0, 0, 0, dp(2));

        Button btnLeft = makeActionButton("يسار ⬅", ACCENT_BLUE);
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

        Button btnRight = makeActionButton("➡ يمين", ACCENT_GREEN);
        btnRight.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (pendingTileIndex >= 0 && pendingTileIndex < playerHand.size()) {
                    playPlayerTile(pendingTileIndex, false);
                }
            }
        });
        sideChoiceBar.addView(btnRight, new LinearLayout.LayoutParams(0, dp(28), 1f));
        LinearLayout.LayoutParams chLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        chLp.weight = 0f;
        root.addView(sideChoiceBar, chLp);

        // الشريط السفلي: كروت اللاعب + أزرار السحب والجولة الجديدة
        LinearLayout bottomStrip = new LinearLayout(this);
        bottomStrip.setOrientation(LinearLayout.HORIZONTAL);
        bottomStrip.setGravity(Gravity.CENTER_VERTICAL);
        bottomStrip.setPadding(dp(6), dp(3), dp(6), dp(3));
        bottomStrip.setBackground(makeRounded(PANEL_BG, PANEL_BORDER, 8, 1));

        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        LinearLayout.LayoutParams scLp = new LinearLayout.LayoutParams(
                0, dp(60), 1f);
        scLp.rightMargin = dp(6);

        handContainer = new LinearLayout(this);
        handContainer.setOrientation(LinearLayout.HORIZONTAL);
        handContainer.setGravity(Gravity.CENTER_VERTICAL);
        scroll.addView(handContainer);
        bottomStrip.addView(scroll, scLp);

        LinearLayout ctrlCol = new LinearLayout(this);
        ctrlCol.setOrientation(LinearLayout.VERTICAL);

        btnDrawOrPass = makeActionButton("اسحب", ACCENT_AMBER);
        btnDrawOrPass.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onDrawOrPassClicked();
            }
        });
        LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(dp(84), dp(27));
        dLp.bottomMargin = dp(4);
        ctrlCol.addView(btnDrawOrPass, dLp);

        Button btnNew = makeActionButton("جولة جديدة", ACCENT_RED);
        btnNew.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startNewRound();
            }
        });
        ctrlCol.addView(btnNew, new LinearLayout.LayoutParams(dp(84), dp(27)));

        bottomStrip.addView(ctrlCol);

        LinearLayout.LayoutParams botLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        botLp.weight = 0f;
        root.addView(bottomStrip, botLp);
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
        }, 500);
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
        tvScoreboard.setText("أنت: " + playerScore + "  |  روبوت: " + botScore
                + "  •  كروت: " + playerHand.size() + "/" + botHand.size()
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
        stageView.invalidate();
    }

    private void refreshHandViews() {
        handContainer.removeAllViews();
        for (int i = 0; i < playerHand.size(); i++) {
            final int idx = i;
            Tile t = playerHand.get(i);
            boolean playable = playerTurn && !roundOver
                    && (chain.isEmpty() || t.matches(leftEnd) || t.matches(rightEnd));
            boolean isSelected = (idx == pendingTileIndex);

            HandTileView hv = new HandTileView(this, t.a, t.b, playable, isSelected);
            hv.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    onTileTap(idx);
                }
            });

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(38), dp(54));
            if (i > 0) lp.leftMargin = dp(5);
            handContainer.addView(hv, lp);
        }
    }

    private void setStatus(String s) {
        if (tvStatus != null) tvStatus.setText(s);
    }

    private Button makeActionButton(String text, int bgColor) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextColor(Color.WHITE);
        b.setTextSize(10);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setPadding(dp(2), 0, dp(2), 0);
        b.setAllCaps(false);
        b.setTextDirection(View.TEXT_DIRECTION_RTL);
        b.setBackground(makeRounded(bgColor, 0xFF93C5FD, 7, 1));
        return b;
    }

    private GradientDrawable makeRounded(int fill, int stroke, int radDp, int strokeDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(fill);
        gd.setCornerRadius(dp(radDp));
        gd.setStroke(dp(strokeDp), stroke);
        return gd;
    }

    private class HandTileView extends View {
        private final int a;
        private final int b;
        private final boolean playable;
        private final boolean selected;
        private final Paint pFill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint pStroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint pPip = new Paint(Paint.ANTI_ALIAS_FLAG);

        HandTileView(Activity ctx, int a, int b, boolean playable, boolean selected) {
            super(ctx);
            this.a = a;
            this.b = b;
            this.playable = playable;
            this.selected = selected;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth();
            float h = getHeight();
            RectF r = new RectF(2, 2, w - 2, h - 2);

            pFill.setColor(playable ? 0xFFF8FAFC : 0xFF94A3B8);
            canvas.drawRoundRect(r, dpFloat(5f), dpFloat(5f), pFill);

            pStroke.setStyle(Paint.Style.STROKE);
            if (selected) {
                pStroke.setColor(0xFF38BDF8);
                pStroke.setStrokeWidth(dpFloat(2.5f));
            } else if (playable) {
                pStroke.setColor(0xFF22C55E);
                pStroke.setStrokeWidth(dpFloat(2f));
            } else {
                pStroke.setColor(0xFF475569);
                pStroke.setStrokeWidth(dpFloat(1f));
            }
            canvas.drawRoundRect(r, dpFloat(5f), dpFloat(5f), pStroke);

            pPip.setColor(0xFF1E293B);
            pPip.setStrokeWidth(dpFloat(1.4f));
            canvas.drawLine(dpFloat(4f), h / 2f, w - dpFloat(4f), h / 2f, pPip);

            drawHalfPips(canvas, a, 0, 0, w, h / 2f);
            drawHalfPips(canvas, b, 0, h / 2f, w, h / 2f);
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

    // طاولة اللعب بالخلفية الزرقاء والأفاتارات وسلسلة الكروت
    private class DominoStageView extends View {
        private final Paint pBg = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint pGlow = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint pBorder = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint pTile = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint pTileBorder = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint pPip = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint pAvatarBg = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint pAvatarRing = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint pText = new Paint(Paint.ANTI_ALIAS_FLAG);

        private float panX = 0f;
        private float lastX = 0f;

        DominoStageView(Activity ctx) {
            super(ctx);
            pBorder.setColor(PANEL_BORDER);
            pBorder.setStyle(Paint.Style.STROKE);
            pBorder.setStrokeWidth(dpFloat(1.5f));

            pTile.setColor(0xFFF8FAFC);
            pTileBorder.setColor(0xFF0F172A);
            pTileBorder.setStyle(Paint.Style.STROKE);
            pTileBorder.setStrokeWidth(dpFloat(1.6f));

            pAvatarRing.setStyle(Paint.Style.STROKE);
            pAvatarRing.setStrokeWidth(dpFloat(2.5f));

            pText.setColor(TEXT_MAIN);
            pText.setTextSize(dpFloat(10f));
            pText.setTypeface(Typeface.DEFAULT_BOLD);
            pText.setTextAlign(Paint.Align.CENTER);
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            if (event.getAction() == MotionEvent.ACTION_DOWN) {
                lastX = event.getX();
                return true;
            } else if (event.getAction() == MotionEvent.ACTION_MOVE) {
                panX += (event.getX() - lastX);
                lastX = event.getX();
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

            LinearGradient grad = new LinearGradient(0, 0, 0, h,
                    new int[]{NAVY_MID, NAVY_DARK, 0xFF030814},
                    new float[]{0f, 0.55f, 1f},
                    Shader.TileMode.CLAMP);
            pBg.setShader(grad);

            RectF box = new RectF(1, 1, w - 1, h - 1);
            canvas.drawRoundRect(box, dpFloat(10f), dpFloat(10f), pBg);

            pGlow.setColor(NAVY_GLOW);
            pGlow.setAlpha(45);
            canvas.drawCircle(w / 2f, h / 2f, Math.min(w, h) * 0.42f, pGlow);
            canvas.drawRoundRect(box, dpFloat(10f), dpFloat(10f), pBorder);

            // رسم أفاتار الروبوت أعلى الطاولة وأفاتار اللاعب أسفل الطاولة
            drawPlayerBadge(canvas, w * 0.5f, dpFloat(24f), "BOT", !playerTurn && !roundOver, 0xFF7C3AED);
            drawPlayerBadge(canvas, w * 0.14f, h - dpFloat(24f), "YOU", playerTurn && !roundOver, 0xFF2563EB);

            if (!chain.isEmpty()) {
                pText.setColor(TEXT_MUTED);
                canvas.drawText("[" + leftEnd + "]  ◄  سلسلة الطاولة  ►  [" + rightEnd + "]",
                        w - dpFloat(95f), h - dpFloat(14f), pText);
            } else {
                pText.setColor(TEXT_MUTED);
                canvas.drawText("اختر كرتاً من الأسفل لبدء اللعب على الطاولة", w / 2f, h / 2f, pText);
                return;
            }

            float unitW = dpFloat(28f);
            float unitH = dpFloat(52f);
            float gap = dpFloat(4f);
            float totalW = 0f;
            for (PlayedTile pt : chain) {
                totalW += (pt.isDouble() ? unitW : unitH) + gap;
            }

            float maxPan = Math.max(dpFloat(20f), (totalW - w) / 2f + dpFloat(40f));
            if (panX > maxPan) panX = maxPan;
            if (panX < -maxPan) panX = -maxPan;

            float startX = (w - totalW) / 2f + panX;
            float baseY = h / 2f;

            for (int i = 0; i < chain.size(); i++) {
                PlayedTile pt = chain.get(i);
                boolean dbl = pt.isDouble();
                float tw = dbl ? unitW : unitH;
                float th = dbl ? unitH : unitW;

                // انعطاف خفيف متناوب لتوزيع الكروت بشكل حيوي داخل الطاولة العريضة
                float offsetY = ((i % 4 == 1) ? -dpFloat(8f) : ((i % 4 == 3) ? dpFloat(8f) : 0f));
                float top = baseY + offsetY - th / 2f;

                RectF r = new RectF(startX, top, startX + tw, top + th);
                canvas.drawRoundRect(r, dpFloat(4f), dpFloat(4f), pTile);
                canvas.drawRoundRect(r, dpFloat(4f), dpFloat(4f), pTileBorder);

                pPip.setColor(0xFF1E293B);
                pPip.setStrokeWidth(dpFloat(1.3f));
                if (dbl) {
                    float midY = top + th / 2f;
                    canvas.drawLine(startX + dpFloat(3f), midY, startX + tw - dpFloat(3f), midY, pPip);
                    drawBoardPips(canvas, pt.left, startX, top, tw, th / 2f);
                    drawBoardPips(canvas, pt.right, startX, midY, tw, th / 2f);
                } else {
                    float midX = startX + tw / 2f;
                    canvas.drawLine(midX, top + dpFloat(3f), midX, top + th - dpFloat(3f), pPip);
                    drawBoardPips(canvas, pt.left, startX, top, tw / 2f, th);
                    drawBoardPips(canvas, pt.right, midX, top, tw / 2f, th);
                }

                startX += tw + gap;
            }
        }

        private void drawPlayerBadge(Canvas c, float cx, float cy, String tag, boolean active, int fillColor) {
            float rad = dpFloat(15f);
            pAvatarBg.setColor(fillColor);
            c.drawCircle(cx, cy, rad, pAvatarBg);

            pAvatarRing.setColor(active ? 0xFFFACC15 : 0xFF60A5FA);
            c.drawCircle(cx, cy, rad + dpFloat(2f), pAvatarRing);

            pText.setColor(Color.WHITE);
            pText.setTextSize(dpFloat(9f));
            c.drawText(tag, cx, cy + dpFloat(3f), pText);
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

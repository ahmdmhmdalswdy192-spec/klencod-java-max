package com.minhaj.app;

import android.app.Activity;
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
    private static final int TABLE_GREEN = 0xFF0F2922;
    private static final int TABLE_BORDER = 0xFF1F4E43;
    private static final int ACCENT_BLUE = 0xFF2563EB;
    private static final int ACCENT_GREEN = 0xFF16A34A;
    private static final int ACCENT_AMBER = 0xFFD97706;
    private static final int ACCENT_RED = 0xFFDC2626;
    private static final int TEXT_MAIN = 0xFFF8FAFC;
    private static final int TEXT_MUTED = 0xFF94A3B8;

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
    private int selectedIndex = -1;

    private int playerScore = 0;
    private int botScore = 0;

    private TextView tvScores;
    private TextView tvStatus;
    private TextView tvCounts;
    private LinearLayout handContainer;
    private LinearLayout sideChoiceBar;
    private Button btnDrawOrPass;
    private BoardCanvas boardCanvas;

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
        root.setPadding(dp(8), dp(8), dp(8), dp(8));
        setContentView(root);

        // البطاقة العلوية المضغوطة لإعطاء مساحة أكبر للطاولة
        LinearLayout topCard = new LinearLayout(this);
        topCard.setOrientation(LinearLayout.VERTICAL);
        topCard.setPadding(dp(8), dp(6), dp(8), dp(6));
        topCard.setBackground(makeRounded(SURFACE, 0xFF334155, 12, 1));

        tvScores = new TextView(this);
        tvScores.setTextColor(TEXT_MAIN);
        tvScores.setTextSize(14);
        tvScores.setTypeface(Typeface.DEFAULT_BOLD);
        tvScores.setGravity(Gravity.CENTER);
        tvScores.setTextDirection(View.TEXT_DIRECTION_RTL);
        topCard.addView(tvScores);

        tvStatus = new TextView(this);
        tvStatus.setTextColor(0xFFFACC15);
        tvStatus.setTextSize(13);
        tvStatus.setTypeface(Typeface.DEFAULT_BOLD);
        tvStatus.setGravity(Gravity.CENTER);
        tvStatus.setTextDirection(View.TEXT_DIRECTION_RTL);
        LinearLayout.LayoutParams stLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        stLp.topMargin = dp(2);
        topCard.addView(tvStatus, stLp);

        tvCounts = new TextView(this);
        tvCounts.setTextColor(TEXT_MUTED);
        tvCounts.setTextSize(11);
        tvCounts.setGravity(Gravity.CENTER);
        tvCounts.setTextDirection(View.TEXT_DIRECTION_RTL);
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        cLp.topMargin = dp(2);
        topCard.addView(tvCounts, cLp);

        root.addView(topCard, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        // طاولة اللعب الموسّعة
        boardCanvas = new BoardCanvas(this);
        LinearLayout.LayoutParams boardLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1.45f);
        boardLp.topMargin = dp(6);
        boardLp.bottomMargin = dp(6);
        root.addView(boardCanvas, boardLp);

        // شريط اختيار جهة اللعب (يسار أو يمين) إذا الكرت يركب على الطرفين
        sideChoiceBar = new LinearLayout(this);
        sideChoiceBar.setOrientation(LinearLayout.HORIZONTAL);
        sideChoiceBar.setVisibility(View.GONE);
        sideChoiceBar.setPadding(0, 0, 0, dp(4));

        Button btnPlayLeft = makeActionButton("العب يسار ⬅", ACCENT_BLUE);
        btnPlayLeft.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (selectedIndex >= 0 && selectedIndex < playerHand.size()) {
                    playPlayerTile(selectedIndex, true);
                }
            }
        });
        LinearLayout.LayoutParams lLp = new LinearLayout.LayoutParams(0, dp(38), 1f);
        lLp.rightMargin = dp(6);
        sideChoiceBar.addView(btnPlayLeft, lLp);

        Button btnPlayRight = makeActionButton("➡ العب يمين", ACCENT_GREEN);
        btnPlayRight.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (selectedIndex >= 0 && selectedIndex < playerHand.size()) {
                    playPlayerTile(selectedIndex, false);
                }
            }
        });
        sideChoiceBar.addView(btnPlayRight, new LinearLayout.LayoutParams(0, dp(38), 1f));
        root.addView(sideChoiceBar);

        // منطقة كروت اللاعب القابلة للتمرير الأفقي
        LinearLayout handBox = new LinearLayout(this);
        handBox.setOrientation(LinearLayout.VERTICAL);
        handBox.setPadding(dp(8), dp(6), dp(8), dp(6));
        handBox.setBackground(makeRounded(SURFACE, 0xFF334155, 12, 1));

        TextView handTitle = new TextView(this);
        handTitle.setText("كروتك (اضغط على الكرت للعب):");
        handTitle.setTextColor(TEXT_MUTED);
        handTitle.setTextSize(11);
        handTitle.setTextDirection(View.TEXT_DIRECTION_RTL);
        handBox.addView(handTitle);

        HorizontalScrollView scroll = new HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        LinearLayout.LayoutParams scLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(90));
        scLp.topMargin = dp(4);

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
        botCtrlLp.topMargin = dp(6);

        btnDrawOrPass = makeActionButton("اسحب كرت", ACCENT_AMBER);
        btnDrawOrPass.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                onDrawOrPassClicked();
            }
        });
        LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(0, dp(42), 1.2f);
        dLp.rightMargin = dp(6);
        bottomControls.addView(btnDrawOrPass, dLp);

        Button btnNewRound = makeActionButton("جولة جديدة", ACCENT_RED);
        btnNewRound.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startNewRound();
            }
        });
        bottomControls.addView(btnNewRound, new LinearLayout.LayoutParams(0, dp(42), 1f));

        root.addView(bottomControls, botCtrlLp);

        startNewRound();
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
        selectedIndex = -1;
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

        int bestPlayerDouble = highestDouble(playerHand);
        int bestBotDouble = highestDouble(botHand);

        if (bestPlayerDouble > bestBotDouble) {
            playerTurn = true;
            setStatus("دورك للبداية (معك أعلى دبل [" + bestPlayerDouble + "|" + bestPlayerDouble + "])");
        } else if (bestBotDouble > bestPlayerDouble) {
            playerTurn = false;
            setStatus("الروبوت يبدأ (معه أعلى دبل [" + bestBotDouble + "|" + bestBotDouble + "])");
        } else {
            int pMax = highestTileSum(playerHand);
            int bMax = highestTileSum(botHand);
            playerTurn = pMax >= bMax;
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

    private void onTileClicked(int index) {
        if (roundOver || !playerTurn || index < 0 || index >= playerHand.size()) return;

        Tile t = playerHand.get(index);
        if (chain.isEmpty()) {
            playPlayerTile(index, true);
            return;
        }

        boolean canLeft = t.matches(leftEnd);
        boolean canRight = t.matches(rightEnd);

        if (!canLeft && !canRight) {
            Toast.makeText(this, "هذا الكرت لا يطابق أطراف الطاولة (" + leftEnd + " أو " + rightEnd + ")", Toast.LENGTH_SHORT).show();
            return;
        }

        if (canLeft && canRight && leftEnd != rightEnd) {
            selectedIndex = index;
            sideChoiceBar.setVisibility(View.VISIBLE);
            setStatus("الكرت يصلح للطرفين — اختر يسار أو يمين");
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
        if (!placeTileOnBoard(t, onLeft)) return;

        playerHand.remove(index);
        selectedIndex = -1;
        sideChoiceBar.setVisibility(View.GONE);

        if (checkRoundEnd()) return;

        playerTurn = false;
        setStatus("دور الروبوت...");
        refreshUI();
        scheduleBotMove();
    }

    private boolean placeTileOnBoard(Tile t, boolean onLeft) {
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
            setStatus("لا يوجد كروت للسحب — تم تمرير الدور للروبوت");
            playerTurn = false;
            sideChoiceBar.setVisibility(View.GONE);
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
        boolean bestLeft = true;
        int bestScore = Integer.MIN_VALUE;

        for (int i = 0; i < botHand.size(); i++) {
            Tile t = botHand.get(i);
            int basePoints = t.pips() * 2 + (t.isDouble() ? 10 : 0);

            if (chain.isEmpty()) {
                int followSupport = countMatchingInHand(botHand, i, t.a) + countMatchingInHand(botHand, i, t.b);
                int score = basePoints + followSupport * 6;
                if (score > bestScore) {
                    bestScore = score;
                    bestIdx = i;
                    bestLeft = true;
                }
            } else {
                if (t.matches(leftEnd)) {
                    int newLeft = (t.a == leftEnd) ? t.b : t.a;
                    int score = evaluateBotPlacement(botHand, i, t, newLeft, rightEnd, basePoints);
                    if (score > bestScore) {
                        bestScore = score;
                        bestIdx = i;
                        bestLeft = true;
                    }
                }
                if (t.matches(rightEnd)) {
                    int newRight = (t.a == rightEnd) ? t.b : t.a;
                    int score = evaluateBotPlacement(botHand, i, t, leftEnd, newRight, basePoints);
                    if (score > bestScore) {
                        bestScore = score;
                        bestIdx = i;
                        bestLeft = false;
                    }
                }
            }
        }

        if (bestIdx != -1) {
            Tile chosen = botHand.remove(bestIdx);
            placeTileOnBoard(chosen, bestLeft);
            if (checkRoundEnd()) return;

            playerTurn = true;
            setStatus("دورك الآن — الأطراف: [" + leftEnd + "] و [" + rightEnd + "]");
            refreshUI();
            checkBlockedGame();
        } else {
            if (checkBlockedGame()) return;
            playerTurn = true;
            setStatus("الروبوت مرّر الدور — دورك الآن");
            refreshUI();
        }
    }

    // تقييم تكتيكي للروبوت: التخلص من الثقيل + الحفاظ على أرقام يقدر يكمّل بها + الحذر من فتح أرقام عالية
    private int evaluateBotPlacement(List<Tile> hand, int skipIdx, Tile played,
                                     int newLeft, int newRight, int basePoints) {
        int score = basePoints;
        int supportLeft = countMatchingInHand(hand, skipIdx, newLeft);
        int supportRight = countMatchingInHand(hand, skipIdx, newRight);
        score += (supportLeft + supportRight) * 7;

        // مكافأة إضافية إذا تبقى للروبوت كرت واحد أو صفر بعد هذه النقلة
        if (hand.size() - 1 == 0) {
            score += 100;
        } else if (hand.size() - 1 == 1) {
            score += 20;
        }

        // تجنب ترك أرقام عالية مكشوفة إذا لم يكن الروبوت يملك دعماً لها
        if (supportLeft == 0 && newLeft >= 5) score -= 8;
        if (supportRight == 0 && newRight >= 5) score -= 8;

        return score;
    }

    private int countMatchingInHand(List<Tile> hand, int skipIdx, int val) {
        int count = 0;
        for (int i = 0; i < hand.size(); i++) {
            if (i == skipIdx) continue;
            if (hand.get(i).matches(val)) count++;
        }
        return count;
    }

    private boolean hasAnyValidMove(List<Tile> hand) {
        if (chain.isEmpty()) return !hand.isEmpty();
        for (Tile t : hand) {
            if (t.matches(leftEnd) || t.matches(rightEnd)) return true;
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

    private void refreshUI() {
        tvScores.setText("نقاطك: " + playerScore + "   |   نقاط الروبوت: " + botScore);
        tvCounts.setText("كروتك: " + playerHand.size()
                + "  •  كروت الروبوت: " + botHand.size()
                + "  •  كومة السحب: " + boneyard.size());

        if (roundOver) {
            btnDrawOrPass.setText("انتهت الجولة");
            btnDrawOrPass.setEnabled(false);
        } else if (!playerTurn) {
            btnDrawOrPass.setText("انتظر الروبوت...");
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
            boolean playable = playerTurn && !roundOver && (chain.isEmpty() || t.matches(leftEnd) || t.matches(rightEnd));
            boolean isSelected = (idx == selectedIndex);

            DominoTileView tileView = new DominoTileView(this, t.a, t.b, playable, isSelected);
            tileView.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    onTileClicked(idx);
                }
            });

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(50), dp(84));
            if (i > 0) lp.leftMargin = dp(7);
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
        b.setTextSize(13);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setAllCaps(false);
        b.setTextDirection(View.TEXT_DIRECTION_RTL);
        b.setBackground(makeRounded(color, 0xFF94A3B8, 12, 1));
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
            RectF rect = new RectF(3, 3, w - 3, h - 3);

            cardPaint.setColor(playable ? 0xFFF8FAFC : 0xFF94A3B8);
            canvas.drawRoundRect(rect, dp(8), dp(8), cardPaint);

            borderPaint.setStyle(Paint.Style.STROKE);
            if (selected) {
                borderPaint.setColor(0xFF2563EB);
                borderPaint.setStrokeWidth(dp(3));
            } else if (playable) {
                borderPaint.setColor(0xFF16A34A);
                borderPaint.setStrokeWidth(dp(2));
            } else {
                borderPaint.setColor(0xFF475569);
                borderPaint.setStrokeWidth(dp(1));
            }
            canvas.drawRoundRect(rect, dp(8), dp(8), borderPaint);

            pipPaint.setColor(0xFF1E293B);
            pipPaint.setStrokeWidth(dp(2));
            canvas.drawLine(dp(7), h / 2f, w - dp(7), h / 2f, pipPaint);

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

        private float scrollX = 0f;
        private float lastTouchX = 0f;

        BoardCanvas(Activity ctx) {
            super(ctx);
            bgPaint.setColor(TABLE_GREEN);
            borderPaint.setColor(TABLE_BORDER);
            borderPaint.setStyle(Paint.Style.STROKE);
            borderPaint.setStrokeWidth(dp(2));

            tilePaint.setColor(0xFFF8FAFC);
            tileStroke.setColor(0xFF0F172A);
            tileStroke.setStyle(Paint.Style.STROKE);
            tileStroke.setStrokeWidth(dp(2));

            textPaint.setColor(0xFFE2E8F0);
            textPaint.setTextSize(dp(13));
            textPaint.setTextAlign(Paint.Align.CENTER);
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            if (event.getAction() == MotionEvent.ACTION_DOWN) {
                lastTouchX = event.getX();
                return true;
            } else if (event.getAction() == MotionEvent.ACTION_MOVE) {
                float dx = event.getX() - lastTouchX;
                lastTouchX = event.getX();
                scrollX += dx;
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
            canvas.drawRoundRect(tableRect, dp(16), dp(16), bgPaint);
            canvas.drawRoundRect(tableRect, dp(16), dp(16), borderPaint);

            if (chain.isEmpty()) {
                canvas.drawText("الطاولة فارغة — العب أول كرت", w / 2f, h / 2f, textPaint);
                return;
            }

            float unitW = dp(46);
            float unitH = dp(88);
            float gap = dp(5);
            float totalW = 0f;
            for (PlayedTile pt : chain) {
                totalW += (pt.isDouble() ? unitW : unitH) + gap;
            }

            float maxScroll = Math.max(0f, (totalW - w) / 2f + dp(28));
            if (scrollX > maxScroll) scrollX = maxScroll;
            if (scrollX < -maxScroll) scrollX = -maxScroll;

            float startX = (w - totalW) / 2f + scrollX;
            float centerY = h / 2f + dp(6);

            for (int i = 0; i < chain.size(); i++) {
                PlayedTile pt = chain.get(i);
                boolean dbl = pt.isDouble();
                float tw = dbl ? unitW : unitH;
                float th = dbl ? unitH : unitW;
                float top = centerY - th / 2f;

                RectF r = new RectF(startX, top, startX + tw, top + th);
                canvas.drawRoundRect(r, dp(6), dp(6), tilePaint);
                canvas.drawRoundRect(r, dp(6), dp(6), tileStroke);

                pipPaint.setColor(0xFF1E293B);
                pipPaint.setStrokeWidth(dp(1.5f));
                if (dbl) {
                    canvas.drawLine(startX + dp(4), centerY, startX + tw - dp(4), centerY, pipPaint);
                    drawBoardPips(canvas, pt.left, startX, top, tw, th / 2f);
                    drawBoardPips(canvas, pt.right, startX, centerY, tw, th / 2f);
                } else {
                    float midX = startX + tw / 2f;
                    canvas.drawLine(midX, top + dp(4), midX, top + th - dp(4), pipPaint);
                    drawBoardPips(canvas, pt.left, startX, top, tw / 2f, th);
                    drawBoardPips(canvas, pt.right, midX, top, tw / 2f, th);
                }

                startX += tw + gap;
            }

            canvas.drawText("الطرف الأيسر: [" + leftEnd + "]   •   الطرف الأيمن: [" + rightEnd + "] (اسحب الطاولة يمين/يسار)",
                    w / 2f, dp(20), textPaint);
        }

        private void drawBoardPips(Canvas c, int val, float x, float y, float w, float h) {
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

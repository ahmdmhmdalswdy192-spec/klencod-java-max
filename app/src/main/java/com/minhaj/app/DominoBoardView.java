package com.minhaj.app;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import java.util.ArrayList;
import java.util.List;

public class DominoBoardView extends View {

    private static final int ROYAL_DARK = 0xFF030B1C;
    private static final int ROYAL_MID = 0xFF092254;
    private static final int GLASS_BORDER = 0xFF254E9E;
    private static final int GOLD = 0xFFFBBF24;
    private static final int TEXT_BRIGHT = 0xFFF8FAFC;
    private static final int TEXT_SOFT = 0xFF93C5FD;

    private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tilePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tileBorderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint lastTileBorderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dividerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint badgeBgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint badgeRingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private List<DominoGameEngine.PlacedTile> placedTiles = new ArrayList<DominoGameEngine.PlacedTile>();
    private int leftEnd = -1;
    private int rightEnd = -1;
    private int botCardsCount = 7;
    private int playerCardsCount = 7;
    private boolean playerTurn = true;
    private boolean roundOver = false;
    private int lastPlacedIndex = -1;

    private float animProgress = 1f;
    private ValueAnimator placeAnimator;

    private float panX = 0f;
    private float panY = 0f;
    private float lastTouchX = 0f;
    private float lastTouchY = 0f;

    public DominoBoardView(Activity activity) {
        super(activity);

        gridPaint.setColor(0x1693C5FD);
        gridPaint.setStyle(Paint.Style.STROKE);
        gridPaint.setStrokeWidth(dp(1f));

        borderPaint.setColor(GLASS_BORDER);
        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setStrokeWidth(dp(1.6f));

        shadowPaint.setColor(0x66000000);
        tilePaint.setColor(0xFFFDFEFE);

        tileBorderPaint.setColor(0xFF0F172A);
        tileBorderPaint.setStyle(Paint.Style.STROKE);
        tileBorderPaint.setStrokeWidth(dp(1.6f));

        lastTileBorderPaint.setColor(GOLD);
        lastTileBorderPaint.setStyle(Paint.Style.STROKE);
        lastTileBorderPaint.setStrokeWidth(dp(2.5f));

        dividerPaint.setColor(0xFF334155);
        dividerPaint.setStrokeWidth(dp(1.3f));

        badgeRingPaint.setStyle(Paint.Style.STROKE);
        badgeRingPaint.setStrokeWidth(dp(2f));

        textPaint.setTypeface(Typeface.DEFAULT_BOLD);
        textPaint.setTextAlign(Paint.Align.CENTER);
    }

    private float dp(float value) {
        return value * getResources().getDisplayMetrics().density;
    }

    public void updateBoardState(
            List<DominoGameEngine.PlacedTile> tiles,
            int leftEnd,
            int rightEnd,
            int botCardsCount,
            int playerCardsCount,
            boolean playerTurn,
            boolean roundOver,
            int lastPlacedIndex
    ) {
        boolean changedLast = (lastPlacedIndex >= 0 && lastPlacedIndex != this.lastPlacedIndex)
                || (tiles != null && tiles.size() != this.placedTiles.size());

        this.placedTiles = tiles != null ? tiles : new ArrayList<DominoGameEngine.PlacedTile>();
        this.leftEnd = leftEnd;
        this.rightEnd = rightEnd;
        this.botCardsCount = botCardsCount;
        this.playerCardsCount = playerCardsCount;
        this.playerTurn = playerTurn;
        this.roundOver = roundOver;
        this.lastPlacedIndex = lastPlacedIndex;

        if (changedLast && !this.placedTiles.isEmpty()) {
            startDropAnimation();
        } else {
            animProgress = 1f;
            invalidate();
        }
    }

    private void startDropAnimation() {
        if (placeAnimator != null) {
            placeAnimator.cancel();
        }
        animProgress = 0f;
        placeAnimator = ValueAnimator.ofFloat(0f, 1f);
        placeAnimator.setDuration(220);
        placeAnimator.setInterpolator(new DecelerateInterpolator());
        placeAnimator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator animation) {
                animProgress = (Float) animation.getAnimatedValue();
                invalidate();
            }
        });
        placeAnimator.start();
    }

    public void resetCamera() {
        panX = 0f;
        panY = 0f;
        invalidate();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() == MotionEvent.ACTION_DOWN) {
            lastTouchX = event.getX();
            lastTouchY = event.getY();
            return true;
        } else if (event.getAction() == MotionEvent.ACTION_MOVE) {
            panX += (event.getX() - lastTouchX);
            panY += (event.getY() - lastTouchY);
            lastTouchX = event.getX();
            lastTouchY = event.getY();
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

        LinearGradient grad = new LinearGradient(
                0, 0, 0, h,
                new int[]{ROYAL_MID, ROYAL_DARK, 0xFF020712},
                new float[]{0f, 0.62f, 1f},
                Shader.TileMode.CLAMP
        );
        bgPaint.setShader(grad);

        RectF boardRect = new RectF(1, 1, w - 1, h - 1);
        canvas.drawRoundRect(boardRect, dp(11f), dp(11f), bgPaint);

        RadialGradient glow = new RadialGradient(
                w / 2f, h / 2f, Math.max(w, h) * 0.44f,
                new int[]{0x382563EB, 0x00030B1C},
                null,
                Shader.TileMode.CLAMP
        );
        glowPaint.setShader(glow);
        canvas.drawRoundRect(boardRect, dp(11f), dp(11f), glowPaint);

        canvas.drawLine(dp(18f), h / 2f, w - dp(18f), h / 2f, gridPaint);
        canvas.drawRoundRect(boardRect, dp(11f), dp(11f), borderPaint);

        drawPlayerBadge(canvas, w / 2f, dp(17f),
                "BOT (" + botCardsCount + ")", !playerTurn && !roundOver, 0xFF5B21B6);
        drawPlayerBadge(canvas, dp(64f), h - dp(17f),
                "YOU (" + playerCardsCount + ")", playerTurn && !roundOver, 0xFF1E40AF);

        if (placedTiles.isEmpty()) {
            textPaint.setColor(TEXT_SOFT);
            textPaint.setTextSize(dp(12f));
            canvas.drawText("اختر كرتاً لبدء اللعب على الطاولة", w / 2f, h / 2f + dp(4f), textPaint);
            return;
        }

        drawNonOverlappingChain(canvas, w, h);

        textPaint.setColor(TEXT_SOFT);
        textPaint.setTextSize(dp(10f));
        textPaint.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText("الأطراف: [" + leftEnd + "]  ◄──►  [" + rightEnd + "]",
                w - dp(14f), h - dp(13f), textPaint);
        textPaint.setTextAlign(Paint.Align.CENTER);
    }

    private void drawNonOverlappingChain(Canvas canvas, float w, float h) {
        float unitW = dp(24f);
        float unitH = dp(44f);
        float gap = dp(6f);
        float rowStep = dp(54f);

        float leftBound = dp(20f);
        float rightBound = w - dp(20f);

        float curX = w * 0.36f + panX;
        float curY = h / 2f + panY;
        int direction = 1; // 1 = يمين، -1 = يسار
        int countInRow = 0;

        for (int i = 0; i < placedTiles.size(); i++) {
            DominoGameEngine.PlacedTile pt = placedTiles.get(i);
            boolean isDouble = pt.isDouble();
            float tw = isDouble ? unitW : unitH;
            float th = isDouble ? unitH : unitW;

            if (direction == 1) {
                if (countInRow > 0 && curX + tw > rightBound) {
                    curY += rowStep;
                    direction = -1;
                    curX = rightBound - tw;
                    countInRow = 0;
                }
            } else {
                if (countInRow > 0 && curX < leftBound) {
                    curY += rowStep;
                    direction = 1;
                    curX = leftBound;
                    countInRow = 0;
                }
            }

            float drawLeft = curX;
            float drawTop = curY - th / 2f;

            if (i == lastPlacedIndex && animProgress < 1f) {
                float dropOffset = (1f - animProgress) * dp(18f);
                drawTop -= dropOffset;
            }

            drawSingleChainTile(canvas, pt, drawLeft, drawTop, tw, th, isDouble, i == lastPlacedIndex);

            if (direction == 1) {
                curX += tw + gap;
            } else {
                curX -= (tw + gap);
            }
            countInRow++;
        }
    }

    private void drawSingleChainTile(
            Canvas canvas,
            DominoGameEngine.PlacedTile pt,
            float left,
            float top,
            float tw,
            float th,
            boolean isDouble,
            boolean isLast
    ) {
        RectF shadow = new RectF(left + dp(2f), top + dp(3f), left + tw + dp(2f), top + th + dp(3f));
        canvas.drawRoundRect(shadow, dp(4f), dp(4f), shadowPaint);

        RectF rect = new RectF(left, top, left + tw, top + th);
        canvas.drawRoundRect(rect, dp(4f), dp(4f), tilePaint);
        canvas.drawRoundRect(rect, dp(4f), dp(4f), isLast ? lastTileBorderPaint : tileBorderPaint);

        float density = getResources().getDisplayMetrics().density;
        if (isDouble) {
            float midY = top + th / 2f;
            canvas.drawLine(left + dp(3f), midY, left + tw - dp(3f), midY, dividerPaint);
            DominoTileView.drawPipsInBox(canvas, pt.left, left, top, tw, th / 2f, density);
            DominoTileView.drawPipsInBox(canvas, pt.right, left, midY, tw, th / 2f, density);
        } else {
            float midX = left + tw / 2f;
            canvas.drawLine(midX, top + dp(3f), midX, top + th - dp(3f), dividerPaint);
            DominoTileView.drawPipsInBox(canvas, pt.left, left, top, tw / 2f, th, density);
            DominoTileView.drawPipsInBox(canvas, pt.right, midX, top, tw / 2f, th, density);
        }
    }

    private void drawPlayerBadge(Canvas c, float cx, float cy, String label, boolean active, int fillColor) {
        float pw = dp(86f);
        float ph = dp(21f);
        RectF rect = new RectF(cx - pw / 2f, cy - ph / 2f, cx + pw / 2f, cy + ph / 2f);

        badgeBgPaint.setColor(fillColor);
        c.drawRoundRect(rect, dp(10.5f), dp(10.5f), badgeBgPaint);

        badgeRingPaint.setColor(active ? GOLD : 0xFF60A5FA);
        c.drawRoundRect(rect, dp(10.5f), dp(10.5f), badgeRingPaint);

        textPaint.setColor(TEXT_BRIGHT);
        textPaint.setTextSize(dp(9.5f));
        c.drawText(label, cx, cy + dp(3.2f), textPaint);
    }
}

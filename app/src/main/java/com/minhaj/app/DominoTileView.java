package com.minhaj.app;

import android.app.Activity;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

public class DominoTileView extends View {

    private final int topValue;
    private final int bottomValue;
    private final boolean playable;
    private final boolean selected;

    private final Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bodyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint highlightPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dividerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pipPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public DominoTileView(Activity activity, int topValue, int bottomValue, boolean playable, boolean selected) {
        super(activity);
        this.topValue = topValue;
        this.bottomValue = bottomValue;
        this.playable = playable;
        this.selected = selected;

        shadowPaint.setColor(0x77000000);
        highlightPaint.setColor(0x38FFFFFF);
        dividerPaint.setColor(0xFF334155);
        dividerPaint.setStrokeWidth(dp(1.4f));
    }

    private float dp(float value) {
        return value * getResources().getDisplayMetrics().density;
    }

    public static int pipColor(int value) {
        switch (value) {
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
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) return;

        float lift = selected ? -dp(4f) : 0f;

        RectF shadowRect = new RectF(
                dp(3f),
                dp(4f) + Math.max(0f, lift * 0.5f),
                w - dp(1f),
                h - dp(1f)
        );
        canvas.drawRoundRect(shadowRect, dp(6f), dp(6f), shadowPaint);

        RectF tileRect = new RectF(
                dp(2f),
                dp(2f) + lift,
                w - dp(2f),
                h - dp(3f) + lift
        );

        bodyPaint.setColor(playable ? 0xFFFDFEFE : 0xFF94A3B8);
        canvas.drawRoundRect(tileRect, dp(6f), dp(6f), bodyPaint);

        if (playable) {
            RectF gloss = new RectF(
                    tileRect.left + dp(2f),
                    tileRect.top + dp(1.5f),
                    tileRect.right - dp(2f),
                    tileRect.top + tileRect.height() * 0.25f
            );
            canvas.drawRoundRect(gloss, dp(4f), dp(4f), highlightPaint);
        }

        borderPaint.setStyle(Paint.Style.STROKE);
        if (selected) {
            borderPaint.setColor(0xFF38BDF8);
            borderPaint.setStrokeWidth(dp(2.8f));
        } else if (playable) {
            borderPaint.setColor(0xFF22C55E);
            borderPaint.setStrokeWidth(dp(2.2f));
        } else {
            borderPaint.setColor(0xFF475569);
            borderPaint.setStrokeWidth(dp(1f));
        }
        canvas.drawRoundRect(tileRect, dp(6f), dp(6f), borderPaint);

        float midY = tileRect.top + tileRect.height() / 2f;
        canvas.drawLine(tileRect.left + dp(5f), midY, tileRect.right - dp(5f), midY, dividerPaint);

        drawPipsInBox(canvas, topValue, tileRect.left, tileRect.top, tileRect.width(), tileRect.height() / 2f);
        drawPipsInBox(canvas, bottomValue, tileRect.left, midY, tileRect.width(), tileRect.height() / 2f);
    }

    public static void drawPipsInBox(Canvas canvas, int value, float x, float y, float w, float h, float scaleDensity) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.FILL);
        p.setColor(pipColor(value));

        float radius = Math.min(w, h) * 0.105f;
        float cx = x + w / 2f;
        float cy = y + h / 2f;
        float dx = w * 0.25f;
        float dy = h * 0.25f;

        if (value == 1 || value == 3 || value == 5) {
            canvas.drawCircle(cx, cy, radius, p);
        }
        if (value >= 2) {
            canvas.drawCircle(cx - dx, cy - dy, radius, p);
            canvas.drawCircle(cx + dx, cy + dy, radius, p);
        }
        if (value >= 4) {
            canvas.drawCircle(cx + dx, cy - dy, radius, p);
            canvas.drawCircle(cx - dx, cy + dy, radius, p);
        }
        if (value == 6) {
            canvas.drawCircle(cx - dx, cy, radius, p);
            canvas.drawCircle(cx + dx, cy, radius, p);
        }
    }

    private void drawPipsInBox(Canvas canvas, int value, float x, float y, float w, float h) {
        drawPipsInBox(canvas, value, x, y, w, h, getResources().getDisplayMetrics().density);
    }
}

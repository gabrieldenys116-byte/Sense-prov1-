package com.sensi.gamespace;

import android.content.Context;
import android.graphics.*;
import android.view.View;

/** Indicador circular. Valor -1 = indisponível. */
final class GaugeView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF oval = new RectF();
    private final String label;
    private int value = -1;

    GaugeView(Context c, String label) { super(c); this.label = label; }

    void set(int v) { value = v; invalidate(); }

    @Override protected void onDraw(Canvas c) {
        float size = Math.min(getWidth(), getHeight()), stroke = size * .09f;
        float l = (getWidth() - size) / 2 + stroke, t = (getHeight() - size) / 2 + stroke;
        oval.set(l, t, l + size - 2 * stroke, t + size - 2 * stroke);
        paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(stroke); paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setColor(0xFF33080F); c.drawArc(oval, 135, 270, false, paint);
        if (value >= 0) { paint.setColor(Ui.RED); c.drawArc(oval, 135, 270 * Math.min(100, value) / 100f, false, paint); }
        paint.setStyle(Paint.Style.FILL); paint.setColor(Color.WHITE); paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(size * .22f);
        c.drawText(value < 0 ? "N/D" : value + "%", oval.centerX(), oval.centerY() + size * .04f, paint);
        paint.setTextSize(size * .12f);
        c.drawText(label, oval.centerX(), oval.centerY() + size * .24f, paint);
    }
}

package app.authnix.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import app.authnix.R;

/**
 * Custom Canvas circular countdown ring with smooth color transition during the final 5 seconds.
 */
public class CountdownRingView extends View {
    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint progressPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF arcBounds = new RectF();

    private float progress = 1.0f;
    private int remainingSeconds = 30;
    private int normalColor;
    private int amberColor;
    private int redColor;
    private float strokeWidth;

    public CountdownRingView(Context context) {
        super(context);
        init(context);
    }

    public CountdownRingView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public CountdownRingView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        float density = context.getResources().getDisplayMetrics().density;
        strokeWidth = 3.2f * density;

        normalColor = ContextCompat.getColor(context, R.color.authnix_teal);
        amberColor = ContextCompat.getColor(context, R.color.authnix_warning_amber);
        redColor = ContextCompat.getColor(context, R.color.authnix_warning_red);

        trackPaint.setStyle(Paint.Style.STROKE);
        trackPaint.setStrokeWidth(strokeWidth);
        trackPaint.setColor(ContextCompat.getColor(context, R.color.authnix_ring_track));

        progressPaint.setStyle(Paint.Style.STROKE);
        progressPaint.setStrokeWidth(strokeWidth);
        progressPaint.setStrokeCap(Paint.Cap.ROUND);
        progressPaint.setColor(normalColor);

        textPaint.setColor(ContextCompat.getColor(context, R.color.authnix_text_secondary));
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTextSize(11f * context.getResources().getDisplayMetrics().scaledDensity);
        textPaint.setFakeBoldText(true);
    }

    public void setProgress(float progress, int remainingSeconds) {
        this.progress = Math.max(0f, Math.min(1f, progress));
        this.remainingSeconds = Math.max(0, remainingSeconds);
        if (this.remainingSeconds <= 3) {
            progressPaint.setColor(redColor);
            textPaint.setColor(redColor);
        } else if (this.remainingSeconds <= 5) {
            progressPaint.setColor(amberColor);
            textPaint.setColor(amberColor);
        } else {
            progressPaint.setColor(normalColor);
            textPaint.setColor(ContextCompat.getColor(getContext(), R.color.authnix_text_secondary));
        }
        invalidate();
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        float half = strokeWidth / 2f + 2f;
        arcBounds.set(half, half, getWidth() - half, getHeight() - half);

        canvas.drawOval(arcBounds, trackPaint);
        float sweepAngle = -360f * progress;
        canvas.drawArc(arcBounds, -90f, sweepAngle, false, progressPaint);

        String label = String.valueOf(remainingSeconds);
        float y = getHeight() / 2f - ((textPaint.descent() + textPaint.ascent()) / 2f);
        canvas.drawText(label, getWidth() / 2f, y, textPaint);
    }
}

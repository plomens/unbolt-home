/*
 * SPDX-License-Identifier: GPL-3.0-or-later
 * Copyright 2026, Unbolt Inc.
 *
 * Licensed under the GPL-3.0-or-later
 */

package com.unbolt.home.splash;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;

/**
 * The startup lockup, ported from PolyQon's splash so the two apps open the
 * same way: a dark gradient, a slow accent bloom, the name rising with a short
 * accent rule, the volume line, and a thin progress bar that fills and fades.
 *
 * <p>The text is Unbolt Home's, not PolyQon's — same timeline, own title.
 * Shown once per process, on a cold launch only, and any tap skips it. It never
 * touches the workspace: it is an overlay that removes itself.
 */
public final class UnboltSplash {

    private static boolean sShown = false;

    private static final int BG = 0xFF0A0C14;
    private static final int BG_ALT = 0xFF0D1326;
    private static final int ACCENT = 0xFF6F8CFF;
    private static final int ACCENT_2 = 0xFFB083FF;
    private static final int TEXT = 0xFFEAF0FF;
    private static final int DIM = 0xFF9AA7C7;

    private static final long IN_MS = 1240L;
    private static final long OUT_MS = 320L;

    private UnboltSplash() {
    }

    /** Adds the splash once per process; safe to call from any activity. */
    public static void showOnce(Activity activity) {
        if (activity == null || sShown || activity.isFinishing()) return;
        sShown = true;
        // Attach to the decor, not android.R.id.content: the launcher draws its
        // workspace above the content frame, so a child of content is never seen
        // (verified on the Fold 6, 2026-11-19).
        android.view.View decor = activity.getWindow().getDecorView();
        if (!(decor instanceof ViewGroup)) return;
        ViewGroup root = (ViewGroup) decor;
        final SplashView view = new SplashView(activity);
        root.addView(view, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        // The timeline starts on the first draw, not on resume: a cold launcher
        // can take longer than the whole animation to produce its first frame,
        // which made the splash invisible (verified, 2026-11-19).
    }

    private static final class SplashView extends View {

        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private final float density;
        private float t = 0f;      // 0..1 timeline
        private float alpha = 1f;  // fade-out
        private boolean finished = false;
        private ValueAnimator animator;
        private ValueAnimator fade;

        SplashView(Activity activity) {
            super(activity);
            density = getResources().getDisplayMetrics().density;
            setClickable(true);
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            postDelayed(this::start, 32);
        }

        void start() {
            if (animator != null) return;
            animator = ValueAnimator.ofFloat(0f, 1f);
            animator.setDuration(IN_MS);
            animator.setInterpolator(new LinearInterpolator());
            animator.addUpdateListener(a -> {
                t = (float) a.getAnimatedValue();
                invalidate();
                if (t >= 1f) fadeOut();
            });
            animator.start();
        }

        private void fadeOut() {
            if (fade != null) return;
            fade = ValueAnimator.ofFloat(1f, 0f);
            fade.setDuration(OUT_MS);
            fade.setInterpolator(new DecelerateInterpolator());
            fade.addUpdateListener(a -> {
                alpha = (float) a.getAnimatedValue();
                invalidate();
                if (alpha <= 0f) remove();
            });
            fade.start();
        }

        private void remove() {
            if (finished) return;
            finished = true;
            if (animator != null) animator.cancel();
            if (fade != null) fade.cancel();
            ViewGroup parent = (ViewGroup) getParent();
            if (parent != null) parent.removeView(this);
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                fadeOut();
                return true;
            }
            return true;
        }

        /** Ease-out used by the PolyQon timeline (cubic-bezier(.33,1,.68,1)). */
        private static float easeOut(float x) {
            float p = 1f - x;
            return 1f - p * p * p;
        }

        private static float seg(float t, float from, float to) {
            if (t <= from) return 0f;
            if (t >= to) return 1f;
            return (t - from) / (to - from);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            int w = getWidth();
            int h = getHeight();
            if (w == 0 || h == 0) return;

            paint.setAlpha((int) (255 * alpha));

            // Background: the same three-stop vertical gradient as the WebView.
            paint.setShader(new LinearGradient(0, 0, 0, h,
                    new int[]{blend(BG, ACCENT, 0.08f), BG_ALT, blend(BG, ACCENT_2, 0.06f)},
                    new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
            canvas.drawRect(0, 0, w, h, paint);
            paint.setShader(null);

            // Bloom: grows and fades in over the first 900 ms.
            float bloom = easeOut(seg(t, 0.048f, 0.77f));
            float radius = Math.min(w, h) * 0.39f * (0.84f + 0.16f * bloom);
            int halo = Color.argb((int) (90 * bloom * alpha), Color.red(ACCENT),
                    Color.green(ACCENT), Color.blue(ACCENT));
            paint.setShader(new RadialGradient(w / 2f, h / 2f, radius,
                    new int[]{halo, Color.argb((int) (44 * bloom * alpha), 176, 131, 255), Color.TRANSPARENT},
                    new float[]{0f, 0.48f, 0.68f}, Shader.TileMode.CLAMP));
            canvas.drawCircle(w / 2f, h / 2f, radius, paint);
            paint.setShader(null);

            // Lockup: name, rule, volume — rising as they fade in.
            float nameP = easeOut(seg(t, 0.11f, 0.48f));
            float ruleP = easeOut(seg(t, 0.19f, 0.43f));
            float volP = easeOut(seg(t, 0.22f, 0.56f));
            float progressP = easeOut(seg(t, 0.30f, 0.82f));

            float centerY = h / 2f;
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTypeface(android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD));
            paint.setTextSize(34f * density);
            paint.setLetterSpacing(0.04f);
            paint.setColor(TEXT);
            paint.setAlpha((int) (255 * nameP * alpha));
            canvas.drawText("Unbolt Home", w / 2f, centerY - 18f * density + (1f - nameP) * 14f * density, paint);

            // The accent rule under the name grows from 0 to 44 dp.
            paint.setAlpha((int) (255 * ruleP * alpha));
            paint.setColor(ACCENT);
            float ruleW = 44f * density * ruleP;
            rect.set(w / 2f - ruleW / 2f, centerY + 1f * density,
                    w / 2f + ruleW / 2f, centerY + 3f * density);
            canvas.drawRoundRect(rect, density, density, paint);

            // Volume line.
            paint.setTypeface(android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.NORMAL));
            paint.setTextSize(10f * density);
            paint.setLetterSpacing(0.32f);
            paint.setColor(DIM);
            paint.setAlpha((int) (255 * volP * alpha));
            canvas.drawText("UNBOLT VOL.5", w / 2f, centerY + 24f * density + (1f - volP) * 10f * density, paint);

            // Progress: a faint track, then the accent fill.
            float barW = Math.min(220f * density, w * 0.62f);
            float barY = centerY + 84f * density;
            paint.setAlpha((int) (140 * volP * alpha));
            paint.setColor(0x33FFFFFF);
            rect.set(w / 2f - barW / 2f, barY, w / 2f + barW / 2f, barY + 2f * density);
            canvas.drawRoundRect(rect, density, density, paint);

            paint.setAlpha((int) (255 * alpha * (1f - seg(t, 0.84f, 1f))));
            paint.setShader(new LinearGradient(w / 2f - barW / 2f, 0, w / 2f + barW / 2f, 0,
                    new int[]{ACCENT, ACCENT_2}, null, Shader.TileMode.CLAMP));
            rect.set(w / 2f - barW / 2f, barY,
                    w / 2f - barW / 2f + barW * progressP, barY + 2f * density);
            canvas.drawRoundRect(rect, density, density, paint);
            paint.setShader(null);
        }

        private static int blend(int from, int to, float amount) {
            return Color.rgb(
                    (int) (Color.red(from) + (Color.red(to) - Color.red(from)) * amount),
                    (int) (Color.green(from) + (Color.green(to) - Color.green(from)) * amount),
                    (int) (Color.blue(from) + (Color.blue(to) - Color.blue(from)) * amount));
        }
    }
}

package com.an.music.ui;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.Dialog;
import android.content.DialogInterface;
import android.graphics.RenderEffect;
import android.graphics.Shader;
import android.os.Build;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.ImageView;

/**
 * Helper animasi & material Liquid Glass ala iOS (ringan, hardware-accelerated,
 * kompatibel API 21–37 dengan RenderEffect blur asli pada Android 12+).
 */
public final class GlassMotion {
    private static final OvershootInterpolator SPRING_BACK = new OvershootInterpolator(2.1f);
    private static final OvershootInterpolator GENTLE_SPRING = new OvershootInterpolator(1.25f);
    private static final DecelerateInterpolator EASE_OUT = new DecelerateInterpolator(2.0f);

    private GlassMotion() {}

    /**
     * Efek tekan pegas (spring tactile) ala iOS tanpa memblokir OnClickListener.
     */
    public static void applyPressSpring(View view) {
        if (view == null) return;
        view.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                int action = event.getActionMasked();
                if (action == MotionEvent.ACTION_DOWN) {
                    v.animate().cancel();
                    v.animate()
                            .scaleX(0.945f)
                            .scaleY(0.945f)
                            .alpha(0.90f)
                            .setDuration(90)
                            .setInterpolator(EASE_OUT)
                            .start();
                } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                    v.animate().cancel();
                    v.animate()
                            .scaleX(1f)
                            .scaleY(1f)
                            .alpha(1f)
                            .setDuration(260)
                            .setInterpolator(SPRING_BACK)
                            .start();
                }
                return false;
            }
        });
    }

    /**
     * Kilau refraksi diagonal halus (ambient specular sheen sweep) pada kartu kaca.
     */
    public static void startSheenSweep(final View sheenView, final long durationMs, final long repeatDelayMs) {
        if (sheenView == null) return;
        sheenView.post(new Runnable() {
            @Override
            public void run() {
                final View parent = (View) sheenView.getParent();
                if (parent == null || parent.getWidth() <= 0) return;
                final float travel = parent.getWidth() * 1.4f;
                sheenView.setTranslationX(-travel);
                sheenView.setAlpha(0.85f);

                final ObjectAnimator anim = ObjectAnimator.ofFloat(sheenView, "translationX", -travel, travel);
                anim.setDuration(durationMs);
                anim.setInterpolator(new LinearInterpolator());
                anim.setRepeatCount(ValueAnimator.INFINITE);
                anim.setRepeatMode(ValueAnimator.RESTART);
                anim.setStartDelay(repeatDelayMs);

                sheenView.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
                    @Override public void onViewAttachedToWindow(View v) {}
                    @Override
                    public void onViewDetachedFromWindow(View v) {
                        anim.cancel();
                    }
                });
                anim.start();
            }
        });
    }

    /**
     * Cover art "bernapas" ala Apple Music: membesar saat Play, mengecil lembut saat Pause.
     */
    public static void animateCoverArtPlayState(View coverArt, boolean isPlaying) {
        if (coverArt == null) return;
        float target = isPlaying ? 1.0f : 0.90f;
        if (Math.abs(coverArt.getScaleX() - target) < 0.005f) return;
        coverArt.animate().cancel();
        coverArt.animate()
                .scaleX(target)
                .scaleY(target)
                .setDuration(420)
                .setInterpolator(GENTLE_SPRING)
                .start();
    }

    /**
     * Pop lembut pada ikon/label tab saat dipilih.
     */
    public static void popTab(View target) {
        if (target == null) return;
        target.animate().cancel();
        target.setScaleX(0.88f);
        target.setScaleY(0.88f);
        target.animate()
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(280)
                .setInterpolator(SPRING_BACK)
                .start();
    }

    /**
     * Crossfade + subtle zoom ala carousel iOS saat slide Hero berganti.
     */
    public static void animateHeroTransition(final ImageView heroImg, final View textGroup, final Runnable swapContent) {
        if (heroImg == null || textGroup == null) {
            if (swapContent != null) swapContent.run();
            return;
        }
        heroImg.animate().cancel();
        textGroup.animate().cancel();
        textGroup.animate().alpha(0f).translationY(8f).setDuration(110).start();
        heroImg.animate()
                .alpha(0.35f)
                .scaleX(1.04f)
                .scaleY(1.04f)
                .setDuration(140)
                .setListener(new AnimatorListenerAdapter() {
                    @Override
                    public void onAnimationEnd(Animator animation) {
                        heroImg.animate().setListener(null);
                        if (swapContent != null) swapContent.run();
                        heroImg.animate()
                                .alpha(1f)
                                .scaleX(1f)
                                .scaleY(1f)
                                .setDuration(300)
                                .setInterpolator(EASE_OUT)
                                .start();
                        textGroup.setTranslationY(-6f);
                        textGroup.animate()
                                .alpha(1f)
                                .translationY(0f)
                                .setDuration(260)
                                .setInterpolator(EASE_OUT)
                                .start();
                    }
                })
                .start();
    }

    /**
     * Animasi muncul Liquid Glass untuk Bottom Sheet (Lyrics, EQ, Queue)
     * plus RenderEffect backdrop blur asli pada Android 12+ (API 31+).
     */
    public static void attachGlassBottomSheet(final Activity activity, final Dialog dialog, final View sheetRoot, final DialogInterface.OnDismissListener extraDismiss) {
        final View bgContent = activity != null ? activity.findViewById(android.R.id.content) : null;
        if (sheetRoot != null) {
            float density = activity != null ? activity.getResources().getDisplayMetrics().density : 2f;
            sheetRoot.setTranslationY(85f * density);
            sheetRoot.setScaleX(0.965f);
            sheetRoot.setScaleY(0.965f);
            sheetRoot.setAlpha(0f);
            sheetRoot.post(new Runnable() {
                @Override
                public void run() {
                    sheetRoot.animate()
                            .translationY(0f)
                            .scaleX(1f)
                            .scaleY(1f)
                            .alpha(1f)
                            .setDuration(320)
                            .setInterpolator(GENTLE_SPRING)
                            .start();
                }
            });
        }

        if (Build.VERSION.SDK_INT >= 31 && bgContent != null) {
            try {
                bgContent.setRenderEffect(RenderEffect.createBlurEffect(18f, 18f, Shader.TileMode.CLAMP));
            } catch (Throwable ignored) {}
        }

        dialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(DialogInterface d) {
                if (Build.VERSION.SDK_INT >= 31 && bgContent != null) {
                    try {
                        bgContent.setRenderEffect(null);
                    } catch (Throwable ignored) {}
                }
                if (extraDismiss != null) extraDismiss.onDismiss(d);
            }
        });
    }

    /**
     * Munculnya Mini Player dengan efek melayang halus.
     */
    public static void animateMiniPlayerAppear(View root) {
        if (root == null || root.getVisibility() == View.VISIBLE) return;
        float d = root.getResources().getDisplayMetrics().density;
        root.setVisibility(View.VISIBLE);
        root.setTranslationY(24f * d);
        root.setAlpha(0f);
        root.animate()
                .translationY(0f)
                .alpha(1f)
                .setDuration(280)
                .setInterpolator(GENTLE_SPRING)
                .start();
    }
}

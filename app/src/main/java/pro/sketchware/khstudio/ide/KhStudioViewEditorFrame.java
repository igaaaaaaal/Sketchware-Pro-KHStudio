package pro.sketchware.khstudio.ide;

import android.graphics.Outline;
import android.view.ViewOutlineProvider;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

public final class KhStudioViewEditorFrame {

    private static final String TAG_BACKDROP = "khs_ve_backdrop";
    private static final String TAG_OVERLAY = "khs_ve_overlay";

    private KhStudioViewEditorFrame() {}

    public static void attach(
            FrameLayout shape,
            LinearLayout aa,
            LinearLayout bgStatus,
            LinearLayout toolbar,
            View viewPane,
            int displayWidth,
            int displayHeight,
            String scId,
            float dip
    ) {
        if (shape == null) return;
        Context ctx = shape.getContext();
        String resolvedScId = resolveScId(ctx, scId);
        String frame = KhStudioNewProjectHelper.getDeviceFrame(ctx, resolvedScId);

        // Hilangkan white slab besar milik aa supaya hanya area layar HP yang putih
        if (aa != null) {
            aa.setBackground(null);
            aa.setElevation(0f);
            aa.setVisibility(View.INVISIBLE);
        }

        // Hapus overlay lama jika attach dipanggil ulang
        View oldBack = shape.findViewWithTag(TAG_BACKDROP);
        if (oldBack != null) shape.removeView(oldBack);
        View oldTop = shape.findViewWithTag(TAG_OVERLAY);
        if (oldTop != null) shape.removeView(oldTop);

        ScreenBackdropView backdrop = new ScreenBackdropView(ctx, dip);
        backdrop.setTag(TAG_BACKDROP);
        shape.addView(backdrop, 0, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        ChassisOverlayView overlay = new ChassisOverlayView(ctx, resolvedScId, frame, dip);
        overlay.setTag(TAG_OVERLAY);
        overlay.setElevation(dip * 12f);
        shape.addView(overlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Sinkronisasi awal setelah layout terukur
        shape.post(() -> sync(shape, aa, bgStatus, toolbar, viewPane, displayWidth, displayHeight,
                (int) (dip * 25f), (int) (dip * 48f)));
    }

    public static void sync(
            FrameLayout shape,
            LinearLayout aa,
            LinearLayout bgStatus,
            LinearLayout toolbar,
            View viewPane,
            int displayWidth,
            int displayHeight,
            int statusBarHeight,
            int toolBarHeight
    ) {
        if (shape == null || viewPane == null) return;
        View backView = shape.findViewWithTag(TAG_BACKDROP);
        View topView = shape.findViewWithTag(TAG_OVERLAY);
        if (!(backView instanceof ScreenBackdropView) || !(topView instanceof ChassisOverlayView)) {
            return;
        }

        int stageW = shape.getWidth();
        int stageH = shape.getHeight();
        if (stageW <= 0 || stageH <= 0 || displayWidth <= 0) return;

        ScreenBackdropView backdrop = (ScreenBackdropView) backView;
        ChassisOverlayView overlay = (ChassisOverlayView) topView;
        String latestFrame = KhStudioNewProjectHelper.getDeviceFrame(overlay.getContext(), overlay.scId);
        if (!latestFrame.equals(overlay.frame)) {
            overlay.applyFrame(overlay.getContext(), latestFrame);
        }
        float dip = overlay.dip;
        String frame = overlay.frame;

        float bezel;
        float innerR;
        float outerR;
        float topExtra;
        float bottomExtra;
        float btnReserve;

        if ("Bezel Dark".equals(frame)) {
            bezel = 6f * dip;
            topExtra = 8f * dip;
            bottomExtra = 6f * dip;
            innerR = 16f * dip;
            outerR = 22f * dip;
            btnReserve = 3.5f * dip;
        } else if ("Punch-Hole".equals(frame) || "Dynamic Island".equals(frame)) {
            bezel = 4f * dip;
            topExtra = 0f;
            bottomExtra = 0f;
            innerR = 18f * dip;
            outerR = 22f * dip;
            btnReserve = 3.5f * dip;
        } else {
            bezel = 2f * dip;
            topExtra = 0f;
            bottomExtra = 0f;
            innerR = 14f * dip;
            outerR = 16f * dip;
            btnReserve = 0f;
        }

        float stagePadH = 8f * dip;
        float stagePadV = 8f * dip;

        boolean showStatus = bgStatus != null && bgStatus.getVisibility() == View.VISIBLE;
        boolean showToolbar = toolbar != null && toolbar.getVisibility() == View.VISIBLE;
        int sh = showStatus ? Math.max(1, statusBarHeight) : 0;
        int th = showToolbar ? Math.max(1, toolBarHeight) : 0;
        int ph = viewPane.getLayoutParams() != null ? viewPane.getLayoutParams().height : 0;
        if (ph <= 0) {
            ph = Math.max(1, displayHeight - sh - th);
        }
        int totalH = sh + th + ph;
        if (totalH <= 0) return;

        float availW = stageW - 2f * stagePadH - 2f * bezel - btnReserve;
        float availH = stageH - 2f * stagePadV - 2f * bezel - topExtra - bottomExtra;
        if (availW <= 20f || availH <= 20f) return;

        float scale = Math.min(availW / (float) displayWidth, availH / (float) totalH);
        float drawW = displayWidth * scale;
        float drawH = totalH * scale;

        float screenLeft = stagePadH + bezel + (availW - drawW) / 2f;
        float screenTop = stagePadV + bezel + topExtra + (availH - drawH) / 2f;
        float screenRight = screenLeft + drawW;
        float screenBottom = screenTop + drawH;

        // Clamp radius agar selalu proporsional terhadap layar mini
        float maxR = Math.min(drawW, drawH) * 0.14f;
        float clampedInnerR = Math.min(innerR, maxR);
        float clampedOuterR = clampedInnerR + bezel;

        float curY = screenTop;
        if (showStatus) {
            placeBand(bgStatus, screenLeft, curY, scale);
            clipBand(bgStatus, 0f, drawW, drawH, clampedInnerR, scale);
            curY += sh * scale;
        }
        if (showToolbar) {
            placeBand(toolbar, screenLeft, curY, scale);
            clipBand(toolbar, curY - screenTop, drawW, drawH, clampedInnerR, scale);
            curY += th * scale;
        }
        placeBand(viewPane, screenLeft, curY, scale);
        clipBand(viewPane, curY - screenTop, drawW, drawH, clampedInnerR, scale);

        // Pastikan aa tidak muncul sebagai kotak putih nyasar
        if (aa != null) {
            aa.setBackground(null);
            aa.setElevation(0f);
            aa.setVisibility(View.INVISIBLE);
        }

        backdrop.update(screenLeft, screenTop, screenRight, screenBottom, clampedInnerR);

        float outerL = screenLeft - bezel;
        float outerT = screenTop - bezel - topExtra;
        float outerRCoord = screenRight + bezel;
        float outerB = screenBottom + bezel + bottomExtra;
        float statusVisualH = showStatus ? (sh * scale) : 0f;

        overlay.update(
                outerL, outerT, outerRCoord, outerB,
                screenLeft, screenTop, screenRight, screenBottom,
                clampedOuterR, clampedInnerR,
                statusVisualH, topExtra + bezel
        );
        overlay.bringToFront();
    }

    private static String resolveScId(Context ctx, String scId) {
        if (scId != null && !scId.trim().isEmpty() && !"default".equals(scId.trim())) {
            return scId.trim();
        }
        Context cur = ctx;
        while (cur instanceof android.content.ContextWrapper) {
            if (cur instanceof android.app.Activity) {
                android.content.Intent intent = ((android.app.Activity) cur).getIntent();
                if (intent != null) {
                    String extra = intent.getStringExtra("sc_id");
                    if (extra != null && !extra.trim().isEmpty()) {
                        return extra.trim();
                    }
                }
                break;
            }
            Context base = ((android.content.ContextWrapper) cur).getBaseContext();
            if (base == null || base == cur) break;
            cur = base;
        }
        return "default";
    }

    private static void placeBand(View v, float x, float y, float scale) {
        v.setPivotX(0f);
        v.setPivotY(0f);
        v.setScaleX(scale);
        v.setScaleY(scale);
        v.setX(x);
        v.setY(y);
    }

    private static final class ScreenBackdropView extends View {
        private final RectF screenRect = new RectF();
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float dip;
        private float radius;
        private boolean ready = false;

        ScreenBackdropView(Context ctx, float dip) {
            super(ctx);
            this.dip = dip;
            setClickable(false);
            setFocusable(false);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            fillPaint.setColor(Color.WHITE);
            fillPaint.setStyle(Paint.Style.FILL);
            shadowPaint.setColor(0x2A000000);
            shadowPaint.setStyle(Paint.Style.FILL);
        }

        void update(float l, float t, float r, float b, float radius) {
            this.screenRect.set(l, t, r, b);
            this.radius = radius;
            this.ready = true;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            if (!ready) return;
            // Subtle drop shadow under device
            RectF sh = new RectF(screenRect);
            sh.inset(-2f * dip, -2f * dip);
            sh.offset(0f, 3f * dip);
            canvas.drawRoundRect(sh, radius + 2f * dip, radius + 2f * dip, shadowPaint);
            canvas.drawRoundRect(screenRect, radius, radius, fillPaint);
        }
    }

    private static final class ChassisOverlayView extends View {
        final String scId;
        String frame;
        final float dip;

        private final RectF outerRect = new RectF();
        private final RectF screenRect = new RectF();
        private final RectF auxRect = new RectF();
        private final Path bezelMask = new Path();

        private final Paint chassisPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint rimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint cutoutPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint lensPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint btnPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint gesturePaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        private float outerRadius;
        private float innerRadius;
        private float statusVisualH;
        private float topBezelTotal;
        private boolean ready = false;

        ChassisOverlayView(Context ctx, String scId, String frame, float dip) {
            super(ctx);
            this.scId = scId;
            this.dip = dip;
            setClickable(false);
            setFocusable(false);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);

            chassisPaint.setStyle(Paint.Style.FILL);
            rimPaint.setStyle(Paint.Style.STROKE);
            rimPaint.setStrokeWidth(Math.max(1f, 1.2f * dip));
            cutoutPaint.setColor(0xFF020617);
            cutoutPaint.setStyle(Paint.Style.FILL);
            lensPaint.setColor(0xFF334155);
            lensPaint.setStyle(Paint.Style.FILL);
            btnPaint.setStyle(Paint.Style.FILL);
            gesturePaint.setColor(0x6664748B);
            gesturePaint.setStyle(Paint.Style.FILL);
            bezelMask.setFillType(Path.FillType.EVEN_ODD);

            applyFrame(ctx, frame);
        }

        void applyFrame(Context ctx, String newFrame) {
            this.frame = newFrame == null ? KhStudioNewProjectHelper.DEVICE_FRAMES[0] : newFrame;
            boolean dark = KhStudioTheme.isDark(ctx);
            boolean isClean = "Clean".equals(this.frame);
            boolean isBezelDark = "Bezel Dark".equals(this.frame);

            int bodyColor = isBezelDark ? 0xFF0F172A
                    : isClean ? (dark ? 0xFF1E293B : 0xFFCBD5E1)
                    : 0xFF111827;
            int rimColor = isBezelDark ? 0xFF475569
                    : isClean ? (dark ? 0xFF475569 : 0xFF94A3B8)
                    : 0xFF3B4C66;

            chassisPaint.setColor(bodyColor);
            rimPaint.setColor(rimColor);
            btnPaint.setColor(rimColor);
            invalidate();
        }

        void update(
                float oL, float oT, float oR, float oB,
                float sL, float sT, float sR, float sB,
                float oRad, float iRad,
                float statusH, float topBezel
        ) {
            outerRect.set(oL, oT, oR, oB);
            screenRect.set(sL, sT, sR, sB);
            outerRadius = oRad;
            innerRadius = iRad;
            statusVisualH = statusH;
            topBezelTotal = topBezel;
            ready = true;

            bezelMask.reset();
            bezelMask.addRoundRect(outerRect, outerRadius, outerRadius, Path.Direction.CW);
            bezelMask.addRoundRect(screenRect, innerRadius, innerRadius, Path.Direction.CW);
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            if (!ready) return;

            // 1. Hardware bezel mask (EVEN_ODD clips square screen corners cleanly!)
            canvas.drawPath(bezelMask, chassisPaint);
            canvas.drawRoundRect(outerRect, outerRadius, outerRadius, rimPaint);

            float cx = screenRect.centerX();
            float drawW = screenRect.width();

            // 2. Side buttons (volume + power) on right edge
            if (!"Clean".equals(frame)) {
                float bw = 2.6f * dip;
                float bx = outerRect.right - 0.5f * dip;
                float volTop = outerRect.top + outerRect.height() * 0.21f;
                auxRect.set(bx, volTop, bx + bw, volTop + 28f * dip);
                canvas.drawRoundRect(auxRect, 1.5f * dip, 1.5f * dip, btnPaint);

                float powTop = volTop + 36f * dip;
                auxRect.set(bx, powTop, bx + bw, powTop + 17f * dip);
                canvas.drawRoundRect(auxRect, 1.5f * dip, 1.5f * dip, btnPaint);
            }

            // 3. Earpiece or Camera Cutout
            if ("Bezel Dark".equals(frame)) {
                float ew = Math.min(34f * dip, drawW * 0.2f);
                float eh = 3f * dip;
                float ey = outerRect.top + (topBezelTotal - eh) / 2f;
                auxRect.set(cx - ew / 2f, ey, cx + ew / 2f, ey + eh);
                canvas.drawRoundRect(auxRect, eh / 2f, eh / 2f, lensPaint);
            } else if ("Punch-Hole".equals(frame)) {
                float r = Math.min(4.2f * dip, statusVisualH > 0 ? statusVisualH * 0.36f : 4.2f * dip);
                float cy = statusVisualH > 0
                        ? screenRect.top + statusVisualH / 2f
                        : screenRect.top + 8f * dip;
                canvas.drawCircle(cx, cy, r, cutoutPaint);
                canvas.drawCircle(cx, cy, r * 0.38f, lensPaint);
            } else if ("Dynamic Island".equals(frame)) {
                float pw = Math.min(46f * dip, drawW * 0.27f);
                float ph = statusVisualH > 0
                        ? Math.min(10f * dip, Math.max(7f * dip, statusVisualH * 0.68f))
                        : 9.5f * dip;
                float py = statusVisualH > 0
                        ? screenRect.top + (statusVisualH - ph) / 2f
                        : screenRect.top + 4f * dip;
                auxRect.set(cx - pw / 2f, py, cx + pw / 2f, py + ph);
                canvas.drawRoundRect(auxRect, ph / 2f, ph / 2f, cutoutPaint);
                // Tiny lens dot on right inside pill
                canvas.drawCircle(auxRect.right - ph * 0.55f, auxRect.centerY(), ph * 0.22f, lensPaint);
            }

            // 4. Subtle gesture indicator pill at bottom inside screen
            float gw = Math.min(48f * dip, drawW * 0.28f);
            float gh = 2.5f * dip;
            float gy = screenRect.bottom - 5.5f * dip;
            auxRect.set(cx - gw / 2f, gy, cx + gw / 2f, gy + gh);
            canvas.drawRoundRect(auxRect, gh / 2f, gh / 2f, gesturePaint);
        }
    }

    private static void clipBand(
            View view,
            float offsetTopScreen,
            float drawWScreen,
            float drawHScreen,
            float radiusScreen,
            float fallbackScale
    ) {
        if (view == null) return;
        ViewOutlineProvider current = view.getOutlineProvider();
        ScreenBandOutlineProvider provider;
        if (current instanceof ScreenBandOutlineProvider) {
            provider = (ScreenBandOutlineProvider) current;
        } else {
            provider = new ScreenBandOutlineProvider();
            view.setOutlineProvider(provider);
        }
        provider.update(offsetTopScreen, drawWScreen, drawHScreen, radiusScreen, fallbackScale);
        view.setClipToOutline(true);
        view.invalidateOutline();
    }

    private static final class ScreenBandOutlineProvider extends ViewOutlineProvider {
        private float offsetTopScreen;
        private float drawWScreen;
        private float drawHScreen;
        private float radiusScreen;
        private float fallbackScale = 1f;

        void update(float offsetTop, float drawW, float drawH, float radius, float fallbackScale) {
            this.offsetTopScreen = offsetTop;
            this.drawWScreen = drawW;
            this.drawHScreen = drawH;
            this.radiusScreen = radius;
            this.fallbackScale = fallbackScale > 0.01f ? fallbackScale : 1f;
        }

        @Override
        public void getOutline(View view, Outline outline) {
            float sx = view.getScaleX();
            float sy = view.getScaleY();
            if (sx <= 0.01f) sx = fallbackScale;
            if (sy <= 0.01f) sy = fallbackScale;

            int left = 0;
            int top = Math.round(-offsetTopScreen / sy);
            int right = Math.round(drawWScreen / sx);
            int bottom = Math.round((drawHScreen - offsetTopScreen) / sy);

            int vw = view.getWidth();
            int vh = view.getHeight();
            if (vw > 0 && Math.abs(right - vw) <= 2) {
                right = vw;
            }
            if (vh > 0 && Math.abs(bottom - vh) <= 2) {
                bottom = vh;
            }
            if (right <= left || bottom <= top) {
                outline.setEmpty();
                return;
            }

            float radius = Math.max(0f, radiusScreen / Math.min(sx, sy));
            outline.setRoundRect(left, top, right, bottom, radius);
        }
    }
}

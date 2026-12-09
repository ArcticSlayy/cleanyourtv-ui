package io.cleanyourtv.ui;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/** Native remote/TalkBack controls around a local sample, not a global Home preview. */
final class VisualPresets {
    private final Context context;
    private final VisualLookSession session;
    private final Runnable onApply;
    private AlertDialog dialog;
    private boolean closed;

    VisualPresets(Context context, Runnable onApply) {
        this.context = context;
        this.onApply = onApply;
        session = new VisualLookSession(context);
    }

    private static String[] names() {
        return new String[]{Strings.get(R.string.preset_night), Strings.get(R.string.preset_daylight),
                Strings.get(R.string.preset_automatic), Strings.get(R.string.preset_restore)};
    }

    void show() {
        if (closed) return;
        dialog = new AlertDialog.Builder(context)
                .setTitle(Strings.get(R.string.visual_presets))
                .setSingleChoiceItems(names(), -1, (d, index) -> {
                    d.dismiss();
                    session.select(index);
                    preview(index);
                })
                .setNegativeButton(Strings.get(R.string.close), (d, which) -> close())
                .setOnCancelListener(d -> close())
                .show();
    }

    private void preview(int index) {
        dialog = new AlertDialog.Builder(context)
                .setTitle(names()[index])
                .setMessage(Strings.get(R.string.preset_message))
                .setView(new Preview(context, session))
                .setPositiveButton(Strings.get(R.string.apply), (d, which) -> { session.apply(); onApply.run(); show(); })
                .setNegativeButton(Strings.get(R.string.cancel), (d, which) -> cancelPreview())
                .setOnCancelListener(d -> cancelPreview())
                .show();
    }

    private void cancelPreview() { session.cancel(); show(); }

    void close() {
        closed = true;
        session.cancel();
        if (dialog != null) dialog.dismiss();
        dialog = null;
    }

    /** Theme sample plus the production static halo; no timers, source fetches or global overrides. */
    static final class Preview extends View {
        private final VisualLookSession session;
        private final FocusGlow halo = new FocusGlow();
        private final RectF card = new RectF();
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private int width, height;

        Preview(Context context, VisualLookSession session) {
            super(context);
            this.session = session;
            setMinimumHeight(Math.round(180 * context.getResources().getDisplayMetrics().density));
            String theme = session.theme();
            setContentDescription(Strings.get(R.string.preset_description,
                    Strings.get(theme.equals("light") ? R.string.light : theme.equals("dark") ? R.string.dark : R.string.automatic),
                    Strings.get(session.glow() ? R.string.on : R.string.off)));
        }

        @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) { width = w; height = h; }

        @Override protected void onDraw(Canvas canvas) {
            boolean dark = HomeData.get(getContext()).isNight(System.currentTimeMillis(), session.theme());
            canvas.drawColor(dark ? 0xFF141622 : 0xFFF0F2F7);
            float k = Math.min(width / 600f, height / 240f);
            card.set(width / 2f - 100 * k, height / 2f - 55 * k, width / 2f + 100 * k, height / 2f + 55 * k);
            halo.drawPreview(canvas, card, 18 * k, k, session.glow());
            fill.setColor(dark ? 0xFF34374B : 0xFFFFFFFF);
            canvas.drawRoundRect(card, 18 * k, 18 * k, fill);
            Paint text = Ui.text(Ui.medium, 25 * k, dark ? 0xFFFFFFFF : 0xFF1C1C1E);
            text.setTextAlign(Paint.Align.CENTER);
            canvas.drawText(Strings.get(R.string.preset_sample), width / 2f, height / 2f + Ui.halfCap(text), text);
        }
    }
}

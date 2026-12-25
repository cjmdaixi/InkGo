package com.drcjm.inkgo;

import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.*;
import android.widget.*;

@android.annotation.SuppressLint("ViewConstructor") // Constructed by MainActivity only, never inflated from XML.
final class PlayScreen extends ViewGroup {
    final Board board;
    final TextView meta, left, right, middle, hint;
    final TextView[] actions = new TextView[4];
    private final ImageView mark, settings;
    private final TextView title, newGame;
    private final View line;
    private final MainActivity app;
    private float unit;

    PlayScreen(MainActivity app) {
        super(app);
        this.app = app;
        mark = icon(R.drawable.ink);
        title = label("墨弈", true);
        title.setTypeface(Typeface.SERIF, Typeface.BOLD);
        meta = label("", false);
        meta.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        newGame = label("＋ 新对局", true);
        newGame.setOnClickListener(v -> app.newGame());
        settings = icon(R.drawable.settings);
        settings.setContentDescription("设置与更新");
        settings.setOnClickListener(v -> app.settings());
        line = new View(app);
        line.setBackgroundColor(Color.BLACK);
        addView(line);
        left = label("", true);
        right = label("", true);
        middle = label("", false);
        hint = label("", false);
        board = new Board(app);
        addView(board);
        for (int i = 0; i < actions.length; i++) {
            int index = i;
            actions[i] = label("", true);
            actions[i].setOnClickListener(v -> app.action(index));
        }
    }

    private ImageView icon(int id) {
        ImageView view = new ImageView(app);
        view.setImageResource(id);
        addView(view);
        return view;
    }

    private TextView label(String value, boolean bold) {
        TextView view = new TextView(app);
        view.setText(value);
        view.setGravity(Gravity.CENTER);
        view.setSingleLine();
        view.setIncludeFontPadding(false);
        view.setTextColor(Color.BLACK);
        if (bold) view.setTypeface(Typeface.DEFAULT_BOLD);
        addView(view);
        return view;
    }

    void button(int i, String text, boolean enabled) {
        actions[i].setText(text);
        actions[i].setEnabled(enabled);
        actions[i].setVisibility(text.isEmpty() ? GONE : VISIBLE);
        frame(actions[i], i == 3 && enabled);
    }

    private void frame(TextView label, boolean dark) {
        GradientDrawable border = new GradientDrawable();
        int ink = label.isEnabled() ? Color.BLACK : 0xff888888;
        border.setColor(dark ? Color.BLACK : Color.WHITE);
        border.setCornerRadius(unit * 7);
        border.setStroke(Math.max(1, Math.round(unit * 1.25f)), ink);
        label.setTextColor(dark ? Color.WHITE : ink);
        label.setBackground(border);
    }

    private void place(View view, float x, float y, float w, float h, float font) {
        if (view instanceof TextView tv) tv.setTextSize(TypedValue.COMPLEX_UNIT_PX, unit * font);
        int width = Math.max(0, Math.round(w)), height = Math.max(0, Math.round(h));
        view.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY));
        view.layout(Math.round(x), Math.round(y), Math.round(x) + width, Math.round(y) + height);
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        float w = r-l, h = b-t;
        boolean wide = w > h * 1.04;
        float panel = wide ? Math.max(w - h, w * .36f) : w;
        float x = w - panel;
        float previous = unit;
        unit = wide ? Math.min(panel / 380, h / 415) : Math.min(w / 535, h / 675);
        float u = unit, pad = 16*u;
        float top = wide ? (h - 350*u) / 2 : Math.min(28*u, Math.max(2*u, (h-w-138*u)/6));
        float header = 43*u;
        place(mark, x+pad, top+7*u, 29*u, 29*u, 0);
        place(title, x+pad+34*u, top, 53*u, header, 22);
        place(meta, x+pad+96*u, top, panel-2*pad-228*u, header, 13);
        place(newGame, w-pad-122*u, top, 87*u, header, 16);
        place(settings, w-pad-32*u, top, 38*u, header, 0);
        int inset = Math.round(8*u);
        settings.setPadding(inset, inset, inset, inset);
        float divider = top+header+3*u;
        place(line, x+pad, divider, panel-2*pad, Math.max(1,u), 0);
        float infoH = wide ? 55*u : Math.min(62*u, Math.max(41*u, (h-w-74*u)*.42f));
        float y = divider + (wide ? 12*u : 0);
        float inner = panel - 2*pad;
        if (wide) {
            place(middle, x+pad, y, inner, infoH, 17);
            place(left, x+pad, y+infoH, inner, infoH, 21);
            place(right, x+pad, y+infoH*2, inner, infoH, 21);
        } else {
            place(left, pad, y, inner*.335f, infoH, 17);
            place(middle, pad+inner*.335f, y, inner*.33f, infoH, 15);
            place(right, pad+inner*.665f, y, inner*.335f, infoH, 17);
        }
        float bottom = wide ? top + 350*u : h - Math.max(10*u, top);
        float bh = wide ? 46*u : Math.min(56*u, Math.max(43*u, (h-w-95*u)*.55f));
        float hh = wide ? 49*u : Math.min(54*u, Math.max(35*u, (h-w-102*u)*.45f));
        float boardTop = y + infoH;
        float available = bottom - bh - hh - boardTop;
        float side = wide ? Math.min(x - 12*u, h - 12*u) : Math.min(w - 14*u, available);
        place(board, wide ? (x-side)/2 : (w-side)/2, wide ? (h-side)/2 : boardTop + (available-side)/2, side, side, 0);
        place(hint, x+pad, bottom-bh-hh, inner, hh, wide ? 14 : 15);
        float gap = 9*u;
        int count = 0;
        for (TextView action : actions) if (action.getVisibility() == VISIBLE) count++;
        boolean primary = actions[3].getVisibility() == VISIBLE;
        float cell = (inner-(count-1)*gap)/(count + (primary && count > 1 ? .5f : 0));
        float next = x+pad;
        for (int i = 0; i < actions.length; i++) {
            TextView action = actions[i];
            if (action.getVisibility() == GONE) continue;
            if (previous != unit) frame(action, i == 3 && action.isEnabled());
            float width = i == 3 ? w-pad-next : cell;
            place(action, next, bottom-bh, width, bh, wide ? 15 : 17);
            next += width+gap;
        }
    }
}

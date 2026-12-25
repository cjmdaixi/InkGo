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
    private final Seat top, bottom;
    private final ImageView mark;
    private final TextView title;
    private final HeaderActions navigation;
    private final View line;
    private final MainActivity app;
    private float unit;

    PlayScreen(MainActivity app) {
        super(app);
        this.app = app;
        setMotionEventSplittingEnabled(false);
        mark = icon(R.drawable.ink);
        title = label("墨弈", true);
        title.setTypeface(Typeface.SERIF, Typeface.BOLD);
        meta = label("", false);
        meta.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        navigation = new HeaderActions(false);
        addView(navigation.row);
        line = new View(app);
        line.setBackgroundColor(Color.BLACK);
        addView(line);
        left = label("", true);
        right = label("", true);
        middle = label("", false);
        hint = label("", false);
        board = new Board(app);
        addView(board);
        top = new Seat(true);
        bottom = new Seat(false);
    }

    // Both layouts use the same pair, including the upper player's rotated copy.
    private final class HeaderActions {
        final LinearLayout row = new LinearLayout(app);
        final TextView primary = cell(row, 1);
        final TextView settings = cell(row, 1);

        HeaderActions(boolean upper) {
            primary.setOnClickListener(v -> app.header(upper));
            settings.setText("设置");
            settings.setOnClickListener(v -> app.settings(upper));
        }

        int measureWidth() {
            primary.setTextSize(TypedValue.COMPLEX_UNIT_PX, 15 * unit);
            settings.setTextSize(TypedValue.COMPLEX_UNIT_PX, 15 * unit);
            return 2 * Math.round(62 * unit);
        }
    }

    private TextView cell(LinearLayout row, float weight) {
        TextView tv = new TextView(app);
        tv.setTextColor(Color.BLACK);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setGravity(Gravity.CENTER);
        tv.setSingleLine();
        tv.setIncludeFontPadding(false);
        row.addView(tv, new LinearLayout.LayoutParams(0, -1, weight));
        return tv;
    }

    private final class Seat {
        final LinearLayout panel = new LinearLayout(app);
        final LinearLayout status = new LinearLayout(app);
        final LinearLayout buttons = new LinearLayout(app);
        final TextView player, info;
        final HeaderActions navigation;
        final TextView[] actions = new TextView[6];

        Seat(boolean upper) {
            panel.setOrientation(LinearLayout.VERTICAL);
            if (upper) panel.setRotation(180);
            panel.addView(status, new LinearLayout.LayoutParams(-1, 0));
            panel.addView(buttons, new LinearLayout.LayoutParams(-1, 0, 1));
            addView(panel);
            player = cell(status, 1.55f);
            info = cell(status, 3.5f);
            navigation = new HeaderActions(upper);
            status.addView(navigation.row, new LinearLayout.LayoutParams(0, -1));
            for (int i = 0; i < actions.length; i++) {
                int index = i;
                actions[i] = cell(buttons, 1);
                actions[i].setOnClickListener(v -> app.action(index, upper));
            }
        }

        void arrange(float x, float y, float width, float height, float statusHeight, float font) {
            status.getLayoutParams().height = Math.round(statusHeight);
            status.setVisibility(app.facing ? VISIBLE : GONE);
            navigation.row.getLayoutParams().width = navigation.measureWidth();
            player.setTextSize(TypedValue.COMPLEX_UNIT_PX, unit * 15);
            info.setTextSize(TypedValue.COMPLEX_UNIT_PX, unit * 14);
            int gap = Math.round(unit * (actions[5].getVisibility() == VISIBLE ? 5 : 9));
            int previous = 0;
            for (int i = 0; i < actions.length; i++) {
                TextView tv = actions[i];
                if (tv.getVisibility() == GONE) continue;
                LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) tv.getLayoutParams();
                lp.leftMargin = previous;
                previous = gap;
                lp.weight = i == 3 && actions[5].getVisibility() != VISIBLE ? 1.35f : 1;
                tv.setTextSize(TypedValue.COMPLEX_UNIT_PX, unit * font);
                frame(tv, tv.isEnabled() && i == (actions[5].getVisibility() == VISIBLE ? 4 : 3));
            }
            buttons.forceLayout();
            status.forceLayout();
            panel.forceLayout();
            place(panel, x, y, width, height, 0);
        }
    }

    void prepare(boolean reviewing, boolean trial) {
        top.panel.setVisibility(app.facing ? VISIBLE : GONE);
        for (View view : new View[]{mark, title, meta, navigation.row, line, left, right, middle, hint})
            view.setVisibility(app.facing ? GONE : VISIBLE);
        String action = trial ? "清空" : reviewing ? "跳转" : "新局";
        navigation.primary.setText(action);
        for (Seat seat : new Seat[]{top, bottom}) {
            seat.navigation.primary.setText(action);
            for (TextView tv : seat.actions) tv.setVisibility(GONE);
        }
    }

    void status(String black, String white, String center, String message, String compact) {
        left.setText(black);
        right.setText(white);
        middle.setText(center);
        hint.setText(message);
        bottom.player.setText(black.replace("方    ", " "));
        top.player.setText(white.replace("方    ", " "));
        top.info.setText(compact);
        bottom.info.setText(compact);
    }

    void error(String text) {
        hint.setText(text);
        top.info.setText(text);
        bottom.info.setText(text);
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
        button(i, text, enabled, false);
    }

    void button(int i, String text, boolean enabled, boolean turnOnly) {
        for (Seat seat : new Seat[]{top, bottom}) {
            TextView tv = seat.actions[i];
            boolean turn = app.position().turn() == (seat == top ? Game.WHITE : Game.BLACK);
            tv.setText(text);
            tv.setEnabled(enabled && (!app.facing || !turnOnly || turn));
            tv.setVisibility(VISIBLE);
        }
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
        if (app.facing) {
            unit = Math.min(w / 535, h / 680);
            float pad = 12 * unit;
            float span = Math.min(w - 2*pad, 610*unit);
            float seatHeight = 80*unit;
            float side = Math.min(w - 10*unit, h - 2*seatHeight - 16*unit);
            float margin = Math.max(6*unit, (h-side-2*seatHeight)/4);
            top.arrange((w-span)/2, margin, span, seatHeight, 36*unit, 17);
            place(board, (w-side)/2, (h-side)/2, side, side, 0);
            bottom.arrange((w-span)/2, h-margin-seatHeight, span, seatHeight, 36*unit, 17);
            return;
        }
        boolean wide = w > h * 1.04;
        float panel = wide ? Math.max(w - h, w * .36f) : w;
        float x = w - panel;
        unit = wide ? Math.min(panel / 380, h / 415) : Math.min(w / 535, h / 675);
        float u = unit, pad = 16*u;
        float top = wide ? (h - 350*u) / 2 : Math.min(28*u, Math.max(2*u, (h-w-138*u)/6));
        float header = 43*u;
        place(mark, x+pad, top+7*u, 29*u, 29*u, 0);
        place(title, x+pad+34*u, top, 53*u, header, 22);
        int navWidth = navigation.measureWidth();
        place(meta, x+pad+96*u, top, panel-2*pad-96*u-navWidth, header, 13);
        place(navigation.row, w-pad-navWidth, top, navWidth, header, 0);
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
        this.bottom.arrange(x+pad, bottom-bh, inner, bh, 0, wide ? 14 : 17);
    }
}

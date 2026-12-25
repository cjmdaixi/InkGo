package com.drcjm.inkgo;

import android.graphics.*;
import android.view.MotionEvent;
import android.view.View;

@android.annotation.SuppressLint("ViewConstructor") // Constructed by MainActivity only, never inflated from XML.
final class Board extends View {
    private static final String LETTERS = "ABCDEFGHJKLMNOPQRST";
    private final MainActivity owner;
    private final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float start, step;
    private int down = -1;

    Board(MainActivity owner) {
        super(owner);
        this.owner = owner;
        setContentDescription("围棋棋盘");
        setClickable(true);
        pen.setTextAlign(Paint.Align.CENTER);
    }

    String coordinate(int p) {
        int n = owner.position().size;
        return "" + LETTERS.charAt(p % n) + (n - p / n);
    }

    private void fill(int color) {
        pen.setStyle(Paint.Style.FILL);
        pen.setColor(color);
    }

    private void stroke(int color, float width) {
        pen.setStyle(Paint.Style.STROKE);
        pen.setColor(color);
        pen.setStrokeWidth(width);
    }

    private boolean star(int i, int n) {
        int low = n == 19 ? 3 : 2;
        return i == low || i == n - low - 1 || (n != 9 && i == n / 2);
    }

    @Override protected void onDraw(Canvas c) {
        Game game = owner.position();
        int n = game.size;
        float width = getWidth();
        float unit = width / 600f;
        // Leave room for a full edge stone and the coordinate labels.
        float margin = (owner.coordinates ? 16 : 2) * unit;
        start = margin + (width - 2 * margin) / (2 * n);
        step = (width - start * 2) / (n - 1);
        float end = width - start;
        if (owner.coordinates) {
            fill(Color.BLACK);
            pen.setTextSize(unit * 11.8f);
            float baseline = -(pen.ascent() + pen.descent()) / 2;
            for (int i = 0; i < n; i++) {
                float v = start + step * i;
                String col = LETTERS.substring(i, i + 1);
                String row = Integer.toString(n - i);
                // Each player reads the same intersections from their own edge.
                if (owner.facing) {
                    c.save();
                    c.rotate(180, v, 7 * unit);
                    c.drawText(col, v, 7 * unit + baseline, pen);
                    c.restore();
                    c.save();
                    c.rotate(180, width - 7 * unit, v);
                }
                c.drawText(row, width - 7 * unit, v + baseline, pen);
                if (owner.facing) c.restore();
                else c.drawText(col, v, 7 * unit + baseline, pen);
                c.drawText(col, v, width - 7 * unit + baseline, pen);
                c.drawText(row, 7 * unit, v + baseline, pen);
            }
        }
        for (int i = 0; i < n; i++) {
            float v = start + i * step;
            stroke(Color.BLACK, Math.max(1, unit * (i == 0 || i == n - 1 ? 1.55f : .82f)));
            c.drawLine(start, v, end, v, pen);
            c.drawLine(v, start, v, end, pen);
        }
        Game.Score score = game.counting() ? game.score() : null;
        float r = step * .473f;
        for (int p = 0; p < n * n; p++) {
            int col = p % n, row = p / n, side = game.at(p);
            float x = start + col * step, y = start + row * step;
            if (side == 0 && owner.pending != p) {
                if (score != null && score.area[p] != 0) {
                    float a = step * .15f;
                    fill(score.area[p] == Game.BLACK ? Color.BLACK : Color.WHITE);
                    c.drawRect(x-a, y-a, x+a, y+a, pen);
                    stroke(Color.BLACK, 1.2f * unit);
                    c.drawRect(x-a, y-a, x+a, y+a, pen);
                } else if (star(row, n) && star(col, n) || p == n*n/2) {
                    fill(Color.BLACK);
                    c.drawCircle(x, y, 3.15f * unit, pen);
                }
                continue;
            }
            boolean preview = owner.pending == p;
            if (preview) side = game.turn();
            boolean black = side == Game.BLACK;
            fill(black ? Color.BLACK : Color.WHITE);
            c.drawCircle(x, y, r, pen);
            if (!black) {
                float edge = Math.max(1.6f * unit, r * .105f);
                stroke(Color.BLACK, edge);
                c.drawCircle(x, y, r - edge/2, pen);
            }
            int contrast = black ? Color.WHITE : Color.BLACK;
            int trialNumber = owner.trialNumber(p);
            if (trialNumber > 0 && !preview) {
                fill(contrast);
                pen.setTextSize(r * (trialNumber < 10 ? 1.23f : trialNumber < 100 ? 1.04f : .76f));
                c.drawText(Integer.toString(trialNumber), x, y - (pen.ascent()+pen.descent())/2, pen);
            } else if (game.dead.get(p) || preview) {
                stroke(contrast, Math.max(unit * 1.8f, r * .14f));
                float a = r * .45f;
                if (preview) {
                    c.drawLine(x-a, y, x+a, y, pen);
                    c.drawLine(x, y-a, x, y+a, pen);
                } else {
                    c.drawLine(x-a, y-a, x+a, y+a, pen);
                    c.drawLine(x-a, y+a, x+a, y-a, pen);
                }
            } else if (p == game.last()) {
                stroke(contrast, Math.max(unit * 1.6f, r * .13f));
                c.drawCircle(x, y, r * .31f, pen);
            }
        }
    }

    private int point(MotionEvent event) {
        int n = owner.position().size;
        int col = Math.round((event.getX() - start) / step);
        int row = Math.round((event.getY() - start) / step);
        return col < 0 || row < 0 || col >= n || row >= n ? -1 : row * n + col;
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: down = point(event); break;
            case MotionEvent.ACTION_UP:
                if (down != -1 && point(event) == down) {
                    performClick();
                    owner.select(down);
                }
                down = -1;
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
            case MotionEvent.ACTION_CANCEL: down = -1; break;
        }
        return true;
    }

    @Override public boolean performClick() { super.performClick(); return true; }
}

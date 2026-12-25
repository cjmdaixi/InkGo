package com.drcjm.inkgo;

import android.app.*;
import android.content.*;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public final class MainActivity extends Activity {
    private SharedPreferences prefs;
    private GameStore store;
    private PlayScreen ui;
    private Updater updater;
    private Game game;
    private Review review;
    int pending = -1;
    boolean coordinates, confirm, facing;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("ink", MODE_PRIVATE);
        store = new GameStore(prefs);
        coordinates = prefs.getBoolean("coordinates", true);
        confirm = prefs.getBoolean("confirm", true);
        facing = prefs.getBoolean("facing", false);
        if (prefs.contains("game")) {
            try { game = store.load("game"); }
            catch (IOException e) { toast("上次棋局无法读取，已开新局"); }
        }
        if (game == null) game = new Game(19, 7.5);
        ui = new PlayScreen(this);
        setContentView(ui);
        render();
        updater = new Updater(this);
        if (state == null && prefs.getBoolean("auto", true)) updater.check(false);
    }

    @Override protected void onResume() {
        super.onResume();
        updater.onResume();
    }

    @Override protected void onDestroy() {
        updater.close();
        super.onDestroy();
    }

    @Override public void onBackPressed() {
        if (pending != -1) refresh();
        else if (review != null) leaveReview();
        else super.onBackPressed();
    }

    void toast(String message) { Toast.makeText(this, message, Toast.LENGTH_SHORT).show(); }

    Game position() { return review == null ? game : review.position(); }
    private boolean trial() { return review != null && review.trying(); }
    int trialNumber(int p) { return trial() ? review.numberAt(p) : 0; }
    private String side() { return position().turn() == Game.BLACK ? "黑方" : "白方"; }

    private void refresh() {
        pending = -1;
        render();
    }

    private void save() {
        if (review == null) store.save(game, null);
        refresh();
    }

    private void leaveReview() {
        if (trial()) review.seek(review.cursor());
        else review = null;
        refresh();
    }

    private void render() {
        Game g = position();
        ui.prepare(review != null, trial());
        ui.board.invalidate();
        ui.meta.setText(getString(R.string.board_info, g.size, Game.number(g.komi)));
        String left = "●  黑方    提 " + g.taken(Game.BLACK);
        String right = "○  白方    提 " + g.taken(Game.WHITE);
        String middle = "第 " + g.moves() + " 手";
        String hint, compact;
        String last = g.moves() == 0 ? "开局" : g.last() == Game.PASS ? "停一手" : ui.board.coordinate(g.last());
        if (g.counting()) {
            Game.Score score = g.score();
            left = "●  黑  " + score.black + " 目";
            right = "○  白  " + Game.number(score.white) + " 目";
            middle = score.result();
        }
        if (review != null && !trial()) {
            int move = review.cursor(), total = review.original.moves();
            middle = "复盘  " + move + " / " + total;
            String played = move == 0 ? "开局" : (g.turn() == Game.WHITE ? "黑 " : "白 ") + last;
            hint = played + "   ·   " + (move == total ? review.original.result() : "下一手 " + side());
            compact = middle + "  ·  " + played;
            ui.button(0, "开局", move > 0);
            ui.button(1, "上一手", move > 0);
            ui.button(2, "下一手", move < total);
            ui.button(3, "末手", move < total);
            ui.button(4, "试下", true);
            ui.button(5, "退出", true);
        } else if (trial()) {
            middle = "试下  +" + review.depth() + " 手";
            String status = pending != -1 ? side() + "选中 " + ui.board.coordinate(pending) : "轮到" + side();
            hint = "从第 " + review.cursor() + " 手试下   ·   " + status;
            compact = middle + "  ·  " + status;
            ui.button(0, pending == -1 ? "撤回" : "取消", pending != -1 || review.depth() > 0);
            ui.button(1, "停一手", true);
            ui.button(2, "返回原谱", true);
            if (confirm || facing) ui.button(3, "落子", pending != -1);
        } else if (g.phase == Game.Phase.PLAY) {
            middle = g.moves() == 0 ? "黑先" : middle + "  ·  " + side() + "走";
            compact = middle;
            if (pending != -1) {
                compact = side() + "选中 " + ui.board.coordinate(pending);
                hint = compact + "，再点一次或按「落子」";
            } else if (g.moves() > 0 && g.last() == Game.PASS) {
                hint = (g.turn() == Game.BLACK ? "白方" : "黑方") + "已停一手，再停一手进入数目";
                compact = "上手已停  ·  " + side() + "走";
            } else if (g.moves() == 0) hint = confirm ? "点选交叉点预览，再点一次或按「落子」" : "点击棋盘交叉点直接落子";
            else hint = "上一手  " + last + "     ·     轮到" + side();
            ui.button(0, pending == -1 ? "悔棋" : "取消", pending != -1 || g.moves() > 0);
            ui.button(1, "停一手", true, true);
            ui.button(2, "认输", true, true);
            if (confirm || facing) ui.button(3, "落子", pending != -1, true);
        } else if (g.phase == Game.Phase.MARK) {
            hint = "点棋子标记或取消整串死子，白方已含贴目";
            compact = middle + "  ·  点选死子";
            ui.button(0, "继续对弈", true);
            ui.button(3, "确认结果", true);
        } else {
            if (!g.counting()) middle = g.result();
            hint = g.counting() ? "对局结束  ·  白方已含贴目" : side() + "认输  ·  共 " + g.moves() + " 手";
            compact = middle + "  ·  共 " + g.moves() + " 手";
            ui.button(0, "复盘", true);
            ui.button(3, "再来一局", true);
        }
        ui.status(left, right, middle, hint, compact);
    }

    void select(int p) {
        if (review != null && !trial()) return;
        Game g = position();
        if (g.phase == Game.Phase.MARK) {
            g.toggleDead(p);
            save();
        } else if (g.phase == Game.Phase.PLAY && g.at(p) == 0) {
            if ((confirm || facing) && p != pending) {
                pending = p;
                render();
            } else {
                String error = trial() ? review.play(p) : g.play(p);
                if (error != null) { refresh(); ui.error(error); }
                else save();
            }
        }
    }

    private AlertDialog show(AlertDialog.Builder builder, boolean upper) {
        AlertDialog dialog = builder.show();
        if (upper) dialog.findViewById(android.R.id.content).setRotation(180);
        return dialog;
    }

    private void ask(boolean upper, String title, String message, String yes, Runnable action) {
        show(new AlertDialog.Builder(this).setTitle(title).setMessage(message)
                .setNegativeButton("取消", null)
                .setPositiveButton(yes, (d, i) -> action.run()), upper);
    }

    void action(int index, boolean upper) {
        if (review != null) {
            reviewAction(index);
        } else if (game.phase == Game.Phase.MARK) {
            if (index == 0) { game.resumePlay(); save(); }
            else if (index == 3) ask(upper, game.score().result(), "双方已确认死子和地盘？结束后无法再修改。", "结束对局",
                    () -> { game.phase = Game.Phase.FINISHED; save(); });
        } else if (game.finished()) {
            if (index == 0) { review = new Review(game); refresh(); }
            else newGame(upper);
        } else switch (index) {
            case 0:
                if (pending == -1) game.undo();
                save();
                break;
            case 1:
                ask(upper, side() + "停一手？", "双方连续停一手后，进入死子标记和数目。", "停一手",
                        () -> { game.pass(); save(); });
                break;
            case 2:
                ask(upper, side() + "认输？", "认输后本局立即结束。", "确认认输",
                        () -> { game.phase = Game.Phase.RESIGNED; save(); });
                break;
            case 3:
                if (pending != -1) select(pending);
                break;
        }
    }

    private void reviewAction(int index) {
        if (trial()) {
            switch (index) {
                case 0: if (pending == -1) review.undo(); break;
                case 1: review.pass(); break;
                case 2: leaveReview(); return;
                case 3: if (pending != -1) select(pending); return;
            }
        } else {
            switch (index) {
                case 0: review.seek(0); break;
                case 1: review.seek(review.cursor()-1); break;
                case 2: review.seek(review.cursor()+1); break;
                case 3: review.seek(review.original.moves()); break;
                case 4: review.startTrial(); break;
                case 5: leaveReview(); return;
            }
        }
        refresh();
    }

    void header(boolean upper) {
        if (review == null) { newGame(upper); return; }
        if (trial()) {
            review.seek(review.cursor());
            review.startTrial();
            refresh();
            return;
        }
        int end = review.original.moves();
        NumberPicker picker = new NumberPicker(this);
        picker.setMinValue(0);
        picker.setMaxValue(end);
        picker.setValue(review.cursor());
        picker.setWrapSelectorWheel(false);
        show(new AlertDialog.Builder(this).setTitle("跳转手数（0–" + end + "）").setView(picker)
                .setNegativeButton("取消", null).setPositiveButton("跳转", (d,i) -> {
                    picker.clearFocus();
                    review.seek(picker.getValue());
                    refresh();
                }), upper);
    }

    private LinearLayout panel() {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(getResources().getDisplayMetrics().density * 20);
        panel.setPadding(pad, pad/2, pad, pad/2);
        return panel;
    }

    private ScrollView scroll(LinearLayout panel) {
        ScrollView scroll = new ScrollView(this);
        scroll.addView(panel);
        return scroll;
    }

    private RadioGroup choices(LinearLayout panel, String title, String[] names, int selected) {
        TextView text = new TextView(this);
        text.setText(title);
        text.setTextSize(16);
        panel.addView(text);
        RadioGroup group = new RadioGroup(this);
        group.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < names.length; i++) {
            RadioButton option = new RadioButton(this);
            option.setText(names[i]);
            option.setId(View.generateViewId());
            group.addView(option, new RadioGroup.LayoutParams(0, -2, 1));
            if (selected == i) group.check(option.getId());
        }
        panel.addView(group);
        return group;
    }

    private int selected(RadioGroup group) {
        return group.indexOfChild(group.findViewById(group.getCheckedRadioButtonId()));
    }

    private RadioGroup seating(LinearLayout panel) {
        return choices(panel, "座位布局", new String[]{"同侧", "对坐"}, facing ? 1 : 0);
    }

    private void setFacing(boolean enabled) {
        facing = enabled;
        prefs.edit().putBoolean("facing", facing).apply();
    }

    private void newGame(boolean upper) {
        LinearLayout content = panel();
        RadioGroup layout = seating(content);
        RadioGroup size = choices(content, "棋盘", new String[]{"9 路", "13 路", "19 路"},
                game.size == 9 ? 0 : game.size == 13 ? 1 : 2);
        RadioGroup komi = choices(content, "黑贴目", new String[]{"0", "6.5", "7.5"},
                game.komi == 0 ? 0 : game.komi == 6.5 ? 1 : 2);
        AlertDialog.Builder dialog = new AlertDialog.Builder(this).setTitle("新对局").setView(scroll(content));
        if (game.finished()) dialog.setMessage("本局将收入历史棋谱。");
        else if (game.moves() > 0) dialog.setMessage("开始后将替换未结束的棋局。");
        show(dialog.setNegativeButton("取消", null).setPositiveButton("开始", (d, i) -> {
            setFacing(selected(layout) == 1);
            Game previous = game;
            game = new Game(new int[]{9,13,19}[selected(size)], new double[]{0,6.5,7.5}[selected(komi)]);
            store.save(game, previous);
            refresh();
        }), upper);
    }

    private void option(LinearLayout panel, String title, String key, boolean value) {
        CheckBox box = new CheckBox(this);
        box.setText(title);
        box.setChecked(value);
        box.setOnCheckedChangeListener((button, checked) -> {
            prefs.edit().putBoolean(key, checked).apply();
            if (key.equals("coordinates")) coordinates = checked;
            if (key.equals("confirm")) { confirm = checked; pending = -1; }
            render();
        });
        panel.addView(box);
    }

    void settings(boolean upper) {
        LinearLayout content = panel();
        RadioGroup layout = seating(content);
        layout.setOnCheckedChangeListener((group, id) -> {
            setFacing(selected(group) == 1);
            render();
        });
        option(content, "同侧布局落子前确认", "confirm", confirm);
        option(content, "显示棋盘坐标", "coordinates", coordinates);
        option(content, "启动时自动检查更新", "auto", prefs.getBoolean("auto", true));
        Button archive = new Button(this);
        archive.setText(getString(R.string.history_count, store.count()));
        archive.setEnabled(store.count() > 0 && review == null);
        content.addView(archive);
        TextView help = new TextView(this);
        help.setTextColor(android.graphics.Color.BLACK);
        help.setText("对坐时下方执黑，上方执白。点选位置后再点一次或按「落子」。小圆环标记上一手。\n\n双方连续停一手后，点选死子。按中国规则计算活子和围住的空点，特殊局面请双方核对。\n\n终局后可复盘。试下的落子按顺序编号，返回原谱会清除试下。开新局时自动保留最近 50 局已结束的棋谱。");
        content.addView(help);
        AlertDialog dialog = show(new AlertDialog.Builder(this).setTitle("墨弈  InkGo  " + BuildConfig.VERSION_NAME)
                .setView(scroll(content)).setPositiveButton("完成", null)
                .setNeutralButton("检查更新", (d, i) -> updater.check(true)), upper);
        archive.setOnClickListener(v -> { dialog.dismiss(); history(upper); });
    }

    private void history(boolean upper) {
        String[] entries = new String[store.count()];
        long newest = store.newest();
        SimpleDateFormat format = new SimpleDateFormat("MM-dd HH:mm", Locale.CHINA);
        for (int i = 0; i < entries.length; i++) {
            long id = newest - i;
            entries[i] = format.format(new Date(store.date(id))) + "   " + store.summary(id);
        }
        show(new AlertDialog.Builder(this).setTitle("历史棋谱").setItems(entries, (d, i) -> {
            try {
                review = new Review(store.load("record" + (newest - i)));
                refresh();
            } catch (IOException | IllegalArgumentException e) { toast("棋谱无法读取"); }
        }).setNegativeButton("取消", null), upper);
    }
}

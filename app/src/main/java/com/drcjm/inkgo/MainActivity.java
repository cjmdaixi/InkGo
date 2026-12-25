package com.drcjm.inkgo;

import android.app.*;
import android.content.*;
import android.os.Bundle;
import android.util.Base64;
import android.view.*;
import android.widget.*;
import java.io.IOException;

public final class MainActivity extends Activity {
    private SharedPreferences prefs;
    private PlayScreen ui;
    private Updater updater;
    Game game;
    int pending = -1;
    boolean coordinates, confirm;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("ink", MODE_PRIVATE);
        coordinates = prefs.getBoolean("coordinates", true);
        confirm = prefs.getBoolean("confirm", true);
        String data = prefs.getString("game", null);
        if (data != null) {
            try { game = Game.decode(Base64.decode(data, Base64.DEFAULT)); }
            catch (IllegalArgumentException | IOException e) { toast("上次棋局无法读取，已开新局"); }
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
        if (pending != -1) { pending = -1; render(); }
        else super.onBackPressed();
    }

    void toast(String message) { Toast.makeText(this, message, Toast.LENGTH_SHORT).show(); }

    private void save() {
        pending = -1;
        prefs.edit().putString("game", Base64.encodeToString(game.encode(), Base64.NO_WRAP)).apply();
        render();
    }

    private String side() { return game.turn() == Game.BLACK ? "黑方" : "白方"; }

    private void render() {
        ui.board.invalidate();
        ui.meta.setText(getString(R.string.board_info, game.size, Game.number(game.komi)));
        String left = "●  黑方    提 " + game.taken(Game.BLACK);
        String right = "○  白方    提 " + game.taken(Game.WHITE);
        String middle = "第 " + game.moves() + " 手";
        String hint;
        if (game.counting()) {
            Game.Score score = game.score();
            left = "●  黑  " + score.black + " 目";
            right = "○  白  " + Game.number(score.white) + " 目";
            middle = score.result();
        }
        if (game.phase == Game.Phase.PLAY) {
            middle = game.moves() == 0 ? "黑先" : middle + "  ·  " + side() + "走";
            if (pending != -1) hint = side() + "选中 " + ui.board.coordinate(pending) + "，再点一次或按「落子」";
            else if (game.moves() > 0 && game.last() == Game.PASS)
                hint = (game.turn() == Game.BLACK ? "白方" : "黑方") + "已停一手，再停一手进入数目";
            else if (game.moves() == 0) hint = confirm ? "点选交叉点预览，再点一次或按「落子」" : "点击棋盘交叉点直接落子";
            else hint = "上一手  " + ui.board.coordinate(game.last()) + "     ·     轮到" + side();
            ui.button(0, pending == -1 ? "悔棋" : "取消", pending != -1 || game.moves() > 0);
            ui.button(1, "停一手", true);
            ui.button(2, "认输", true);
            ui.button(3, confirm ? "落子" : "", pending != -1);
        } else if (game.phase == Game.Phase.MARK) {
            hint = "点棋子标记或取消整串死子，白方已含贴目";
            ui.button(0, "继续对弈", true);
            ui.button(1, "", false);
            ui.button(2, "", false);
            ui.button(3, "确认结果", true);
        } else {
            if (game.phase == Game.Phase.RESIGNED)
                middle = game.turn() == Game.BLACK ? "白方胜" : "黑方胜";
            hint = game.counting() ? "对局结束  ·  白方已含贴目" : side() + "认输  ·  共 " + game.moves() + " 手";
            ui.button(0, "", false);
            ui.button(1, "", false);
            ui.button(2, "", false);
            ui.button(3, "再来一局", true);
        }
        ui.left.setText(left);
        ui.right.setText(right);
        ui.middle.setText(middle);
        ui.hint.setText(hint);
    }

    void select(int p) {
        if (game.phase == Game.Phase.MARK) {
            game.toggleDead(p);
            save();
        } else if (game.phase == Game.Phase.PLAY && game.at(p) == 0) {
            if (confirm && p != pending) {
                pending = p;
                render();
            } else {
                String error = game.play(p);
                if (error != null) { pending = -1; render(); ui.hint.setText(error); }
                else save();
            }
        }
    }

    private void ask(String title, String message, String yes, Runnable action) {
        new AlertDialog.Builder(this).setTitle(title).setMessage(message)
                .setNegativeButton("取消", null)
                .setPositiveButton(yes, (d, i) -> action.run()).show();
    }

    void action(int index) {
        if (game.phase == Game.Phase.MARK) {
            if (index == 0) { game.resumePlay(); save(); }
            else if (index == 3) ask(game.score().result(), "双方已确认死子和地盘？结束后无法再修改。", "结束对局",
                    () -> { game.phase = Game.Phase.FINISHED; save(); });
        } else if (game.phase != Game.Phase.PLAY) {
            newGame();
        } else switch (index) {
            case 0:
                if (pending == -1) game.undo();
                save();
                break;
            case 1:
                ask(side() + "停一手？", "双方连续停一手后，进入死子标记和数目。", "停一手",
                        () -> { game.pass(); save(); });
                break;
            case 2:
                ask(side() + "认输？", "认输后本局立即结束。", "确认认输",
                        () -> { game.phase = Game.Phase.RESIGNED; save(); });
                break;
            case 3:
                if (pending != -1) select(pending);
                break;
        }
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

    void newGame() {
        LinearLayout content = panel();
        RadioGroup size = choices(content, "棋盘", new String[]{"9 路", "13 路", "19 路"},
                game.size == 9 ? 0 : game.size == 13 ? 1 : 2);
        RadioGroup komi = choices(content, "黑贴目", new String[]{"0", "6.5", "7.5"},
                game.komi == 0 ? 0 : game.komi == 6.5 ? 1 : 2);
        AlertDialog.Builder dialog = new AlertDialog.Builder(this).setTitle("新对局").setView(scroll(content));
        if (game.moves() > 0) dialog.setMessage("开始后将替换当前棋局。");
        dialog.setNegativeButton("取消", null).setPositiveButton("开始", (d, i) -> {
            game = new Game(new int[]{9,13,19}[selected(size)], new double[]{0,6.5,7.5}[selected(komi)]);
            save();
        }).show();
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

    void settings() {
        LinearLayout content = panel();
        option(content, "落子前先确认", "confirm", confirm);
        option(content, "显示棋盘坐标", "coordinates", coordinates);
        option(content, "启动时自动检查更新", "auto", prefs.getBoolean("auto", true));
        TextView help = new TextView(this);
        help.setText("黑先，禁止自杀和全局同形。小圆环标记上一手。棋局自动保存在本机。\n\n双方连续停一手后，点选死子。按中国规则计算活子和围住的空点，黑白方块表示各方地盘。双活等特殊局面请双方核对，存疑可继续下完。");
        content.addView(help);
        new AlertDialog.Builder(this).setTitle("墨弈  InkGo  " + BuildConfig.VERSION_NAME)
                .setView(scroll(content)).setPositiveButton("完成", null)
                .setNeutralButton("检查更新", (d, i) -> updater.check(true)).show();
    }
}

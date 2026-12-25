package com.drcjm.inkgo;

import android.content.SharedPreferences;
import android.util.Base64;
import java.io.IOException;

/** The current slot retains the 1.0 save format. Only completed games enter the archive. */
final class GameStore {
    private static final int LIMIT = 50;
    private final SharedPreferences prefs;

    GameStore(SharedPreferences prefs) { this.prefs = prefs; }

    Game load(String key) throws IOException {
        String data = prefs.getString(key, null);
        if (data == null) throw new IOException();
        try {
            return Game.decode(Base64.decode(data, Base64.DEFAULT));
        } catch (IllegalArgumentException e) {
            throw new IOException(e);
        }
    }

    void save(Game game, Game replaced) {
        SharedPreferences.Editor editor = prefs.edit();
        if (replaced != null && replaced.finished()) {
            long id = prefs.getLong("archiveId", 0) + 1;
            editor.putLong("archiveId", id);
            editor.putString("record" + id, encode(replaced));
            editor.putString("summary" + id, replaced.size + " 路   " + replaced.moves()
                    + " 手   " + replaced.result());
            editor.putLong("date" + id, prefs.getLong("ended", System.currentTimeMillis()));
            if (id > LIMIT) {
                long expired = id - LIMIT;
                editor.remove("record" + expired).remove("date" + expired).remove("summary" + expired);
            }
        }
        if (game.finished()) editor.putLong("ended", System.currentTimeMillis());
        else editor.remove("ended");
        editor.putString("game", encode(game)).apply();
    }

    private String encode(Game game) {
        return Base64.encodeToString(game.encode(), Base64.NO_WRAP);
    }

    long newest() { return prefs.getLong("archiveId", 0); }
    int count() { return (int)Math.min(LIMIT, newest()); }
    String summary(long id) { return prefs.getString("summary" + id, "第 " + id + " 局"); }
    long date(long id) { return prefs.getLong("date" + id, 0); }
}

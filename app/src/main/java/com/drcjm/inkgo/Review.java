package com.drcjm.inkgo;

import java.util.ArrayList;

/** A cursor into a completed game plus one disposable variation. */
final class Review {
    final Game original;
    private final ArrayList<Integer> trial = new ArrayList<>();
    private int cursor;
    private boolean trying;
    private Game view;

    Review(Game original) {
        if (!original.finished()) throw new IllegalArgumentException();
        this.original = original;
        seek(0);
    }

    int cursor() { return cursor; }
    boolean trying() { return trying; }
    int depth() { return trial.size(); }
    Game position() { return view; }

    void seek(int move) {
        view = original.through(move);
        cursor = move;
        trying = false;
        trial.clear();
    }

    void startTrial() { trying = true; }

    String play(int p) {
        if (!trying) throw new IllegalStateException();
        String error = view.play(p);
        if (error == null) trial.add(p);
        return error;
    }

    void pass() {
        if (!trying) throw new IllegalStateException();
        view.pass(false);
        trial.add(Game.PASS);
    }

    void undo() {
        if (trial.isEmpty()) return;
        trial.remove(trial.size()-1);
        view.undo();
    }

    int numberAt(int p) {
        if (view.at(p) == 0) return 0;
        return trial.lastIndexOf(p) + 1;
    }
}

package com.drcjm.inkgo;

import java.util.Arrays;

public final class GameTest {
    private static int checks;
    private static void check(boolean ok) {
        if (!ok) throw new AssertionError("failed check " + (checks + 1));
        checks++;
    }
    private static Game play(int... points) {
        Game g = new Game(9, 7.5);
        for (int p : points) {
            if (p == Game.PASS) g.pass();
            else check(g.play(p) == null);
        }
        return g;
    }
    private static Game roundTrip(Game g) throws Exception {
        Game saved = Game.decode(g.encode());
        check(Arrays.equals(g.encode(), saved.encode()));
        check(saved.turn() == g.turn() && saved.phase == g.phase);
        for (int i = 0; i < g.size*g.size; i++) check(g.at(i) == saved.at(i));
        check(saved.taken(1) == g.taken(1) && saved.taken(2) == g.taken(2));
        return saved;
    }
    public static void main(String[] args) throws Exception {
        for (int size : new int[]{9,13,19}) {
            Game g = new Game(size, 0);
            check(g.score().result().equals("和棋"));
            check(g.play(size-1) == null);
            check(g.play(size) == null);
            check(g.play(size) != null);
            check(g.moves() == 2 && g.turn() == 1);
            roundTrip(g);
        }
        Game capture = play(1, 0, 9);
        check(capture.at(0) == 0 && capture.taken(1) == 1);
        check(capture.play(0) != null && capture.moves() == 3);
        capture = roundTrip(capture);
        capture.undo();
        check(capture.at(0) == 2 && capture.taken(1) == 0);
        Game two = play(2, 1, 10, 0, 9);
        check(two.taken(1) == 2 && two.at(1) == 0 && two.at(0) == 0);
        // A white stone at C8 has one liberty at C9. Capture creates a ko.
        Game ko = play(10, 1, 12, 3, 20, 11, 2);
        check(ko.at(11) == 0 && ko.taken(1) == 1);
        check(ko.play(11) != null && ko.moves() == 7);
        check(ko.play(60) == null && ko.play(70) == null && ko.play(11) == null);
        check(ko.at(2) == 0 && ko.taken(2) == 1);
        roundTrip(ko);
        Game count = play(1,79,9,71,10,70);
        count.pass();
        check(count.phase == Game.Phase.PLAY && count.turn() == 2);
        count.undo();
        check(count.moves() == 6 && count.turn() == 1);
        count.pass();
        count.pass();
        check(count.phase == Game.Phase.MARK && count.play(30) != null);
        check(count.score().black == 4 && count.score().white == 11.5);
        check(count.score().area[40] == 0 && count.score().area[0] == 1 && count.score().area[80] == 2);
        count.toggleDead(1);
        check(count.dead.cardinality() == 3 && count.score().white == 88.5);
        count = roundTrip(count);
        count.toggleDead(9);
        check(count.dead.isEmpty());
        count.resumePlay();
        check(count.moves() == 6 && count.turn() == 1 && count.phase == Game.Phase.PLAY);
        count.pass();
        count.pass();
        count.phase = Game.Phase.FINISHED;
        roundTrip(count);
        Game resigned = play(20);
        resigned.phase = Game.Phase.RESIGNED;
        roundTrip(resigned);
        System.out.println("GameTest passed (" + checks + " checks)");
    }
}

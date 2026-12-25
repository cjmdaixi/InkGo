package com.drcjm.inkgo;

import java.io.*;
import java.util.*;

/** Chinese area scoring. Only a pass may repeat an earlier board. */
final class Game {
    static final int BLACK = 1, WHITE = 2, PASS = -1;
    enum Phase { PLAY, MARK, FINISHED, RESIGNED }

    final int size;
    final double komi;
    final BitSet dead = new BitSet();
    Phase phase = Phase.PLAY;
    private final ArrayList<Position> history = new ArrayList<>();
    private final int[][] adjacent;

    private static final class Position {
        final byte[] stones;
        final int last, blackTaken, whiteTaken;
        Position(byte[] stones, int last, int blackTaken, int whiteTaken) {
            this.stones = stones;
            this.last = last;
            this.blackTaken = blackTaken;
            this.whiteTaken = whiteTaken;
        }
    }

    Game(int size, double komi) {
        if ((size != 9 && size != 13 && size != 19) || !(komi >= 0 && komi <= 20))
            throw new IllegalArgumentException();
        this.size = size;
        this.komi = komi;
        adjacent = new int[size * size][];
        for (int p = 0; p < adjacent.length; p++) {
            int[] neighbors = new int[4];
            int count = 0;
            if (p >= size) neighbors[count++] = p - size;
            if (p < adjacent.length - size) neighbors[count++] = p + size;
            if (p % size > 0) neighbors[count++] = p - 1;
            if (p % size < size - 1) neighbors[count++] = p + 1;
            adjacent[p] = Arrays.copyOf(neighbors, count);
        }
        history.add(new Position(new byte[size * size], PASS, 0, 0));
    }

    // Positions are immutable. A variation owns its history list, including the
    // original prefix needed to enforce superko, but never inherits dead marks.
    private Game(Game source, int move) {
        size = source.size;
        komi = source.komi;
        adjacent = source.adjacent;
        history.addAll(source.history.subList(0, move + 1));
    }

    Game through(int move) {
        if (move < 0 || move > moves()) throw new IllegalArgumentException();
        return new Game(this, move);
    }

    boolean finished() { return phase == Phase.FINISHED || phase == Phase.RESIGNED; }

    int moves() { return history.size() - 1; }
    int turn() { return moves() % 2 == 0 ? BLACK : WHITE; }
    private Position current() { return history.get(moves()); }
    int last() { return current().last; }
    int at(int p) { return current().stones[p]; }
    int taken(int side) { return side == BLACK ? current().blackTaken : current().whiteTaken; }
    boolean counting() { return phase == Phase.MARK || phase == Phase.FINISHED; }

    private static final class Group {
        final BitSet points = new BitSet();
        boolean liberty;
        int borders;
    }

    private Group group(byte[] stones, int start) {
        Group result = new Group();
        int[] queue = new int[stones.length];
        int end = 1;
        queue[0] = start;
        result.points.set(start);
        for (int i = 0; i < end; i++) {
            for (int p : adjacent[queue[i]]) {
                if (stones[p] == stones[start]) {
                    if (!result.points.get(p)) {
                        result.points.set(p);
                        queue[end++] = p;
                    }
                } else if (stones[p] == 0) result.liberty = true;
                else result.borders |= stones[p];
            }
        }
        return result;
    }

    String play(int p) {
        if (phase != Phase.PLAY) return "对局已暂停";
        if (p < 0 || p >= size * size || at(p) != 0) return "此处已有棋子";
        byte[] next = current().stones.clone();
        int side = turn(), captures = 0;
        next[p] = (byte) side;
        for (int q : adjacent[p]) {
            if (next[q] != 3 - side) continue;
            Group enemy = group(next, q);
            if (!enemy.liberty) {
                captures += enemy.points.cardinality();
                enemy.points.stream().forEach(i -> next[i] = 0);
            }
        }
        if (!group(next, p).liberty) return "禁入点，落子后无气";
        for (Position pos : history) {
            if (Arrays.equals(next, pos.stones)) return "打劫或全局同形，不能在这里落子";
        }
        history.add(new Position(next, p, taken(BLACK) + (side == BLACK ? captures : 0),
                taken(WHITE) + (side == WHITE ? captures : 0)));
        return null;
    }

    void pass() { pass(true); }

    void pass(boolean countAfterTwo) {
        if (phase != Phase.PLAY) return;
        boolean second = moves() > 0 && last() == PASS;
        history.add(new Position(current().stones, PASS, taken(BLACK), taken(WHITE)));
        if (countAfterTwo && second) phase = Phase.MARK;
    }

    void undo() {
        if (phase == Phase.PLAY && moves() > 0) history.remove(moves());
    }

    void resumePlay() {
        if (phase != Phase.MARK) return;
        dead.clear();
        phase = Phase.PLAY;
        undo();
        undo();
    }

    void toggleDead(int p) {
        if (phase == Phase.MARK && at(p) != 0) dead.xor(group(current().stones, p).points);
    }

    static final class Score {
        final byte[] area;
        final int black;
        final double white;
        Score(byte[] area, int black, double white) {
            this.area = area;
            this.black = black;
            this.white = white;
        }
        String result() {
            if (black == white) return "和棋";
            return (black > white ? "黑胜 " : "白胜 ") + number(Math.abs(black - white)) + " 目";
        }
    }

    String result() {
        if (phase == Phase.RESIGNED) return turn() == BLACK ? "白方胜" : "黑方胜";
        return score().result();
    }

    static String number(double value) {
        return value == (int)value ? String.valueOf((int)value) : String.valueOf(value);
    }

    Score score() {
        byte[] stones = current().stones.clone();
        dead.stream().forEach(p -> stones[p] = 0);
        byte[] area = stones.clone();
        BitSet visited = new BitSet();
        for (int p = 0; p < stones.length; p++) {
            if (stones[p] != 0 || visited.get(p)) continue;
            Group empty = group(stones, p);
            visited.or(empty.points);
            if (empty.borders == BLACK || empty.borders == WHITE)
                empty.points.stream().forEach(i -> area[i] = (byte)empty.borders);
        }
        int black = 0, white = 0;
        for (int side : area) {
            if (side == BLACK) black++;
            if (side == WHITE) white++;
        }
        return new Score(area, black, white + komi);
    }

    byte[] encode() {
        try {
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            DataOutputStream out = new DataOutputStream(buffer);
            out.writeInt(1);
            out.writeInt(size);
            out.writeDouble(komi);
            out.writeInt(moves());
            for (int i = 1; i < history.size(); i++) out.writeShort(history.get(i).last);
            out.writeUTF(phase.name());
            out.write(dead.toByteArray());
            return buffer.toByteArray();
        } catch (IOException impossible) { throw new AssertionError(impossible); }
    }

    static Game decode(byte[] data) throws IOException {
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(data));
        if (in.readInt() != 1) throw new IOException();
        Game game = new Game(in.readInt(), in.readDouble());
        int count = in.readInt();
        if (count < 0 || count > in.available() / 2) throw new IOException();
        for (int i = 0; i < count; i++) {
            int p = in.readShort();
            if (game.phase != Phase.PLAY) throw new IOException();
            if (p == PASS) game.pass();
            else if (game.play(p) != null) throw new IOException();
        }
        Phase phase = Phase.valueOf(in.readUTF());
        if (game.counting() != (phase == Phase.MARK || phase == Phase.FINISHED)) throw new IOException();
        game.phase = phase;
        byte[] marks = new byte[in.available()];
        in.readFully(marks);
        game.dead.or(BitSet.valueOf(marks));
        if (game.dead.length() > game.size * game.size) throw new IOException();
        return game;
    }
}

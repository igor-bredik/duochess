package app.duochess.core;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Standalone regression test; compile alongside app/duochess/core and run its main method. */
public final class MidgameBoardTest {
    private static final BoardGeom BOARD = new BoardGeom(0.7f, 447, 67.67f);
    private static final Position MIDGAME = Position.fromFen(
            "r1b2r1k/ppp2ppB/1b1p1q2/6NQ/3n4/4B2P/PPP2PP1/RN3RK1 w - - 0 1");

    private static Frame screen(Position position, boolean obscureScanLines) {
        return new Frame() {
            public int width() { return 540; }
            public int height() { return 1200; }
            public int rgb(int x, int y) {
                float file = (x - BOARD.x0) / BOARD.sq, rank = (y - BOARD.y0) / BOARD.sq;
                if (rank < 0 || rank >= 8 || file >= 8) return 0x142125;
                int col = Math.max(0, (int) file), row = (int) rank;
                float u = file - col, v = rank - row;
                int piece = position.b[Vision.chessSquare(row, col, true)];
                if (piece != 0 && Math.abs(u - 0.5f) < 0.20f && Math.abs(v - 0.5f) < 0.25f) {
                    int brightness = (piece > 0 ? 180 : 90) + 8 * Math.abs(piece);
                    return brightness * 0x010101;
                }
                // A horizontal separator interrupts every vertical scan without covering the rings.
                if (obscureScanLines && row == 3 && v < 0.14f) return 0x776655;
                return ((row + col) % 2 == 0) ? 0x26373e : 0x142125;
            }
        };
    }

    private static void require(boolean condition, String detail) {
        if (!condition) throw new AssertionError(detail);
    }

    public static void main(String[] args) {
        Frame initial = screen(Position.initial(), false);
        Calibration pieces = Calibration.build(initial, BOARD, true, Position.initial(), null);
        Frame clear = screen(MIDGAME, false);
        BoardGeom above = new BoardGeom(0.7f, 379, 67.67f);
        BoardGeom below = new BoardGeom(BOARD.x0, BOARD.y0 + BOARD.sq, BOARD.sq);
        require(!Vision.looksLikeBoard(clear, above), "accepted the reported one-rank shift");
        require(!Vision.looksLikeBoard(clear, below), "accepted a board one rank too low");
        require(BOARD.near(Vision.findBoard(clear)), "failed to locate all eight ranks");
        require(BOARD.near(Vision.alignRows(clear, below)), "failed to recover the lower guess");

        Frame obscured = screen(MIDGAME, true);
        require(Vision.findBoard(obscured) == null, "fixture should require saved geometry");
        Tracker tracker = new Tracker(new Tracker.Listener() {
            public void onPosition(Tracker t) {}
            public void onStatus(String status) {}
            public void onCalibrated(Calibration c, List<BoardGeom> boards) {}
            public void onNotice(String message) { throw new AssertionError(message); }
        });
        tracker.setSaved(pieces, Collections.singletonList(above));
        tracker.requestRead(true);
        tracker.process(obscured, 1);
        require(BOARD.near(tracker.state().geom), "stale saved geometry was not corrected");
        require(Arrays.equals(MIDGAME.b, tracker.state().current().b), tracker.state().current().toFen());
    }
}

package mn.galtogoo.home;

import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.Arrays;

/**
 * Unpacks the beginning of an LZMA stream, which Android has no code for.
 *
 * This is the plain LZMA1 algorithm with the fixed settings of lzip files (lc=3, lp=0, pb=2), without their 6-byte
 * header. The result is written into a buffer that also serves as the dictionary. A buffer that is mapped to a file
 * keeps the 55 MB out of the tablet's small memory.
 */
final class Lzma {

    private static final int MATCH_MIN = 2;
    private static final int FIRST_SLOT_WITH_ALIGN = 14;

    private final InputStream in;
    private final byte[] input = new byte[1 << 16];
    private int inputPosition;
    private int inputLength;

    private int range = -1;
    private int code;

    private final char[] isMatch = fresh(12 << 4);
    private final char[] isRep = fresh(12);
    private final char[] isRepG0 = fresh(12);
    private final char[] isRepG1 = fresh(12);
    private final char[] isRepG2 = fresh(12);
    private final char[] isRep0Long = fresh(12 << 4);
    private final char[] literals = fresh(0x300 << 3);
    private final char[] slots = fresh(4 << 6);
    private final char[] distances = fresh(1 + 128 - FIRST_SLOT_WITH_ALIGN);
    private final char[] align = fresh(1 << 4);
    private final char[] matchLengths = fresh(LENGTHS);
    private final char[] repLengths = fresh(LENGTHS);

    /** One length coder: two choices, then 4 x 8 short, 4 x 8 middle and 256 long lengths. */
    private static final int SHORT = 2;
    private static final int MIDDLE = SHORT + (4 << 3);
    private static final int LONG = MIDDLE + (4 << 3);
    private static final int LENGTHS = LONG + 256;

    /** Told now and then how much of the buffer is full. */
    interface Progress {
        void unpacked(int bytes);
    }

    private Lzma(InputStream in) {
        this.in = in;
    }

    /** Reads from the stream until the buffer is full. */
    static void unpack(InputStream in, ByteBuffer out, Progress progress) throws IOException {
        new Lzma(in).run(out, out.capacity(), progress);
    }

    private void run(ByteBuffer out, int size, Progress progress) throws IOException {
        next(); // always 0
        for (int i = 0; i < 4; i++) {
            code = code << 8 | next();
        }
        int position = 0;
        int state = 0;
        int rep0 = 0;
        int rep1 = 0;
        int rep2 = 0;
        int rep3 = 0;
        int nextReport = 0;
        while (position < size) {
            if (position >= nextReport) {
                progress.unpacked(position);
                nextReport += 1 << 18;
            }
            int posState = position & 3;
            if (bit(isMatch, (state << 4) + posState) == 0) {
                int previous = position == 0 ? 0 : out.get(position - 1) & 0xFF;
                int expected = state < 7 ? -1 : out.get(position - rep0 - 1) & 0xFF;
                out.put(position++, (byte) literal((previous >>> 5) * 0x300, expected));
                state = state < 4 ? 0 : state < 10 ? state - 3 : state - 6;
                continue;
            }
            int length;
            if (bit(isRep, state) == 0) {
                rep3 = rep2;
                rep2 = rep1;
                rep1 = rep0;
                length = length(matchLengths, posState);
                rep0 = distance(Math.min(length, 3));
                state = state < 7 ? 7 : 10;
            } else {
                if (bit(isRepG0, state) == 0) {
                    if (bit(isRep0Long, (state << 4) + posState) == 0) {
                        check(rep0 >= 0 && rep0 < position);
                        out.put(position, out.get(position - rep0 - 1));
                        position++;
                        state = state < 7 ? 9 : 11;
                        continue;
                    }
                } else {
                    int distance;
                    if (bit(isRepG1, state) == 0) {
                        distance = rep1;
                    } else {
                        if (bit(isRepG2, state) == 0) {
                            distance = rep2;
                        } else {
                            distance = rep3;
                            rep3 = rep2;
                        }
                        rep2 = rep1;
                    }
                    rep1 = rep0;
                    rep0 = distance;
                }
                length = length(repLengths, posState);
                state = state < 7 ? 8 : 11;
            }
            check(rep0 >= 0 && rep0 < position); // also catches the end mark, which must not come this early
            int end = Math.min(size, position + length + MATCH_MIN);
            while (position < end) {
                out.put(position, out.get(position - rep0 - 1));
                position++;
            }
        }
        progress.unpacked(size);
    }

    /** One byte, guessed from the byte that stood at the last used distance if there is one (-1 if not). */
    private int literal(int table, int expected) throws IOException {
        int symbol = 1;
        if (expected >= 0) {
            do {
                int guess = expected >>> 7 & 1;
                expected <<= 1;
                int bit = bit(literals, table + (1 + guess << 8) + symbol);
                symbol = symbol << 1 | bit;
                if (bit != guess) {
                    break;
                }
            } while (symbol < 0x100);
        }
        while (symbol < 0x100) {
            symbol = symbol << 1 | bit(literals, table + symbol);
        }
        return symbol;
    }

    /** The length of a match, less MATCH_MIN. */
    private int length(char[] table, int posState) throws IOException {
        if (bit(table, 0) == 0) {
            return tree(table, SHORT + (posState << 3), 3);
        }
        if (bit(table, 1) == 0) {
            return 8 + tree(table, MIDDLE + (posState << 3), 3);
        }
        return 16 + tree(table, LONG, 8);
    }

    private int distance(int lengthState) throws IOException {
        int slot = tree(slots, lengthState << 6, 6);
        if (slot < 4) {
            return slot;
        }
        int bits = (slot >>> 1) - 1;
        int distance = (2 | slot & 1) << bits;
        if (slot < FIRST_SLOT_WITH_ALIGN) {
            return distance + reverseTree(distances, distance - slot, bits);
        }
        int direct = 0;
        for (int i = bits - 4; i > 0; i--) {
            range >>>= 1;
            code -= range;
            int borrow = code >> 31; // the code is always below the range, so the top bit shows "was smaller"
            code += range & borrow;
            direct = (direct << 1) + 1 + borrow;
            normalize();
        }
        return distance + (direct << 4) + reverseTree(align, 0, 4);
    }

    private int tree(char[] table, int start, int bits) throws IOException {
        int symbol = 1;
        for (int i = 0; i < bits; i++) {
            symbol = symbol << 1 | bit(table, start + symbol);
        }
        return symbol - (1 << bits);
    }

    private int reverseTree(char[] table, int start, int bits) throws IOException {
        int node = 1;
        int symbol = 0;
        for (int i = 0; i < bits; i++) {
            int bit = bit(table, start + node);
            node = node << 1 | bit;
            symbol |= bit << i;
        }
        return symbol;
    }

    private int bit(char[] table, int index) throws IOException {
        int probability = table[index];
        int bound = (range >>> 11) * probability;
        int bit;
        if ((code ^ Integer.MIN_VALUE) < (bound ^ Integer.MIN_VALUE)) { // compared as unsigned numbers
            range = bound;
            table[index] = (char) (probability + (2048 - probability >>> 5));
            bit = 0;
        } else {
            range -= bound;
            code -= bound;
            table[index] = (char) (probability - (probability >>> 5));
            bit = 1;
        }
        if ((range & 0xFF000000) == 0) {
            normalize();
        }
        return bit;
    }

    private void normalize() throws IOException {
        if ((range & 0xFF000000) == 0) {
            range <<= 8;
            code = code << 8 | next();
        }
    }

    private int next() throws IOException {
        if (inputPosition == inputLength) {
            inputLength = in.read(input);
            inputPosition = 0;
            if (inputLength <= 0) {
                inputLength = 0;
                throw new EOFException("the packed file ends too early");
            }
        }
        return input[inputPosition++] & 0xFF;
    }

    private static void check(boolean fine) throws IOException {
        if (!fine) {
            throw new IOException("the packed file is damaged");
        }
    }

    private static char[] fresh(int size) {
        char[] table = new char[size];
        Arrays.fill(table, (char) 1024);
        return table;
    }
}

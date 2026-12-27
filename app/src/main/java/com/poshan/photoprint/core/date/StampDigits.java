package com.poshan.photoprint.core.date;

import java.util.HashMap;
import java.util.Map;
import java.util.Locale;

/** Independent fallback for high-contrast DD/MM/YYYY stamps on a dark camera banner. */
public final class StampDigits {
    private StampDigits() {}

    // Normalized 7 x 9 ink-density features averaged over sans-serif glyphs 0–9 and slash.
    private static final String[] SHAPES = {
        "058884048102937400067830005893000588300058650007638204920489720",
        "013643366785432136443002544300254430025443002544300254445555799",
        "378874043003840000185000049200049400058200067100067211118999999",
        "378874032003940000294013585002456720000178110007863114944799730",
        "000285000178500163650154065046216517644774444487400006500000650",
        "398888547000005700000587764011114850000068110007853115934798730",
        "026887118400215600000856774097212858300058750005838203840489830",
        "888889800001840001660000482000174000048100018400003810000660000",
        "058884057001945700084177476026457617400177830005967102850589840",
        "058874057102838300067750006838656880133167100018422127701898510",
        "000018600005810002930000860000581000294000067000029200007600000"
    };

    public static String read(int[] pixels, int width, int height) {
        if (width < 64 || height < 8 || (long)width * height != pixels.length) return null;
        byte[] gray = new byte[pixels.length];
        for (int i = 0; i < pixels.length; i++) {
            int c = pixels[i];
            gray[i] = (byte)(((c >> 16 & 255) + 2 * (c >> 8 & 255) + (c & 255)) / 4);
        }
        Map<String, Integer> votes = new HashMap<>();
        for (int level : new int[]{115, 125, 135, 145, 155, 165, 175}) {
            Map<String, Integer> pass = new HashMap<>();
            // Ignore the left-side map and icons when locating rows of text.
            scan(gray, width, height, width * 34 / 100, width * 87 / 100, level, pass);
            scan(gray, width, height, width / 12, width * 2 / 3, level, pass);
            for (String date : pass.keySet()) votes.put(date, votes.containsKey(date) ? votes.get(date) + 1 : 1);
        }
        String best = null;
        int most = 1;
        for (Map.Entry<String, Integer> vote : votes.entrySet()) {
            if (vote.getValue() > most) {
                most = vote.getValue();
                best = vote.getKey();
            } else if (vote.getValue() == most) best = null;
        }
        return best;
    }

    private static void scan(byte[] gray, int w, int h, int left, int right, int level, Map<String, Integer> pass) {
        int start = -1;
        for (int y = 0; y <= h; y++) {
            int bright = 0;
            if (y < h) for (int x = left; x < right; x++) {
                if ((gray[y*w+x] & 255) >= level) bright++;
            }
            if (bright > (right-left) / 24) {
                if (start < 0) start = y;
            } else if (start >= 0) {
                int height = y-start;
                if (height >= 6 && height <= w / 10)
                    readLine(gray, w, start, y, level, pass);
                start = -1;
            }
        }
    }

    private static void readLine(byte[] gray, int w, int top, int bottom, int level, Map<String, Integer> pass) {
        int start = -1, n = 0, end = 0;
        int[] sequence = new int[10];
        int h = bottom - top;
        for (int x = 0; x <= w; x++) {
            boolean ink = false;
            if (x < w) for (int y = top; y < bottom; y++) {
                if ((gray[y*w+x] & 255) >= level) { ink = true; break; }
            }
            if (ink) {
                if (start < 0) start = x;
            } else if (start >= 0) {
                if (start-end > h * .65) n = 0;
                int digit = x-start > h || x-start < 2 ? -1 : classify(gray, w, start, x, top, bottom, level);
                start = -1;
                end = x;
                if (digit < 0) { n = 0; continue; }
                if (n == 10) {
                    System.arraycopy(sequence, 1, sequence, 0, 9);
                    n--;
                }
                sequence[n++] = digit;
                if (n != 10 || sequence[2] != 10 || sequence[5] != 10) continue;
                int day = 10*sequence[0]+sequence[1];
                int month = 10*sequence[3]+sequence[4];
                int year = 1000*sequence[6]+100*sequence[7]+10*sequence[8]+sequence[9];
                if (day < 1 || day > 31 || month < 1 || month > 12 || year < 1900 || year > 2199) continue;
                boolean valid = true;
                for (int j = 0; j < 10; j++) if (j != 2 && j != 5 && sequence[j] >= 10) valid = false;
                if (valid) pass.put(String.format(Locale.US, "%02d/%02d/%04d", day, month, year), 1);
            }
        }
    }

    private static int classify(byte[] gray, int w, int left, int right, int top, int bottom, int level) {
        int height = bottom-top;
        int width = right-left;
        // A narrow "1" and "/" often share only three columns after JPEG compression.
        // The diagonal stroke moves left while a one's stem stays on the right.
        if (width <= height * .53) {
            double upper = 0, lower = 0, topMass = 0, bottomMass = 0;
            int rows = 0;
            for (int y = 0; y < height; y++) {
                boolean any = false;
                for (int x = 0; x < width; x++) {
                    int val = (gray[(top+y)*w+left+x] & 255) - level + 35;
                    if (val <= 0) continue;
                    any = true;
                    if (y < height/3) { upper += val*x; topMass += val; }
                    if (y >= height*2/3) { lower += val*x; bottomMass += val; }
                }
                if (any) rows++;
            }
            if (rows < .72*height || topMass == 0 || bottomMass == 0) return -1;
            double dx = upper/topMass - lower/bottomMass;
            if (dx > .27*(width-1)) return 10;
            if (lower/bottomMass > .58*(width-1) && dx < .1*width) return 1;
        }
        double[] ink = new double[63];
        // Integrate fractional pixels so a narrow digit can straddle two feature cells.
        for (int y = 0; y < height; y++) for (int x = 0; x < width; x++) {
            int val = (gray[(top+y)*w+left+x] & 255) - level + 65;
            if (val <= 0) continue;
            for (int row = y*9/height; row*height < (y+1)*9; row++) {
                int dy = Math.min((row+1)*height, (y+1)*9) - Math.max(row*height,y*9);
                for (int col = x*7/width; col*width < (x+1)*7; col++) {
                    int dx = Math.min((col+1)*width,(x+1)*7) - Math.max(col*width,x*7);
                    ink[row*7+col] += val*dx*dy;
                }
            }
        }
        int best = -1;
        double score = .36;
        for (int d = 0; d < SHAPES.length; d++) {
            double sum = 0, squares = 0, on = 0, total = 0, overlap = 0;
            for (int i = 0; i < ink.length; i++) {
                double value = ink[i], ref = SHAPES[d].charAt(i)-'0';
                sum += value;
                squares += value*value;
                on += ref;
                total += ref*ref;
                overlap += value*ref;
            }
            double corr = (overlap - sum*on/63) / Math.sqrt((squares-sum*sum/63)*(total-on*on/63));
            if (corr > score) { score = corr; best = d; }
        }
        return best;
    }
}

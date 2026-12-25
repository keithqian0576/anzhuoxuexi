package com.pg6114.island;

import java.util.ArrayList;
import java.util.List;

public final class Scoring {
    public static final int MAX_RETRIES = 10;
    public static final int LEARN_ROUNDS = 10;

    public static final class Result {
        public final int score, stars;
        public final boolean pass;
        public final String heard, std;
        Result(int score, int stars, boolean pass, String heard, String std) {
            this.score = score; this.stars = stars; this.pass = pass;
            this.heard = heard; this.std = std;
        }
    }

    public static int starsOf(int score) {
        if (score < 60) return 0;
        if (score < 80) return 1;
        if (score < 90) return 2;
        return 3;
    }

    public static String norm(String s) {
        if (s == null) return "";
        StringBuilder b = new StringBuilder();
        for (char c : s.toLowerCase().toCharArray()) {
            if (Character.isLetterOrDigit(c)) b.append(c);
            else if (c >= 0x4e00 && c <= 0x9fff) b.append(c);
        }
        return b.toString();
    }

    public static int similarity(String a, String b) {
        String x = norm(a), y = norm(b);
        if (x.isEmpty() && y.isEmpty()) return 0;
        if (x.isEmpty() || y.isEmpty()) return 0;
        if (x.equals(y)) return 100;
        int d = levenshtein(x, y);
        int base = (int) Math.round(100.0 * (Math.max(x.length(), y.length()) - d) / Math.max(x.length(), y.length()));
        if (x.contains(y) || y.contains(x)) base = Math.max(base, 92);
        return Math.max(0, Math.min(100, base));
    }

    static int levenshtein(String a, String b) {
        int[] prev = new int[b.length() + 1];
        int[] cur = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) prev[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            cur[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                cur[j] = Math.min(Math.min(cur[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost);
            }
            System.arraycopy(cur, 0, prev, 0, cur.length);
        }
        return prev[b.length()];
    }

    public static List<String> standards(Vocab.Word w, String kind) {
        List<String> out = new ArrayList<>();
        if (kind.equals("en")) {
            out.add(w.en);
        } else {
            out.add(w.zhMain());
            for (String a : w.alts) if (a != null && !a.trim().isEmpty()) out.add(a.trim());
        }
        return out;
    }

    public static Result rate(String heard, Vocab.Word w, String kind) {
        List<String> stds = standards(w, kind);
        String std = stds.isEmpty() ? "" : stds.get(0);
        int best = 0;
        for (String s : stds) best = Math.max(best, similarity(heard, s));
        if (best < 90) {
            String h = norm(heard);
            for (String s : stds) {
                String ns = norm(s);
                if (!h.isEmpty() && !ns.isEmpty() && (h.contains(ns) || ns.contains(h))) {
                    best = Math.max(best, 93);
                }
            }
        }
        int stars = starsOf(best);
        return new Result(best, stars, best >= 90, heard == null ? "" : heard, std);
    }
}

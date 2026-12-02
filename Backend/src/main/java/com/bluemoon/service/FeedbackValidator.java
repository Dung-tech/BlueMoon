package com.bluemoon.service;

import com.bluemoon.domain.PhanAnh;
import com.bluemoon.dto.FieldIssue;
import com.bluemoon.dto.Requests.PhanAnhRequest;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Kiểm tra biểu mẫu phản ánh theo luật cố định (không cần AI): trường bắt buộc, độ dài, ký tự lặp, từ lặp,
 * đường dẫn rác, tỷ lệ chữ. Hàm thuần túy nên kiểm thử bằng bảng được. Mọi lỗi được gom theo từng trường.
 * Rule-based feedback validation (no AI needed): required fields, length, repeated characters / words, link spam,
 * letter ratio. Pure function so it can be table-tested; all problems are collected per field.
 */
public final class FeedbackValidator {
    public static final int TITLE_MIN = 5;
    public static final int TITLE_MAX = 200;
    public static final int BODY_MIN = 20;
    public static final int BODY_MAX = 2000;
    public static final int BODY_MIN_WORDS = 4;
    public static final int MAX_LINKS = 1;
    public static final int MAX_AGE_DAYS = 365;

    private static final Pattern REPEAT_TITLE = Pattern.compile("(.)\\1{5,}", Pattern.DOTALL);
    private static final Pattern REPEAT_BODY = Pattern.compile("(.)\\1{7,}", Pattern.DOTALL);
    private static final Pattern REPEAT_WORD_RUN = Pattern.compile("\\b(\\p{L}+)(\\s+\\1\\b){3,}",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE | Pattern.UNICODE_CHARACTER_CLASS);
    private static final Pattern LINK = Pattern.compile(
            "(https?://|ftp://|www\\.)\\S+|\\b[a-z0-9-]+\\.(com|net|org|info|biz|xyz|top|club|online|site|shop|vip|ru|cn|tk|ml|ga|cf|io|me|vn)\\b(/\\S*)?",
            Pattern.CASE_INSENSITIVE);

    private FeedbackValidator() {
    }

    /** Chuẩn hóa khoảng trắng để so sánh trùng lặp / whitespace-normalised text for duplicate detection. */
    public static String normalize(String s) {
        return s == null ? "" : s.strip().replaceAll("\\s+", " ");
    }

    public static <E extends Enum<E>> E parseEnum(Class<E> type, String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return Enum.valueOf(type, value.strip());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public static List<FieldIssue> validate(PhanAnhRequest r, LocalDate today) {
        List<FieldIssue> out = new ArrayList<>();
        // --- danh mục, vị trí ---
        if (r.danhMuc() == null || r.danhMuc().isBlank()) {
            out.add(new FieldIssue("danhMuc", "REQUIRED", "Vui lòng chọn danh mục phản ánh"));
        } else if (parseEnum(PhanAnh.DanhMuc.class, r.danhMuc()) == null) {
            out.add(new FieldIssue("danhMuc", "INVALID", "Danh mục không hợp lệ"));
        }
        if (r.viTri() == null || r.viTri().isBlank()) {
            out.add(new FieldIssue("viTri", "REQUIRED", "Vui lòng chọn vị trí xảy ra sự việc"));
        } else if (parseEnum(PhanAnh.ViTri.class, r.viTri()) == null) {
            out.add(new FieldIssue("viTri", "INVALID", "Vị trí không hợp lệ"));
        }
        // --- tiêu đề ---
        String title = normalize(r.tieuDe());
        if (title.isEmpty()) {
            out.add(new FieldIssue("tieuDe", "REQUIRED", "Vui lòng nhập tiêu đề"));
        } else if (title.length() < TITLE_MIN) {
            out.add(new FieldIssue("tieuDe", "TOO_SHORT", "Tiêu đề quá ngắn, cần tối thiểu " + TITLE_MIN + " ký tự"));
        } else if (title.length() > TITLE_MAX) {
            out.add(new FieldIssue("tieuDe", "TOO_LONG", "Tiêu đề quá dài, tối đa " + TITLE_MAX + " ký tự"));
        } else if (REPEAT_TITLE.matcher(title).find()) {
            out.add(new FieldIssue("tieuDe", "REPEATED_CHARS", "Tiêu đề lặp một ký tự quá nhiều lần, hãy mô tả ngắn gọn bằng câu chữ rõ ràng"));
        } else if (!hasLetter(title)) {
            out.add(new FieldIssue("tieuDe", "NO_LETTERS", "Tiêu đề phải có chữ, không chỉ gồm số hoặc ký hiệu"));
        } else if (countLinks(title) > 0) {
            out.add(new FieldIssue("tieuDe", "LINK", "Tiêu đề không được chứa đường dẫn"));
        }
        // --- nội dung ---
        String body = normalize(r.noiDung());
        if (body.isEmpty()) {
            out.add(new FieldIssue("noiDung", "REQUIRED", "Vui lòng mô tả nội dung phản ánh"));
        } else if (body.length() < BODY_MIN) {
            out.add(new FieldIssue("noiDung", "TOO_SHORT", "Nội dung quá ngắn, hãy mô tả cụ thể (tối thiểu " + BODY_MIN + " ký tự)"));
        } else if (body.length() > BODY_MAX) {
            out.add(new FieldIssue("noiDung", "TOO_LONG", "Nội dung quá dài, tối đa " + BODY_MAX + " ký tự"));
        } else {
            String issue = bodyProblem(body);
            if (issue != null) out.add(new FieldIssue("noiDung", issue, bodyMessage(issue)));
        }
        // --- ngày xảy ra (tùy chọn) ---
        if (r.ngayXayRa() != null && !r.ngayXayRa().isBlank()) {
            try {
                LocalDate d = LocalDate.parse(r.ngayXayRa().strip());
                if (d.isAfter(today)) {
                    out.add(new FieldIssue("ngayXayRa", "FUTURE", "Ngày xảy ra không được ở tương lai"));
                } else if (d.isBefore(today.minusDays(MAX_AGE_DAYS))) {
                    out.add(new FieldIssue("ngayXayRa", "TOO_OLD", "Ngày xảy ra không quá " + MAX_AGE_DAYS + " ngày trước"));
                }
            } catch (DateTimeParseException e) {
                out.add(new FieldIssue("ngayXayRa", "INVALID", "Ngày không đúng định dạng (năm-tháng-ngày)"));
            }
        }
        return out;
    }

    private static String bodyProblem(String body) {
        String[] words = body.split(" ");
        if (words.length < BODY_MIN_WORDS) return "TOO_FEW_WORDS";
        if (REPEAT_BODY.matcher(body).find()) return "REPEATED_CHARS";
        if (REPEAT_WORD_RUN.matcher(body).find() || dominantWordRatio(words) >= 0.5) return "REPEATED_WORDS";
        if (countLinks(body) > MAX_LINKS) return "LINK_SPAM";
        if (letterRatio(body) < 0.5) return "LOW_QUALITY";
        if (distinctLetters(body) < 5) return "REPEATED_CHARS";
        return null;
    }

    private static String bodyMessage(String code) {
        return switch (code) {
            case "TOO_FEW_WORDS" -> "Nội dung quá ít từ, hãy viết thành câu (tối thiểu " + BODY_MIN_WORDS + " từ)";
            case "REPEATED_CHARS" -> "Nội dung lặp ký tự bất thường, hãy mô tả bằng câu chữ rõ ràng";
            case "REPEATED_WORDS" -> "Nội dung lặp lại cùng một từ quá nhiều, hãy mô tả cụ thể sự việc";
            case "LINK_SPAM" -> "Nội dung chứa quá nhiều đường dẫn (tối đa " + MAX_LINKS + ")";
            case "LOW_QUALITY" -> "Nội dung có quá nhiều số hoặc ký hiệu, hãy mô tả bằng chữ";
            default -> "Nội dung không hợp lệ";
        };
    }

    static int countLinks(String s) {
        Matcher m = LINK.matcher(s);
        int n = 0;
        while (m.find()) n++;
        return n;
    }

    private static boolean hasLetter(String s) {
        return s.codePoints().anyMatch(Character::isLetter);
    }

    private static long distinctLetters(String s) {
        return s.toLowerCase(Locale.ROOT).codePoints().filter(Character::isLetter).distinct().count();
    }

    private static double letterRatio(String s) {
        long visible = s.codePoints().filter(c -> !Character.isWhitespace(c)).count();
        long letters = s.codePoints().filter(Character::isLetter).count();
        return visible == 0 ? 0 : (double) letters / visible;
    }

    private static double dominantWordRatio(String[] words) {
        if (words.length < 8) return 0;
        Map<String, Integer> freq = new HashMap<>();
        int max = 0;
        for (String w : words) {
            int n = freq.merge(w.toLowerCase(Locale.ROOT), 1, Integer::sum);
            max = Math.max(max, n);
        }
        return (double) max / words.length;
    }
}
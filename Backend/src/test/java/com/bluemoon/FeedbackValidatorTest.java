package com.bluemoon;

import com.bluemoon.dto.FieldIssue;
import com.bluemoon.dto.Requests.PhanAnhRequest;
import com.bluemoon.service.FeedbackValidator;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

/**
 * Kiểm thử bảng cho luật kiểm tra phản ánh (hàm thuần túy, không cần Spring).
 * Table tests for the rule-based feedback validation (pure function, no Spring).
 */
class FeedbackValidatorTest {
    static final LocalDate TODAY = LocalDate.of(2026, 12, 2);
    static final String GOOD_BODY = "Đèn hành lang gần thang máy tầng 12 không sáng từ tối qua, rất khó đi lại.";

    static Stream<Arguments> cases() {
        return Stream.of(
                // tên ca,                        danhMuc,      viTri,         tiêu đề,                   nội dung,                    ngày,         lỗi mong đợi
                arguments("hợp lệ",               "KY_THUAT",   "HANH_LANG",   "Đèn hành lang bị hỏng",   GOOD_BODY,                   null,         Set.of()),
                arguments("hợp lệ có ngày",       "VE_SINH",    "SANH_CHUNG",  "Sảnh có rác chưa dọn",    GOOD_BODY,                   "2026-12-01", Set.of()),
                arguments("thiếu tất cả",         null,         null,          null,                      null,                        null,
                        Set.of("danhMuc:REQUIRED", "viTri:REQUIRED", "tieuDe:REQUIRED", "noiDung:REQUIRED")),
                arguments("toàn khoảng trắng",    "  ",         " ",           "   ",                     "      ",                    null,
                        Set.of("danhMuc:REQUIRED", "viTri:REQUIRED", "tieuDe:REQUIRED", "noiDung:REQUIRED")),
                arguments("danh mục sai",         "SPAM",       "HANH_LANG",   "Đèn hành lang bị hỏng",   GOOD_BODY,                   null,         Set.of("danhMuc:INVALID")),
                arguments("vị trí sai",           "KY_THUAT",   "MAT_TRANG",   "Đèn hành lang bị hỏng",   GOOD_BODY,                   null,         Set.of("viTri:INVALID")),
                arguments("tiêu đề quá ngắn",     "KY_THUAT",   "HANH_LANG",   "Đèn",                     GOOD_BODY,                   null,         Set.of("tieuDe:TOO_SHORT")),
                arguments("tiêu đề quá dài",      "KY_THUAT",   "HANH_LANG",   "Đèn hỏng ".repeat(30),    GOOD_BODY,                   null,         Set.of("tieuDe:TOO_LONG")),
                arguments("tiêu đề lặp ký tự",    "KY_THUAT",   "HANH_LANG",   "aaaaaaaaaaaa",            GOOD_BODY,                   null,         Set.of("tieuDe:REPEATED_CHARS")),
                arguments("tiêu đề toàn số",      "KY_THUAT",   "HANH_LANG",   "12345 67890",             GOOD_BODY,                   null,         Set.of("tieuDe:NO_LETTERS")),
                arguments("tiêu đề có link",      "KY_THUAT",   "HANH_LANG",   "Xem www.spam-site.com",   GOOD_BODY,                   null,         Set.of("tieuDe:LINK")),
                arguments("nội dung quá ngắn",    "KY_THUAT",   "HANH_LANG",   "Đèn hành lang bị hỏng",   "Đèn hỏng rồi",              null,         Set.of("noiDung:TOO_SHORT")),
                arguments("nội dung quá dài",     "KY_THUAT",   "HANH_LANG",   "Đèn hành lang bị hỏng",   "Đèn không sáng. ".repeat(200), null,      Set.of("noiDung:TOO_LONG")),
                arguments("ít từ",                "KY_THUAT",   "HANH_LANG",   "Đèn hành lang bị hỏng",   "Khônggggsángggg-quálâu",    null,         Set.of("noiDung:TOO_FEW_WORDS")),
                arguments("nội dung lặp ký tự",   "KY_THUAT",   "HANH_LANG",   "Đèn hành lang bị hỏng",   "Đèn hành lang hỏng rồi!!!!!!!!!!!!", null,    Set.of("noiDung:REPEATED_CHARS")),
                arguments("nội dung lặp từ",      "KY_THUAT",   "HANH_LANG",   "Đèn hành lang bị hỏng",   "hỏng hỏng hỏng hỏng hỏng hỏng hỏng", null,   Set.of("noiDung:REPEATED_WORDS")),
                arguments("từ chiếm đa số",       "KY_THUAT",   "HANH_LANG",   "Đèn hành lang bị hỏng",   "đèn đèn đèn đèn hỏng đèn đèn đèn", null,     Set.of("noiDung:REPEATED_WORDS")),
                arguments("một link vẫn được",    "KY_THUAT",   "HANH_LANG",   "Đèn hành lang bị hỏng",   GOOD_BODY + " Ảnh: https://imgur.com/abc", null, Set.of()),
                arguments("hai link là rác",      "KY_THUAT",   "HANH_LANG",   "Đèn hành lang bị hỏng",   GOOD_BODY + " http://a.xyz/1 http://b.top/2", null, Set.of("noiDung:LINK_SPAM")),
                arguments("nhiều số ký hiệu",     "KY_THUAT",   "HANH_LANG",   "Đèn hành lang bị hỏng",   "1234 5678 9012 3456 7890 !@#$ %^&* 1234", null, Set.of("noiDung:LOW_QUALITY")),
                arguments("ngày sai định dạng",   "KY_THUAT",   "HANH_LANG",   "Đèn hành lang bị hỏng",   GOOD_BODY,                   "02/12/2026", Set.of("ngayXayRa:INVALID")),
                arguments("ngày ở tương lai",     "KY_THUAT",   "HANH_LANG",   "Đèn hành lang bị hỏng",   GOOD_BODY,                   "2026-12-03", Set.of("ngayXayRa:FUTURE")),
                arguments("ngày quá cũ",          "KY_THUAT",   "HANH_LANG",   "Đèn hành lang bị hỏng",   GOOD_BODY,                   "2025-01-01", Set.of("ngayXayRa:TOO_OLD")),
                arguments("nhiều lỗi cùng lúc",   "",           "KHAC",        "!!!!!!!!",                "ok",                        "hôm qua",
                        Set.of("danhMuc:REQUIRED", "tieuDe:REPEATED_CHARS", "noiDung:TOO_SHORT", "ngayXayRa:INVALID")));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("cases")
    void validatesEachField(String name, String danhMuc, String viTri, String tieuDe, String noiDung, String ngay, Set<String> expected) {
        List<FieldIssue> issues = FeedbackValidator.validate(new PhanAnhRequest(danhMuc, viTri, tieuDe, noiDung, ngay), TODAY);
        Set<String> actual = issues.stream().map(i -> i.field() + ":" + i.code()).collect(Collectors.toSet());
        assertThat(actual).isEqualTo(expected);
        assertThat(issues).allSatisfy(i -> assertThat(i.message()).isNotBlank());
    }
}
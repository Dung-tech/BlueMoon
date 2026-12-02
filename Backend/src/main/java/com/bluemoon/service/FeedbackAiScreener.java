package com.bluemoon.service;

import com.bluemoon.dto.FieldIssue;
import com.bluemoon.dto.Requests.PhanAnhRequest;

import java.util.List;

/**
 * Điểm cắm tùy chọn cho mô hình ngôn ngữ (LLM) kiểm duyệt phản ánh. Hiện KHÔNG có bản cài đặt mặc định: hệ thống
 * chỉ dùng luật cố định trong {@link FeedbackValidator}. Muốn dùng, khai báo một bean cài đặt interface này; bean
 * chỉ chạy sau khi các luật cố định đã đạt và trả về danh sách lỗi theo trường (rỗng = hợp lệ).
 * Optional hook for an LLM-based screener. There is no default implementation: only the deterministic rules apply.
 * Provide a bean implementing this interface to plug one in; it runs after the rules pass and returns per-field issues.
 */
public interface FeedbackAiScreener {
    List<FieldIssue> screen(PhanAnhRequest draft);
}
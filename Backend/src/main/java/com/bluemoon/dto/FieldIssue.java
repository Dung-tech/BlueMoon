package com.bluemoon.dto;

/**
 * Một lỗi của một trường biểu mẫu: tên trường, mã lỗi máy đọc được, thông báo tiếng Việt cho người dùng.
 * One form-field problem: field name, machine-readable code, Vietnamese user message.
 */
public record FieldIssue(String field, String code, String message) {
}

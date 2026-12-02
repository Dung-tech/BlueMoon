package com.bluemoon.exception;

import com.bluemoon.dto.FieldIssue;
import org.springframework.http.HttpStatus;

import java.util.List;

/** Lỗi dữ liệu biểu mẫu (HTTP 422) kèm danh sách lỗi theo từng trường / form validation failure (HTTP 422) with per-field errors. */
public class ValidationApiException extends ApiException {
    private final transient List<FieldIssue> errors;

    public ValidationApiException(List<FieldIssue> errors) {
        super(HttpStatus.UNPROCESSABLE_ENTITY, "Dữ liệu chưa hợp lệ, vui lòng kiểm tra lại các trường được đánh dấu");
        this.errors = List.copyOf(errors);
    }

    public List<FieldIssue> getErrors() {
        return errors;
    }
}

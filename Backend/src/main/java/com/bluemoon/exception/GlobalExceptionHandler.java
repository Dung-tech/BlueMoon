package com.bluemoon.exception;

import com.bluemoon.dto.FieldIssue;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolation;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Chuẩn hóa lỗi thành JSON thống nhất / Uniform JSON error responses.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    public static Map<String, Object> body(HttpStatus status, String message, String path) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("timestamp", Instant.now().toString());
        m.put("status", status.value());
        m.put("error", status.getReasonPhrase());
        m.put("message", message);
        m.put("path", path);
        return m;
    }

    @ExceptionHandler(ValidationApiException.class)
    public ResponseEntity<Map<String, Object>> handleFieldErrors(ValidationApiException ex, HttpServletRequest req) {
        Map<String, Object> m = body(ex.getStatus(), ex.getMessage(), req.getRequestURI());
        m.put("errors", ex.getErrors());
        return ResponseEntity.status(ex.getStatus()).body(m);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<Map<String, Object>> handleTooLarge(MaxUploadSizeExceededException ex, HttpServletRequest req) {
        ValidationApiException v = new ValidationApiException(java.util.List.of(
                new com.bluemoon.dto.FieldIssue("tep", "FILE_TOO_LARGE", "Tệp quá lớn (tối đa 2 MB)")));
        return handleFieldErrors(v, req);
    }

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<Map<String, Object>> handleApi(ApiException ex, HttpServletRequest req) {
        return ResponseEntity.status(ex.getStatus()).body(body(ex.getStatus(), ex.getMessage(), req.getRequestURI()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleValidation(MethodArgumentNotValidException ex, HttpServletRequest req) {
        String msg = ex.getBindingResult().getFieldErrors().stream()
                .map(f -> f.getField() + ": " + f.getDefaultMessage())
                .collect(Collectors.joining("; "));
        // Giữ nguyên status 400 và `message` cũ, chỉ bổ sung `errors` theo từng ô để giao diện hiện lỗi ngay dưới ô nhập.
        // Keeps status 400 and the old `message`; adds per-field `errors` so forms can show them next to the input.
        Map<String, Object> m = body(HttpStatus.BAD_REQUEST, "Dữ liệu không hợp lệ - " + msg, req.getRequestURI());
        List<FieldIssue> issues = ex.getBindingResult().getFieldErrors().stream()
                .map(f -> new FieldIssue(f.getField(), f.getCode(), viMessage(f))).toList();
        m.put("errors", issues);
        return ResponseEntity.badRequest().body(m);
    }

    /** Thông báo tiếng Việt cho các ràng buộc Bean Validation thường gặp / Vietnamese text for common constraints. */
    static String viMessage(FieldError f) {
        Map<String, Object> attr = Map.of();
        try {
            attr = f.unwrap(ConstraintViolation.class).getConstraintDescriptor().getAttributes();
        } catch (RuntimeException ignored) {
            // không lấy được thuộc tính ràng buộc thì dùng thông báo chung
        }
        String code = f.getCode() == null ? "" : f.getCode();
        return switch (code) {
            case "NotBlank", "NotNull", "NotEmpty" -> "Vui lòng nhập thông tin này";
            case "Min", "DecimalMin" -> "Giá trị tối thiểu là " + attr.get("value");
            case "Max", "DecimalMax" -> "Giá trị tối đa là " + attr.get("value");
            case "Positive" -> "Giá trị phải lớn hơn 0";
            case "PositiveOrZero" -> "Giá trị không được âm";
            case "Email" -> "Địa chỉ email không hợp lệ";
            case "Pattern" -> "Định dạng chưa đúng";
            case "Size" -> {
                Object max = attr.get("max");
                Object rejected = f.getRejectedValue();
                boolean tooLong = max instanceof Integer mx && mx < Integer.MAX_VALUE && rejected != null && rejected.toString().length() > mx;
                yield tooLong ? "Tối đa " + max + " ký tự" : "Tối thiểu " + attr.get("min") + " ký tự";
            }
            default -> f.getDefaultMessage() == null ? "Giá trị không hợp lệ" : f.getDefaultMessage();
        };
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<Map<String, Object>> handleUnreadable(Exception ex, HttpServletRequest req) {
        return ResponseEntity.badRequest().body(body(HttpStatus.BAD_REQUEST, "Yêu cầu không đúng định dạng", req.getRequestURI()));
    }

    @ExceptionHandler({BadCredentialsException.class, DisabledException.class})
    public ResponseEntity<Map<String, Object>> handleBadCredentials(Exception ex, HttpServletRequest req) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(body(HttpStatus.UNAUTHORIZED, "Sai tên đăng nhập hoặc mật khẩu", req.getRequestURI()));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Map<String, Object>> handleDenied(AccessDeniedException ex, HttpServletRequest req) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(body(HttpStatus.FORBIDDEN, "Bạn không có quyền truy cập", req.getRequestURI()));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, Object>> handleIntegrity(DataIntegrityViolationException ex, HttpServletRequest req) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(body(HttpStatus.CONFLICT, "Dữ liệu bị trùng hoặc đang được tham chiếu", req.getRequestURI()));
    }
}

package com.bluemoon.service;

import com.bluemoon.dto.Responses.HoaDonRes;
import com.bluemoon.dto.Responses.ThanhToanRes;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Xuất Excel .xlsx bằng Apache POI / Excel export via Apache POI.
 */
@Service
public class ExcelExportService {
    private static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final DateTimeFormatter D = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    public byte[] invoices(List<HoaDonRes> rows) {
        String[] head = {"Mã hóa đơn", "Căn hộ", "Đợt thu", "Tổng tiền (đ)", "Đã thanh toán (đ)", "Còn nợ (đ)", "Trạng thái", "Hạn nộp"};
        return build("Hoa don", head, rows.size(), (row, i) -> {
            HoaDonRes h = rows.get(i);
            row.createCell(0).setCellValue(h.maHoaDon());
            row.createCell(1).setCellValue(h.soCan());
            row.createCell(2).setCellValue(h.dotThu());
            money(row, 3, h.tongTien());
            money(row, 4, h.daThanhToan());
            money(row, 5, h.conNo());
            row.createCell(6).setCellValue(h.trangThai().name());
            row.createCell(7).setCellValue(h.hanNop() == null ? "" : h.hanNop().format(D));
        });
    }

    public byte[] payments(List<ThanhToanRes> rows) {
        String[] head = {"Mã hóa đơn", "Căn hộ", "Đợt thu", "Số tiền (đ)", "Phương thức", "Mã giao dịch", "Người nộp", "Người ghi nhận", "Thời điểm (UTC)"};
        return build("Thanh toan", head, rows.size(), (row, i) -> {
            ThanhToanRes t = rows.get(i);
            row.createCell(0).setCellValue(t.maHoaDon());
            row.createCell(1).setCellValue(t.soCan());
            row.createCell(2).setCellValue(t.dotThu());
            money(row, 3, t.soTien());
            row.createCell(4).setCellValue(t.phuongThuc().name());
            row.createCell(5).setCellValue(t.maGiaoDich() == null ? "" : t.maGiaoDich());
            row.createCell(6).setCellValue(t.nguoiNop() == null ? "" : t.nguoiNop());
            row.createCell(7).setCellValue(t.nguoiGhiNhan() == null ? "" : t.nguoiGhiNhan());
            row.createCell(8).setCellValue(t.thoiDiem() == null ? "" : t.thoiDiem().format(DT));
        });
    }

    private interface RowWriter {
        void write(Row row, int index);
    }

    private static void money(Row row, int col, BigDecimal v) {
        row.createCell(col).setCellValue(v == null ? 0 : v.doubleValue());
    }

    private byte[] build(String sheetName, String[] head, int count, RowWriter writer) {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = wb.createSheet(sheetName);
            CellStyle headStyle = wb.createCellStyle();
            Font bold = wb.createFont();
            bold.setBold(true);
            headStyle.setFont(bold);
            Row h = sheet.createRow(0);
            for (int i = 0; i < head.length; i++) {
                Cell cell = h.createCell(i);
                cell.setCellValue(head[i]);
                cell.setCellStyle(headStyle);
            }
            for (int i = 0; i < count; i++) {
                writer.write(sheet.createRow(i + 1), i);
            }
            for (int i = 0; i < head.length; i++) {
                sheet.setColumnWidth(i, 20 * 256);
            }
            wb.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}

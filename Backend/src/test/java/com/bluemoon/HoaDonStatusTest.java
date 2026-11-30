package com.bluemoon;

import com.bluemoon.domain.HoaDon;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

/** Kiểm thử đơn vị trạng thái hóa đơn / Unit tests for invoice status transitions. */
class HoaDonStatusTest {

    private HoaDon invoice(String total, String paid) {
        HoaDon h = new HoaDon();
        h.setTongTien(new BigDecimal(total));
        h.setDaThanhToan(new BigDecimal(paid));
        h.capNhatTrangThai();
        return h;
    }

    @Test
    @DisplayName("Chưa nộp đồng nào -> CHUA_NOP")
    void unpaid() {
        HoaDon h = invoice("1000000", "0");
        assertThat(h.getTrangThai()).isEqualTo(HoaDon.TrangThai.CHUA_NOP);
        assertThat(h.getConNo()).isEqualByComparingTo("1000000");
    }

    @Test
    @DisplayName("Nộp một phần -> NOP_MOT_PHAN")
    void partial() {
        HoaDon h = invoice("1000000", "400000");
        assertThat(h.getTrangThai()).isEqualTo(HoaDon.TrangThai.NOP_MOT_PHAN);
        assertThat(h.getConNo()).isEqualByComparingTo("600000");
    }

    @Test
    @DisplayName("Nộp đủ -> DA_NOP, còn nợ = 0")
    void paid() {
        HoaDon h = invoice("1000000", "1000000");
        assertThat(h.getTrangThai()).isEqualTo(HoaDon.TrangThai.DA_NOP);
        assertThat(h.getConNo()).isEqualByComparingTo("0");
    }
}

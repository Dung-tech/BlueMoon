package com.bluemoon;

import com.bluemoon.domain.CanHo;
import com.bluemoon.service.ApartmentService;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

/** Quy tắc cấu trúc 30 tầng / 30-floor layout rule (bảng quyết định / decision table). */
class ApartmentRulesTest {

    @ParameterizedTest(name = "Tầng {0} -> {1}")
    @CsvSource({"1,KIOT", "2,DICH_VU", "5,DICH_VU", "6,CAN_HO", "17,CAN_HO", "29,CAN_HO", "30,PENTHOUSE"})
    void expectedTypeByFloor(int tang, CanHo.LoaiCan expected) {
        assertThat(ApartmentService.expectedType(tang)).isEqualTo(expected);
    }
}

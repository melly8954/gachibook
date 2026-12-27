package com.gachibook.common.export;

import com.gachibook.common.login.TemporaryPasswordGenerator;
import com.gachibook.common.time.ClockConfig;
import java.time.Instant;
import java.time.format.DateTimeFormatter;

/**
 * 내려받을 파일 (011 FR-005, research R8)
 *
 * @param password 열기 비밀번호. 저장하거나 로그에 남기지 않는다. 가린 파일이면 null
 */
public record ExportedFile(String name, byte[] content, String password) {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyyMMdd_HHmm")
            .withZone(ClockConfig.KST);

    /** 가린 값의 파일. 비밀번호가 없다 */
    public static ExportedFile masked(String listName, ExcelFile file, Instant now) {
        return new ExportedFile(listName + "_" + TIME.format(now) + ".xlsx", file.toBytes(), null);
    }

    /** 원본 값의 파일. 비밀번호는 만들 때마다 다르다 */
    public static ExportedFile original(String listName, ExcelFile file, Instant now) {
        String password = TemporaryPasswordGenerator.generate();
        return new ExportedFile(listName + "_원본_" + TIME.format(now) + ".xlsx", file.toEncryptedBytes(password),
                password);
    }

    @Override
    public String toString() {
        return "ExportedFile[가림]";
    }
}

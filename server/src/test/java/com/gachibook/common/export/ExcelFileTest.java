package com.gachibook.common.export;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.apache.poi.poifs.crypt.CipherAlgorithm;
import org.apache.poi.poifs.crypt.Decryptor;
import org.apache.poi.poifs.crypt.EncryptionInfo;
import org.apache.poi.poifs.crypt.EncryptionMode;
import org.apache.poi.poifs.crypt.HashAlgorithm;
import org.apache.poi.poifs.filesystem.POIFSFileSystem;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.util.DefaultTempFileCreationStrategy;
import org.apache.poi.util.TempFile;
import org.apache.poi.xssf.usermodel.XSSFRow;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** 내려받는 엑셀 파일 (011 FR-005, research R7) */
class ExcelFileTest {

    private static final String PASSWORD = "Open-this-file-1";

    private final ExcelFile file = new ExcelFile("회원", List.of("제목", "연락처", "인원", "빈칸"),
            List.of(Arrays.asList("=1+1", "01012345678", 3, null)));

    @AfterEach
    void resetTempFiles() {
        TempFile.setTempFileCreationStrategy(new DefaultTempFileCreationStrategy());
    }

    @Test
    void 인원만_숫자이고_나머지는_글이다() throws Exception {
        try (XSSFWorkbook book = new XSSFWorkbook(new ByteArrayInputStream(file.toBytes()))) {
            assertThat(book.getSheetName(0)).isEqualTo("회원");
            assertThat(book.getSheetAt(0).getRow(0).getCell(1).getStringCellValue()).isEqualTo("연락처");
            XSSFRow row = book.getSheetAt(0).getRow(1);
            assertThat(row.getCell(0).getCellType()).isEqualTo(CellType.STRING);
            assertThat(row.getCell(0).getStringCellValue()).isEqualTo("=1+1");
            assertThat(row.getCell(1).getStringCellValue()).isEqualTo("01012345678");
            assertThat(row.getCell(2).getCellType()).isEqualTo(CellType.NUMERIC);
            assertThat(row.getCell(2).getNumericCellValue()).isEqualTo(3);
            assertThat(row.getCell(3)).isNull();
            assertThat(book.getSheetAt(0).getLastRowNum()).isEqualTo(1);
        }
    }

    @Test
    void 맞는_비밀번호로만_열린다() throws Exception {
        byte[] encrypted = file.toEncryptedBytes(PASSWORD);

        try (POIFSFileSystem opened = new POIFSFileSystem(new ByteArrayInputStream(encrypted))) {
            EncryptionInfo info = new EncryptionInfo(opened);
            assertThat(info.getEncryptionMode()).isEqualTo(EncryptionMode.agile);
            assertThat(info.getHeader().getCipherAlgorithm()).isEqualTo(CipherAlgorithm.aes256);
            assertThat(info.getHeader().getHashAlgorithm()).isEqualTo(HashAlgorithm.sha512);
            Decryptor decryptor = Decryptor.getInstance(info);
            assertThat(decryptor.verifyPassword("open-this-file-1")).isFalse();
            assertThat(decryptor.verifyPassword(PASSWORD)).isTrue();
            try (XSSFWorkbook book = new XSSFWorkbook(decryptor.getDataStream(opened))) {
                assertThat(book.getSheetAt(0).getRow(1).getCell(1).getStringCellValue()).isEqualTo("01012345678");
            }
        }
        assertThat(new String(encrypted, StandardCharsets.ISO_8859_1)).doesNotContain("01012345678");
    }

    @Test
    void 임시_파일이_남지_않는다(@TempDir Path directory) {
        List<File> created = new ArrayList<>();
        TempFile.setTempFileCreationStrategy(new DefaultTempFileCreationStrategy(directory.toFile()) {
            @Override
            public File createTempFile(String prefix, String suffix) throws IOException {
                File temp = super.createTempFile(prefix, suffix);
                created.add(temp);
                return temp;
            }
        });

        file.toBytes();
        assertThat(created).isEmpty();
        file.toEncryptedBytes(PASSWORD);

        assertThat(created).isNotEmpty().noneMatch(File::exists);
    }
}

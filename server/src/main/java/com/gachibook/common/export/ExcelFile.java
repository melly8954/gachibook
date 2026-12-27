package com.gachibook.common.export;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.security.GeneralSecurityException;
import java.util.List;
import org.apache.poi.poifs.crypt.CipherAlgorithm;
import org.apache.poi.poifs.crypt.EncryptionInfo;
import org.apache.poi.poifs.crypt.EncryptionMode;
import org.apache.poi.poifs.crypt.Encryptor;
import org.apache.poi.poifs.crypt.HashAlgorithm;
import org.apache.poi.poifs.filesystem.POIFSFileSystem;
import org.apache.poi.xssf.usermodel.XSSFRow;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

/**
 * 표 하나를 담은 엑셀 파일 (011 FR-005, research R7)
 *
 * <p>메모리에서 모두 만든다. {@code SXSSF}는 가리지 않은 값을 임시 파일에 평문으로 남길 수 있어 쓰지 않는다.
 *
 * @param headers 머리 행
 * @param rows 줄마다 칸의 값. {@link Integer}만 숫자로, 나머지는 글로 적고 null이면 비운다
 */
public record ExcelFile(String sheetName, List<String> headers, List<List<Object>> rows) {

    // 글자 수의 256배가 한 단위. 자동 맞춤은 서버에 글꼴이 있어야 하므로 고정한 너비를 씀
    private static final int COLUMN_WIDTH = 22 * 256;

    /** 암호 없는 파일의 내용 */
    public byte[] toBytes() {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try {
            writeTo(bytes);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return bytes.toByteArray();
    }

    /** 비밀번호가 있어야 열리는 파일의 내용 */
    public byte[] toEncryptedBytes(String password) {
        EncryptionInfo info = new EncryptionInfo(EncryptionMode.agile, CipherAlgorithm.aes256, HashAlgorithm.sha512,
                -1, -1, null);
        Encryptor encryptor = info.getEncryptor();
        encryptor.confirmPassword(password);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (POIFSFileSystem file = new POIFSFileSystem()) {
            // 닫아야 암호화가 끝나므로 파일을 쓰기 전에 닫음
            try (OutputStream encrypted = encryptor.getDataStream(file)) {
                writeTo(encrypted);
            }
            file.writeFilesystem(bytes);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("엑셀 파일을 암호화하지 못함", e);
        }
        return bytes.toByteArray();
    }

    private void writeTo(OutputStream out) throws IOException {
        try (XSSFWorkbook book = new XSSFWorkbook()) {
            XSSFSheet sheet = book.createSheet(sheetName);
            write(sheet.createRow(0), headers);
            for (int i = 0; i < rows.size(); i++) {
                write(sheet.createRow(i + 1), rows.get(i));
            }
            for (int column = 0; column < headers.size(); column++) {
                sheet.setColumnWidth(column, COLUMN_WIDTH);
            }
            book.write(out);
        }
    }

    private static void write(XSSFRow row, List<?> values) {
        for (int column = 0; column < values.size(); column++) {
            Object value = values.get(column);
            if (value instanceof Integer number) {
                row.createCell(column).setCellValue(number);
            } else if (value != null) {
                // 글로 적어 연락처의 앞자리 0이 남고 "="로 시작하는 제목이 수식이 되지 않음
                row.createCell(column).setCellValue(value.toString());
            }
        }
    }

    // 개인정보가 로그에 남지 않게 함 (012 FR-005)
    @Override
    public String toString() {
        return "ExcelFile[가림]";
    }
}

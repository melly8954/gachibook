package com.gachibook.support;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.MemoryCacheImageOutputStream;

/** 테스트에 쓸 사진 파일을 만든다 */
public final class TestImages {

    /** 네 귀퉁이의 색. 왼쪽 위, 오른쪽 위, 왼쪽 아래, 오른쪽 아래 순서 */
    public static final List<Color> CORNERS = List.of(Color.RED, Color.GREEN, Color.BLUE, Color.WHITE);

    // ImageIO로는 만들 수 없는 형식이라 미리 만든 16x8 파일을 씀
    private static final String CMYK_JPEG = """
            /9j/7gAOQWRvYmUAZAAAAAAA/9sAQwAQCwwODAoQDg0OEhEQExgoGhgWFhgxIyUdKDozPTw5Mzg3QEhcTkBEV0U3OFBtUVdf
            YmdoZz5NcXlwZHhcZWdj/8AAFAgACAAQBEMRAE0RAFkRAEsRAP/EABYAAQEBAAAAAAAAAAAAAAAAAAAGB//EABQQAQAAAAAA
            AAAAAAAAAAAAAAD/2gAOBEMATQBZAEsAAD8A0BNJpoAA/9k=""";
    private static final String ANIMATED_WEBP = """
            UklGRoQAAABXRUJQVlA4WAoAAAACAAAADwAABwAAQU5JTQYAAAAAAAAAAABBTk1GKAAAAAAAAAAAAA8AAAcAAGQAAAJWUDhM
            DwAAAC8PwAEABxD9j/4HIqL/AQBBTk1GKAAAAAAAAAAAAA8AAAcAAGQAAABWUDhMDwAAAC8PwAEABxDR//4HIqL/AQA=""";

    private TestImages() {
    }

    public static byte[] encode(String format, int width, int height) {
        return write(format, null, corners(width, height, BufferedImage.TYPE_INT_RGB));
    }

    /** 오른쪽 아래가 투명한 사진 */
    public static byte[] transparent(String format, int width, int height) {
        return write(format, null, transparentImage(width, height));
    }

    public static byte[] webp(String compression, int width, int height) {
        return write("webp", compression, transparentImage(width, height));
    }

    /** 방향과 촬영 위치(GPS)가 든 EXIF를 넣은 JPG */
    public static byte[] jpegWithExif(int width, int height, int orientation) {
        byte[] jpeg = encode("jpeg", width, height);
        byte[] exif = exif(orientation);
        // JPEG 규격상 APP1은 파일 시작 표시(2바이트) 바로 뒤
        return ByteBuffer.allocate(jpeg.length + exif.length + 4)
                .put(jpeg, 0, 2)
                .put((byte) 0xFF).put((byte) 0xE1).putShort((short) (exif.length + 2))
                .put(exif)
                .put(jpeg, 2, jpeg.length - 2)
                .array();
    }

    /** 인쇄용 색상(CMYK)으로 저장한 빨간색 JPG */
    public static byte[] cmykJpeg() {
        return Base64.getMimeDecoder().decode(CMYK_JPEG);
    }

    /** 두 장면이 번갈아 나오는 WEBP */
    public static byte[] animatedWebp() {
        return Base64.getMimeDecoder().decode(ANIMATED_WEBP);
    }

    public static BufferedImage decode(byte[] file) throws IOException {
        return ImageIO.read(new ByteArrayInputStream(file));
    }

    /** 네 귀퉁이 색을 {@link #CORNERS}와 같은 순서로 읽는다. JPG 손실을 감안해 가장 가까운 색으로 답한다 */
    public static List<Color> readCorners(BufferedImage image) {
        int left = image.getWidth() / 4;
        int right = image.getWidth() * 3 / 4;
        int top = image.getHeight() / 4;
        int bottom = image.getHeight() * 3 / 4;
        return List.of(nearest(image.getRGB(left, top)), nearest(image.getRGB(right, top)),
                nearest(image.getRGB(left, bottom)), nearest(image.getRGB(right, bottom)));
    }

    private static Color nearest(int rgb) {
        Color c = new Color(rgb);
        return new Color(c.getRed() > 127 ? 255 : 0, c.getGreen() > 127 ? 255 : 0, c.getBlue() > 127 ? 255 : 0);
    }

    private static BufferedImage transparentImage(int width, int height) {
        BufferedImage image = corners(width, height, BufferedImage.TYPE_INT_ARGB);
        for (int y = height / 2; y < height; y++) {
            for (int x = width / 2; x < width; x++) {
                image.setRGB(x, y, 0);
            }
        }
        return image;
    }

    private static BufferedImage corners(int width, int height, int type) {
        BufferedImage image = new BufferedImage(width, height, type);
        Graphics2D g = image.createGraphics();
        for (int i = 0; i < CORNERS.size(); i++) {
            g.setColor(CORNERS.get(i));
            int x = i % 2 == 0 ? 0 : width / 2;
            int y = i < 2 ? 0 : height / 2;
            g.fillRect(x, y, width, height);
        }
        g.dispose();
        return image;
    }

    private static byte[] write(String format, String compression, BufferedImage image) {
        ImageWriter writer = ImageIO.getImageWritersByFormatName(format).next();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (var stream = new MemoryCacheImageOutputStream(out)) {
            ImageWriteParam param = writer.getDefaultWriteParam();
            if (compression != null) {
                param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                param.setCompressionType(compression);
            }
            writer.setOutput(stream);
            writer.write(null, new IIOImage(image, null, null), param);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } finally {
            writer.dispose();
        }
        return out.toByteArray();
    }

    private static byte[] exif(int orientation) {
        int gpsIfd = 8 + 2 + 2 * 12 + 4;
        int latitude = gpsIfd + 2 + 2 * 12 + 4;
        ByteBuffer exif = ByteBuffer.allocate(6 + latitude + 24);
        exif.put("Exif\0\0".getBytes(StandardCharsets.US_ASCII));
        exif.put("MM".getBytes(StandardCharsets.US_ASCII)).putShort((short) 42).putInt(8);
        exif.putShort((short) 2);
        // 방향(0x0112)과 GPS 묶음의 위치(0x8825)
        exif.putShort((short) 0x0112).putShort((short) 3).putInt(1).putShort((short) orientation).putShort((short) 0);
        exif.putShort((short) 0x8825).putShort((short) 4).putInt(1).putInt(gpsIfd);
        exif.putInt(0);
        exif.putShort((short) 2);
        // 북위 37도 33분 59초
        exif.putShort((short) 1).putShort((short) 2).putInt(2).put(new byte[] {'N', 0, 0, 0});
        exif.putShort((short) 2).putShort((short) 5).putInt(3).putInt(latitude);
        exif.putInt(0);
        exif.putInt(37).putInt(1).putInt(33).putInt(1).putInt(59).putInt(1);
        return exif.array();
    }
}
